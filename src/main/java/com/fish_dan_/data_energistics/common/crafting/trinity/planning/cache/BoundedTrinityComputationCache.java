package com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Iterator;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Access-order LRU implementation with pinned in-flight entries and lifecycle-aware bypass tasks.
 */
final class BoundedTrinityComputationCache implements TrinityComputationCache {

    // Keep this a power of two. Each stripe guards its primitive map, Grid LRUs and subscriber leases.
    private static final int STRIPE_COUNT = 16;
    private final ObjectList<Long2ObjectOpenHashMap<GridPartition>> stripes = new ObjectArrayList<>(STRIPE_COUNT);
    private final Executor executor;
    private final int gridEntryLimit;
    private final ThreadLocal<@Nullable CacheEntry<?>> inlineOwnerEntry = new ThreadLocal<>();
    private volatile boolean closed;

    BoundedTrinityComputationCache(Executor executor, int gridEntryLimit) {
        if (gridEntryLimit <= 0) {
            throw new IllegalArgumentException("A Trinity computation cache requires a positive Grid entry limit");
        }
        this.executor = executor;
        this.gridEntryLimit = gridEntryLimit;
        for (int i = 0; i < STRIPE_COUNT; i++) {
            this.stripes.add(new Long2ObjectOpenHashMap<>());
        }
    }

    private static int stripeIndex(long gridScope) {
        return Long.hashCode(gridScope) & (STRIPE_COUNT - 1);
    }

    private Long2ObjectOpenHashMap<GridPartition> stripe(long gridScope) {
        return this.stripes.get(stripeIndex(gridScope));
    }

    @Override
    public <K, V> Optional<TrinityComputationValue<V>> computeInlineIfActive(
                                                                             long gridScope,
                                                                             TrinityComputationNamespace namespace,
                                                                             long revision,
                                                                             K key,
                                                                             BooleanSupplier lifecycleActive,
                                                                             Consumer<Boolean> cacheSelection,
                                                                             Callable<TrinityCachedComputation<V>> calculation)
                                                                                                                                throws InterruptedException, ExecutionException {
        validateKey(gridScope, namespace, revision);

        CacheEntry<?> parent = this.inlineOwnerEntry.get();
        var scopedKey = new ScopedKey(namespace, revision, key);
        int index = stripeIndex(gridScope);
        int parentIndex = parent == null ? index : stripeIndex(parent.partition.gridScope);
        var cancelled = new ObjectArrayList<CacheEntry<?>>();
        InlineSelection<V> selection;
        // A nested computation may belong to another Grid. Attach its lease under both stripes in fixed order.
        synchronized (this.stripes.get(Math.min(index, parentIndex))) {
            if (index == parentIndex) {
                selection = admitInline(gridScope, scopedKey, lifecycleActive, calculation, parent, cancelled);
            } else {
                synchronized (this.stripes.get(Math.max(index, parentIndex))) {
                    selection = admitInline(gridScope, scopedKey, lifecycleActive, calculation, parent, cancelled);
                }
            }
        }
        cancelled.forEach(CacheEntry::cancelObsolete);
        if (selection == null) return Optional.empty();

        CacheEntry<V> entry = selection.entry();
        SubscriberLease<V> lease = selection.lease();
        V value;
        boolean interrupted = false;
        try {
            cacheSelection.accept(selection.hit());
            if (!selection.hit()) {
                entry.execution.run();
            }
            value = entry.result.get();
        } catch (InterruptedException exception) {
            interrupted = true;
            throw exception;
        } catch (ExecutionException exception) {
            if (exception.getCause() instanceof Error error) {
                throw error;
            }
            throw exception;
        } finally {
            if (lease != null) {
                if (parent != null && index != parentIndex) {
                    synchronized (this.stripes.get(parentIndex)) {
                        parent.clearInline(lease);
                    }
                }
                lease.release(interrupted, index == parentIndex ? parent : null);
            }
        }
        if (parent != null && parent.state.get() != CacheEntryState.ACTIVE) {
            throw new CancellationException("The owning Trinity planning request was cancelled");
        }
        return Optional.of(new TrinityComputationValue<>(value, selection.hit(), entry.registered));
    }

    private record InlineSelection<V>(CacheEntry<V> entry, boolean hit, @Nullable SubscriberLease<V> lease) {}

    private <V> @Nullable InlineSelection<V> admitInline(long gridScope, ScopedKey scopedKey, BooleanSupplier lifecycleActive,
                                                         Callable<TrinityCachedComputation<V>> calculation,
                                                         @Nullable CacheEntry<?> parent,
                                                         ObjectList<CacheEntry<?>> cancelled) {
        requireOpen();
        if (!lifecycleActive.getAsBoolean()) return null;
        if (parent != null) parent.requireInlineAdmission();
        GridPartition partition = stripe(gridScope).computeIfAbsent(gridScope, GridPartition::new);
        boolean stale = advanceRevision(partition, scopedKey.namespace(), scopedKey.revision(), cancelled);
        CacheEntry<?> existing = partition.registeredEntry(scopedKey);
        if (existing == null) existing = partition.bypassEntry(scopedKey);
        CacheEntry<V> entry;
        if (existing != null) {
            entry = castEntry(existing);
            // Completed entries need neither a cancellation subscription nor a second trip through the lock.
            if (entry.result.isDone()) return new InlineSelection<>(entry, true, null);
        } else {
            if (stale) throw new CancellationException("The Trinity computation revision is obsolete");
            boolean registered = reserveRegisteredSlot(partition);
            entry = new CacheEntry<>(partition, scopedKey, calculation, registered, true);
            if (registered) {
                partition.entries.put(scopedKey, entry);
            } else {
                partition.bypassEntries.put(scopedKey, entry);
            }
        }
        var lease = new SubscriberLease<>(entry);
        if (parent != null) parent.attachInline(lease, existing == null);
        return new InlineSelection<>(entry, existing != null, lease);
    }

    @Override
    public <K, V> Optional<V> getIfPresent(
                                           long gridScope,
                                           TrinityComputationNamespace namespace,
                                           long revision,
                                           K key) {
        validateKey(gridScope, namespace, revision);
        var scopedKey = new ScopedKey(namespace, revision, key);
        var partitions = stripe(gridScope);
        synchronized (partitions) {
            requireOpen();
            GridPartition partition = partitions.get(gridScope);
            if (partition == null) {
                return Optional.empty();
            }
            CacheEntry<?> existing = partition.registeredEntry(scopedKey);
            if (existing == null || existing.state.get() != CacheEntryState.PUBLISHED ||
                    !existing.result.isDone() ||
                    existing.result.isCancelled() || existing.result.isCompletedExceptionally()) {
                return Optional.empty();
            }
            CacheEntry<V> entry = castEntry(existing);
            return Optional.of(entry.result.join());
        }
    }

    @Override
    public <K, V> void publishIfAbsent(
                                       long gridScope,
                                       TrinityComputationNamespace namespace,
                                       long revision,
                                       K key,
                                       V value) {
        validateKey(gridScope, namespace, revision);
        var scopedKey = new ScopedKey(namespace, revision, key);
        ObjectList<CacheEntry<?>> cancelled = new ObjectArrayList<>();
        var partitions = stripe(gridScope);
        synchronized (partitions) {
            requireOpen();
            GridPartition partition = partitions.computeIfAbsent(gridScope, GridPartition::new);
            boolean staleRevision = advanceRevision(partition, namespace, revision, cancelled);
            if (!staleRevision && !partition.entries.containsKey(scopedKey) &&
                    !partition.bypassEntries.containsKey(scopedKey) && reserveRegisteredSlot(partition)) {
                CacheEntry<V> entry = new CacheEntry<>(
                        partition,
                        scopedKey,
                        () -> TrinityCachedComputation.cacheable(value),
                        true,
                        true);
                entry.state.set(CacheEntryState.PUBLISHED);
                entry.result.complete(value);
                partition.entries.put(scopedKey, entry);
            }
        }
        cancelled.forEach(CacheEntry::cancelObsolete);
    }

    @Override
    public <V> Future<V> submit(long gridScope, Callable<V> calculation) {
        return submit(this.executor, gridScope, calculation);
    }

    @Override
    public <V> Future<V> submit(Executor executionLane, long gridScope, Callable<V> calculation) {
        if (gridScope < 0L) {
            throw new IllegalArgumentException("A detached Trinity computation requires a non-negative Grid scope");
        }
        CacheEntry<V> entry;
        CallerFuture<V> callerFuture;
        var partitions = stripe(gridScope);
        synchronized (partitions) {
            requireOpen();
            GridPartition partition = partitions.computeIfAbsent(gridScope, GridPartition::new);
            ScopedKey scopedKey = new ScopedKey(
                    TrinityComputationNamespace.PLANNING_REQUEST,
                    SEMANTIC_REVISION,
                    new Object());
            entry = new CacheEntry<>(
                    partition,
                    scopedKey,
                    () -> TrinityCachedComputation.transientValue(calculation.call()),
                    false,
                    false);
            partition.bypassEntries.put(scopedKey, entry);
            callerFuture = new CallerFuture<>(entry, executionLane);
        }
        try {
            executionLane.execute(entry.execution);
        } catch (RejectedExecutionException exception) {
            entry.reject(exception);
            throw exception;
        }
        // clearGrid or close can cancel the entry before execute actually enqueues it.
        if (entry.result.isCancelled()) {
            entry.removeQueuedExecution(executionLane);
        }
        return callerFuture;
    }

    @Override
    public void invalidateRevision(long gridScope, long currentRevision) {
        if (gridScope < 0L || currentRevision < 0L) {
            throw new IllegalArgumentException("Trinity revision invalidation requires non-negative scope and revision");
        }
        ObjectList<CacheEntry<?>> cancelled = new ObjectArrayList<>();
        var partitions = stripe(gridScope);
        synchronized (partitions) {
            requireOpen();
            GridPartition partition = partitions.computeIfAbsent(gridScope, GridPartition::new);
            advanceRevision(
                    partition,
                    TrinityComputationNamespace.REQUEST_IN_FLIGHT,
                    currentRevision,
                    cancelled);
        }
        cancelled.forEach(CacheEntry::cancelObsolete);
    }

    @Override
    public void clearGrid(long gridScope) {
        if (gridScope < 0L) {
            throw new IllegalArgumentException("A Trinity Grid scope must be non-negative");
        }
        ObjectList<CacheEntry<?>> cancelled;
        var partitions = stripe(gridScope);
        synchronized (partitions) {
            requireOpen();
            GridPartition partition = partitions.remove(gridScope);
            if (partition == null) {
                return;
            }
            cancelled = partition.allEntries();
            cancelled.forEach(CacheEntry::markCancellation);
            partition.clear();
        }
        cancelled.forEach(CacheEntry::cancelUnderlying);
    }

    @Override
    public void close() {
        ObjectList<CacheEntry<?>> cancelled = new ObjectArrayList<>();
        synchronized (this) {
            if (this.closed) {
                return;
            }
            this.closed = true;
        }
        for (var partitions : this.stripes) {
            synchronized (partitions) {
                for (GridPartition partition : partitions.values()) {
                    ObjectList<CacheEntry<?>> partitionEntries = partition.allEntries();
                    partitionEntries.forEach(CacheEntry::markCancellation);
                    cancelled.addAll(partitionEntries);
                    partition.clear();
                }
                partitions.clear();
            }
        }
        cancelled.forEach(CacheEntry::cancelUnderlying);
    }

    private static void validateKey(
                                    long gridScope,
                                    TrinityComputationNamespace namespace,
                                    long revision) {
        if (gridScope < 0L) {
            throw new IllegalArgumentException("A Trinity computation cache requires a non-negative Grid scope");
        }
        if (namespace.revisionBound() && revision < 0L) {
            throw new IllegalArgumentException("A revision-bound Trinity computation requires a publication revision");
        }
        if (!namespace.revisionBound() && revision != SEMANTIC_REVISION) {
            throw new IllegalArgumentException("A semantic Trinity computation must use the semantic revision marker");
        }
    }

    private boolean reserveRegisteredSlot(GridPartition partition) {
        if (partition.entries.size() < this.gridEntryLimit) {
            return true;
        }
        Iterator<Object2ObjectMap.Entry<ScopedKey, CacheEntry<?>>> entries = partition.entries.object2ObjectEntrySet().iterator();
        while (entries.hasNext()) {
            if (entries.next().getValue().result.isDone()) {
                entries.remove();
                return true;
            }
        }
        return false;
    }

    private static void removeObsoleteEntries(
                                              Iterator<Object2ObjectMap.Entry<ScopedKey, CacheEntry<?>>> entries,
                                              TrinityComputationNamespace.RevisionDomain revisionDomain,
                                              long currentRevision,
                                              ObjectList<CacheEntry<?>> cancelled) {
        while (entries.hasNext()) {
            Object2ObjectMap.Entry<ScopedKey, CacheEntry<?>> mapped = entries.next();
            if (isObsolete(mapped.getKey(), revisionDomain, currentRevision)) {
                CacheEntry<?> obsolete = mapped.getValue();
                entries.remove();
                obsolete.markCancellation();
                cancelled.add(obsolete);
            }
        }
    }

    private static boolean isObsolete(ScopedKey key,
                                      TrinityComputationNamespace.RevisionDomain revisionDomain,
                                      long currentRevision) {
        return key.namespace().revisionDomain() == revisionDomain && key.revision() < currentRevision;
    }

    private static boolean advanceRevision(
                                           GridPartition partition,
                                           TrinityComputationNamespace namespace,
                                           long revision,
                                           ObjectList<CacheEntry<?>> cancelled) {
        if (!namespace.revisionBound()) {
            return false;
        }
        TrinityComputationNamespace.RevisionDomain revisionDomain = namespace.revisionDomain();
        long currentRevision = partition.currentRevisions.getOrDefault(revisionDomain, -1L);
        if (revision < currentRevision) {
            return true;
        }
        if (revision == currentRevision) {
            return false;
        }
        partition.currentRevisions.put(revisionDomain, revision);
        removeObsoleteEntries(partition.entries.object2ObjectEntrySet().iterator(), revisionDomain, revision, cancelled);
        Iterator<Object2ObjectMap.Entry<ScopedKey, CacheEntry<?>>> bypass = partition.bypassEntries.object2ObjectEntrySet().iterator();
        while (bypass.hasNext()) {
            Object2ObjectMap.Entry<ScopedKey, CacheEntry<?>> mapped = bypass.next();
            if (isObsolete(mapped.getKey(), revisionDomain, revision)) {
                CacheEntry<?> obsolete = mapped.getValue();
                bypass.remove();
                obsolete.markCancellation();
                cancelled.add(obsolete);
            }
        }
        return false;
    }

    private void removeEmptyPartition(long gridScope, GridPartition partition) {
        if (partition.currentRevisions.isEmpty() && partition.entries.isEmpty() && partition.bypassEntries.isEmpty()) {
            stripe(gridScope).remove(gridScope, partition);
        }
    }

    private void requireOpen() {
        if (this.closed) {
            throw new IllegalStateException("The Trinity computation cache is closed");
        }
    }

    private final class CallerFuture<V> implements Future<V> {

        private final SubscriberLease<V> lease;
        private final CompletableFuture<V> delegate = new CompletableFuture<>();

        private CallerFuture(CacheEntry<V> entry, Executor executionLane) {
            this.lease = new SubscriberLease<>(entry);
            entry.result.whenComplete((value, failure) -> {
                if (failure == null) {
                    this.delegate.complete(value);
                } else if (failure instanceof CancellationException) {
                    entry.removeQueuedExecution(executionLane);
                    this.delegate.cancel(false);
                } else {
                    this.delegate.completeExceptionally(failure);
                }
                this.lease.release(false);
            });
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            if (!this.delegate.cancel(false)) {
                return false;
            }
            this.lease.release(mayInterruptIfRunning);
            return true;
        }

        @Override
        public boolean isCancelled() {
            return this.delegate.isCancelled();
        }

        @Override
        public boolean isDone() {
            return this.delegate.isDone();
        }

        @Override
        public V get() throws InterruptedException, ExecutionException {
            return this.delegate.get();
        }

        @Override
        public V get(long timeout, TimeUnit unit)
                                                  throws InterruptedException, ExecutionException, TimeoutException {
            return this.delegate.get(timeout, unit);
        }
    }

    private final class SubscriberLease<V> {

        private final CacheEntry<V> entry;
        private boolean released;

        private SubscriberLease(CacheEntry<V> entry) {
            this.entry = entry;
            this.entry.subscribers++;
        }

        private boolean release(boolean interrupt) {
            return release(interrupt, null);
        }

        private boolean release(boolean interrupt, @Nullable CacheEntry<?> parent) {
            CancellationAction action = null;
            synchronized (stripe(this.entry.partition.gridScope)) {
                if (parent != null) parent.clearInline(this);
                if (this.released) {
                    return false;
                }
                this.released = true;
                this.entry.subscribers--;
                if (this.entry.subscribers < 0) {
                    throw new IllegalStateException("A Trinity computation subscriber was released more than once");
                }
                if (this.entry.subscribers == 0 && this.entry.state.compareAndSet(CacheEntryState.ACTIVE, CacheEntryState.CANCELLED)) {
                    this.entry.removeFromPartition();
                    action = this.entry.cancellationAction(interrupt);
                }
            }
            if (action != null) {
                action.execute();
                return true;
            }
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private static <V> CacheEntry<V> castEntry(CacheEntry<?> entry) {
        return (CacheEntry<V>) entry;
    }

    private final class CacheEntry<V> {

        private final GridPartition partition;
        private final ScopedKey key;
        private final boolean registered;
        private final boolean revisionCancellationInterrupts;
        private final AtomicReference<CacheEntryState> state = new AtomicReference<>(CacheEntryState.ACTIVE);
        private final CompletableFuture<V> result = new CompletableFuture<>();
        private final FutureTask<Void> execution;
        private int subscribers;
        private @Nullable SubscriberLease<?> inlineLease;
        private boolean inlineOwner;

        private CacheEntry(GridPartition partition,
                           ScopedKey key,
                           Callable<TrinityCachedComputation<V>> calculation,
                           boolean registered,
                           boolean revisionCancellationInterrupts) {
            this.partition = partition;
            this.key = key;
            // FutureTask releases its callable on completion. Published entries must not retain
            // the worker control, captured inventory or graph through the original calculation.
            this.execution = new FutureTask<>(() -> execute(calculation));
            this.registered = registered;
            this.revisionCancellationInterrupts = revisionCancellationInterrupts;
        }

        private Void execute(Callable<TrinityCachedComputation<V>> calculation) {
            CacheEntry<?> previousInlineOwner = BoundedTrinityComputationCache.this.inlineOwnerEntry.get();
            BoundedTrinityComputationCache.this.inlineOwnerEntry.set(this);
            try {
                TrinityCachedComputation<V> computed = calculation.call();
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException("The owning Trinity planning request was cancelled");
                }
                publish(computed);
                return null;
            } catch (Error error) {
                fail(error);
                throw error;
            } catch (Exception exception) {
                if (exception instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                fail(exception);
                return null;
            } finally {
                if (previousInlineOwner == null) {
                    BoundedTrinityComputationCache.this.inlineOwnerEntry.remove();
                } else {
                    BoundedTrinityComputationCache.this.inlineOwnerEntry.set(previousInlineOwner);
                }
            }
        }

        private void publish(TrinityCachedComputation<V> computed) {
            if (!this.state.compareAndSet(CacheEntryState.ACTIVE, CacheEntryState.PUBLISHED)) {
                return;
            }
            if (!computed.cacheable() || !this.registered) {
                synchronized (stripe(this.partition.gridScope)) {
                    removeFromPartition();
                }
            } else if (this.key.namespace() == TrinityComputationNamespace.TARGET_STRUCTURE) {
                // Nested expansions can fill the LRU while this structure is pinned. Its first use is publication.
                synchronized (stripe(this.partition.gridScope)) {
                    this.partition.entries.getAndMoveToLast(this.key);
                }
            }
            this.result.complete(computed.value());
        }

        private void fail(Throwable failure) {
            if (!this.state.compareAndSet(CacheEntryState.ACTIVE, CacheEntryState.PUBLISHED)) {
                return;
            }
            synchronized (stripe(this.partition.gridScope)) {
                removeFromPartition();
            }
            this.result.completeExceptionally(failure);
        }

        private void reject(RejectedExecutionException failure) {
            fail(failure);
            this.execution.cancel(false);
        }

        private void removeQueuedExecution(Executor executionLane) {
            if (executionLane instanceof ThreadPoolExecutor pool) {
                pool.remove(this.execution);
            }
        }

        private void removeFromPartition() {
            if (this.registered) {
                this.partition.entries.remove(this.key, this);
            } else {
                this.partition.bypassEntries.remove(this.key, this);
            }
            removeEmptyPartition(this.partition.gridScope, this.partition);
        }

        private void requireInlineAdmission() {
            if (this.state.get() != CacheEntryState.ACTIVE) {
                throw new CancellationException("The owning Trinity planning request was cancelled");
            }
            if (this.inlineLease != null) {
                throw new IllegalStateException("A Trinity planning request cannot execute two inline cache layers at once");
            }
        }

        private void attachInline(SubscriberLease<?> lease, boolean owner) {
            this.inlineLease = lease;
            this.inlineOwner = owner;
        }

        private void clearInline(SubscriberLease<?> lease) {
            if (this.inlineLease == lease) {
                this.inlineLease = null;
                this.inlineOwner = false;
            }
        }

        private void cancelUnderlying() {
            finishCancellation(true);
        }

        private void cancelObsolete() {
            finishCancellation(this.revisionCancellationInterrupts);
        }

        private void markCancellation() {
            this.state.compareAndSet(CacheEntryState.ACTIVE, CacheEntryState.CANCELLED);
        }

        private void finishCancellation(boolean interrupt) {
            CancellationAction action;
            synchronized (stripe(this.partition.gridScope)) {
                markCancellation();
                action = cancellationAction(interrupt);
            }
            action.execute();
        }

        private CancellationAction cancellationAction(boolean interrupt) {
            SubscriberLease<?> childLease = this.inlineLease;
            boolean childOwner = this.inlineOwner;
            this.inlineLease = null;
            this.inlineOwner = false;
            return new CancellationAction(
                    this,
                    childLease,
                    childOwner,
                    interrupt,
                    this.state.get() == CacheEntryState.CANCELLED);
        }
    }

    private final class CancellationAction {

        private final CacheEntry<?> entry;
        private final @Nullable SubscriberLease<?> childLease;
        private final boolean childOwner;
        private final boolean interrupt;
        private final boolean cancelResult;

        private CancellationAction(
                                   CacheEntry<?> entry,
                                   @Nullable SubscriberLease<?> childLease,
                                   boolean childOwner,
                                   boolean interrupt,
                                   boolean cancelResult) {
            this.entry = entry;
            this.childLease = childLease;
            this.childOwner = childOwner;
            this.interrupt = interrupt;
            this.cancelResult = cancelResult;
        }

        private void execute() {
            if (this.cancelResult) {
                this.entry.result.cancel(false);
            }
            boolean childCancelled = this.childLease != null && this.childLease.release(this.interrupt);
            if (!this.interrupt) {
                this.entry.execution.cancel(false);
                return;
            }
            if (this.childLease == null || !this.childOwner || childCancelled || this.childLease.entry.state.get() != CacheEntryState.ACTIVE) {
                this.entry.execution.cancel(true);
            }
        }
    }

    private enum CacheEntryState {
        ACTIVE,
        PUBLISHED,
        CANCELLED
    }

    private static final class GridPartition {

        private final long gridScope;
        private final Object2ObjectLinkedOpenHashMap<ScopedKey, CacheEntry<?>> entries = new Object2ObjectLinkedOpenHashMap<>();
        private final Object2ObjectOpenHashMap<ScopedKey, CacheEntry<?>> bypassEntries = new Object2ObjectOpenHashMap<>();
        private final Object2LongMap<TrinityComputationNamespace.RevisionDomain> currentRevisions = new Object2LongOpenHashMap<>();

        private GridPartition(long gridScope) {
            this.gridScope = gridScope;
        }

        @Nullable
        private CacheEntry<?> registeredEntry(ScopedKey key) {
            return this.entries.getAndMoveToLast(key);
        }

        @Nullable
        private CacheEntry<?> bypassEntry(ScopedKey key) {
            return this.bypassEntries.get(key);
        }

        private ObjectList<CacheEntry<?>> allEntries() {
            ObjectArrayList<CacheEntry<?>> all = new ObjectArrayList<>(this.entries.values());
            all.addAll(this.bypassEntries.values());
            return all;
        }

        private void clear() {
            this.entries.clear();
            this.bypassEntries.clear();
            this.currentRevisions.clear();
        }
    }

    // Semantic keys can include the entire immutable pattern list. Hash it once, outside the LRU lock.
    private record ScopedKey(TrinityComputationNamespace namespace, long revision, Object value, int hash) {

        private ScopedKey(TrinityComputationNamespace namespace, long revision, Object value) {
            this(namespace, revision, value, 31 * (31 * namespace.hashCode() + Long.hashCode(revision)) + value.hashCode());
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }
}
