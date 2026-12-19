package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.function.Predicate;

/** Per-gun server-thread selection: usable shots precede pursuit, with a short stable selection interval. */
@NullMarked
@RequiredArgsConstructor
public final class GunTargetSelector {

    private static final Comparator<Candidate> ORDER = Comparator.comparingDouble(Candidate::priority).thenComparingDouble(Candidate::distance);
    private final Entity source;
    private final Predicate<LivingEntity> canPursue;
    private final ObjectArrayList<Candidate> ranked = new ObjectArrayList<>();
    private final int[] groupSizes = new int[3];
    private final int[] scanOffsets = new int[groupSizes.length];
    private @Nullable LivingEntity current;
    private boolean hadShot;
    private long selectAt;

    public @Nullable GunTarget select(GunTargetScan scan, GunForm form, GunConfiguration settings, long now) {
        boolean medical = form == GunForm.MEDICAL;
        Vec3 origin = source.getBoundingBox().getCenter();
        GunTarget blocked = null;
        LivingEntity held = null;
        double heldPriority = -1;
        if (now < selectAt) {
            held = current;
            if (held == null) return null;
            if (scan.inRange(held)) heldPriority = scan.priority(held, settings, medical);
            if (heldPriority >= 0) {
                var tracked = GunTarget.trace(source, origin, form, held);
                // A newly blocked shot must yield immediately to a visible alternative.
                if (tracked.clear() || !hadShot && canPursue.test(held)) {
                    hadShot = tracked.clear();
                    return tracked;
                }
                blocked = tracked;
            }
        }
        for (LivingEntity candidate : scan.candidates()) {
            double priority = candidate == held ? heldPriority : scan.priority(candidate, settings, medical);
            if (priority < 0) continue;
            double distance = origin.distanceToSqr(candidate.getBoundingBox().getCenter());
            ranked.add(new Candidate(candidate, priority, distance * (candidate == current ? .8 : 1)));
            groupSizes[medical ? 0 : (int) priority]++;
        }
        ranked.sort(ORDER);
        GunTarget selected = firstReachable(form, origin, medical ? 12 : 4, blocked);
        ranked.clear();
        for (int group = 0; group < groupSizes.length; group++) groupSizes[group] = 0;
        current = selected == null ? null : selected.entity();
        hadShot = selected != null && selected.clear();
        selectAt = now + 4 + (source.getId() & 1);
        return selected;
    }

    /** At most 24 traces. Always try the nearest half and rotate the other half within each priority group. */
    private @Nullable GunTarget firstReachable(GunForm form, Vec3 origin, int head, @Nullable GunTarget blocked) {
        GunTarget pursuit = null;
        int budget = blocked == null ? 24 : 23;
        int start = 0;
        for (int group = 0; group < groupSizes.length; group++) {
            int size = groupSizes[group];
            int tail = size - head;
            int offset = scanOffsets[group];
            scanOffsets[group] = tail > head ? (offset + head) % tail : 0;
            for (int index = 0; index < Math.min(size, head * 2); index++) {
                int ordinal = index < head || tail <= head ? index : head + (offset + index - head) % tail;
                LivingEntity candidate = ranked.get(start + ordinal).entity();
                GunTarget target;
                if (blocked != null && candidate == blocked.entity()) target = blocked;
                else {
                    if (budget-- == 0) return pursuit;
                    target = GunTarget.trace(source, origin, form, candidate);
                }
                if (target.clear()) return target;
                if (pursuit == null && canPursue.test(candidate)) pursuit = target;
            }
            start += size;
        }
        return pursuit;
    }

    public void clear() {
        current = null;
        selectAt = 0;
        for (int group = 0; group < scanOffsets.length; group++) scanOffsets[group] = 0;
    }

    private record Candidate(LivingEntity entity, double priority, double distance) {}
}
