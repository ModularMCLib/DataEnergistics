package com.fish_dan_.data_energistics.common.terminal.player.session;

import com.fish_dan_.data_energistics.api.crafting.matching.ProcessingMatchMode;
import com.fish_dan_.data_energistics.api.research.ResearchAccess;
import com.fish_dan_.data_energistics.common.anvil.DigitalAnvilUpgrade;
import com.fish_dan_.data_energistics.common.network.packets.terminal.TerminalRequestPayload;
import com.fish_dan_.data_energistics.common.network.packets.terminal.TerminalSnapshotPayload;
import com.fish_dan_.data_energistics.common.terminal.player.connection.TerminalConnection;
import com.fish_dan_.data_energistics.common.terminal.player.encoding.TerminalPatternContext;
import com.fish_dan_.data_energistics.common.terminal.player.encoding.TerminalPatternUpload;
import com.fish_dan_.data_energistics.common.terminal.player.encoding.TerminalProcessingAmounts;
import com.fish_dan_.data_energistics.common.terminal.player.encoding.TerminalRecipeTransfer;
import com.fish_dan_.data_energistics.common.terminal.player.magnet.TerminalMagnetSettings;
import com.fish_dan_.data_energistics.common.terminal.player.persistence.TerminalPlayerState;
import com.fish_dan_.data_energistics.common.terminal.player.storage.TerminalGhostClicks;
import com.fish_dan_.data_energistics.common.terminal.player.storage.TerminalNetworkStorage;
import com.fish_dan_.data_energistics.common.terminal.player.storage.TerminalStorageActions;
import com.fish_dan_.data_energistics.common.terminal.player.storage.TerminalStorageView;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalContainerTransfer;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalIngredientSupply;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalIngredientSupply.SupplyStatus;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalMachineMenu;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalRecipeRefill;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalViewerTransfer;
import com.fish_dan_.data_energistics.common.terminal.player.workstation.TerminalInputDistribution;
import com.fish_dan_.data_energistics.common.terminal.player.workstation.TerminalPatternEncoding;
import com.fish_dan_.data_energistics.common.terminal.player.workstation.TerminalSlotActions;
import com.fish_dan_.data_energistics.common.terminal.player.workstation.TerminalWorkspace;
import com.fish_dan_.data_energistics.common.terminal.player.workstation.TerminalWorkstation;
import com.fish_dan_.data_energistics.common.terminal.player.workstation.crafting.TerminalCraftingRecipes;
import com.fish_dan_.data_energistics.data.research.PlayerTerminalResearch;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.helpers.InventoryAction;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Server overlay endpoint: host-menu identity, per-open token and an ordered sequence reject stale mutations.
 */
public final class TerminalSession {

    private final AbstractContainerMenu menu;
    private final UUID id;
    private final UUID owner;
    private final TerminalStorageView storage = new TerminalStorageView();
    private final TerminalPatternUpload upload = new TerminalPatternUpload();
    private long sequence;
    private int lastRequest;
    private final IntSet nativeMenuIds = new IntOpenHashSet();
    private boolean visible = true;
    private boolean closed;
    private String message = "";
    private String lastAction = "";
    private @Nullable SupplyStatus supplyStatus;
    private @Nullable CompoundTag previousSnapshot;
    private @Nullable TerminalRecipeRefill refill;
    private long preparedHandler;
    private int maintenanceDeleteSelection = -1;

    public TerminalSession(ServerPlayer player, UUID id) {
        this.menu = player.containerMenu;
        this.id = id;
        this.owner = player.getUUID();
        this.lastRequest = player.server.getTickCount();
    }

    public boolean visible() {
        return visible;
    }

    UUID id() {
        return id;
    }

    void nativeOpened(int containerId) {
        nativeMenuIds.add(containerId);
    }

    void nativeVisitStarted() {
        nativeMenuIds.clear();
    }

    void nativeReturned(ServerPlayer player) {
        if (refill != null && refill.awaitingSubmission()) refill = null;
        lastRequest = player.server.getTickCount();
    }

    void craftingSubmitted(GenericStack output, UUID jobId) {
        if (refill != null) refill.submitted(output, jobId);
    }

    void craftingFinished(UUID jobId, boolean completed) {
        if (refill != null) refill.finished(jobId, completed);
    }

    boolean submittedMachineInput(AEKey key) {
        return refill != null && !refill.awaiting(key);
    }

    boolean canSubmitMachineCraft(ServerPlayer player) {
        if (refill == null || refill.canSubmit(player)) return true;
        refill = null;
        supplyStatus = SupplyStatus.UNSUPPORTED_CONTAINER;
        return false;
    }

    public boolean valid(ServerPlayer player) {
        boolean suspended = TerminalAeNavigation.suspended(player, this);
        return !closed && (player.containerMenu == menu || suspended) && menu.stillValid(player) && player.isAlive() &&
                (suspended || player.server.getTickCount() - lastRequest < 100) && ResearchAccess.hasPlayerUpgrade(player, PlayerTerminalResearch.TERMINAL);
    }

    public boolean accepts(ServerPlayer player, TerminalRequestPayload request) {
        if (player.containerMenu != menu || !valid(player) || !id.equals(request.sessionId()) || request.containerId() != menu.containerId || request.sequence() != sequence + 1)
            return false;
        sequence = request.sequence();
        lastRequest = player.server.getTickCount();
        return true;
    }

    boolean acceptsNativeReturn(ServerPlayer player, TerminalRequestPayload request) {
        // A native Back packet may already have resumed the host before a queued Escape arrives.
        // Consume that one valid sequence as well, keeping later overlay mutations ordered.
        if (!valid(player) || !id.equals(request.sessionId()) || !nativeMenuIds.contains(request.containerId()) || request.sequence() != sequence + 1)
            return false;
        sequence = request.sequence();
        lastRequest = player.server.getTickCount();
        return true;
    }

    boolean discardDuringNativeVisit(ServerPlayer player, TerminalRequestPayload request) {
        // Host input can already be in flight when the server opens a native submenu. Acknowledge its
        // sequence without applying it to a suspended menu, so the following return stays ordered.
        if (!TerminalAeNavigation.suspended(player, this) || !valid(player) || !id.equals(request.sessionId()) ||
                request.containerId() != menu.containerId || request.sequence() != sequence + 1)
            return false;
        sequence = request.sequence();
        lastRequest = player.server.getTickCount();
        return true;
    }

    public void action(ServerPlayer player, TerminalPlayerRuntime runtime, String action, CompoundTag data) {
        message = "";
        lastAction = action;
        // Heartbeats must not erase a delivery result before the player can inspect the status tooltip.
        if (action.equals("refresh")) return;
        supplyStatus = null;
        TerminalPlayerState state = runtime.state();
        if (TerminalCursorActions.usesCursor(action) && data.contains("creative_carried", Tag.TAG_COMPOUND)) {
            if (!player.isCreative() || menu != player.inventoryMenu)
                throw new IllegalArgumentException("Creative cursor requires the creative inventory");
            ItemStack carried = ItemStack.parseOptional(player.registryAccess(), data.getCompound("creative_carried"));
            if (!carried.isItemEnabled(player.level().enabledFeatures()) || !carried.isEmpty() && carried.getCount() > carried.getMaxStackSize())
                throw new IllegalArgumentException("Invalid creative terminal cursor");
            menu.setCarried(carried);
        }
        switch (action) {
            case "close" -> close();
            case "visible" -> visible = data.getBoolean("value");
            case "workspace" -> state.workspace(TerminalWorkspace.byId(data.getString("id")));
            case "pin_rows" -> state.pins().rows(data.getInt("rows"));
            case "pin" -> {
                int button = data.getInt("button");
                if (button < 0 || button > 1) throw new IllegalArgumentException("Invalid terminal pin button");
                GenericStack stack = data.contains("stack", Tag.TAG_COMPOUND) ? GenericStack.readTag(player.registryAccess(), data.getCompound("stack")) :
                        GenericStack.fromItemStack(menu.getCarried());
                if (stack != null) state.pins().set(data.getInt("index"), stack.what());
                else if (button == 1 && menu.getCarried().isEmpty()) state.pins().set(data.getInt("index"), null);
            }
            case "encode" -> {
                if (state.workspace().supportsEncoding())
                    message = TerminalPatternEncoding.commit(player, state, runtime.connection());
            }
            case "substitutes" -> {
                if (state.workspace() == TerminalWorkspace.CRAFTING || state.workspace() == TerminalWorkspace.SMITHING)
                    state.work().substitutes(!state.work().substitutes());
            }
            case "fluid_substitutes" -> {
                if (state.workspace() == TerminalWorkspace.CRAFTING)
                    state.work().fluidSubstitutes(!state.work().fluidSubstitutes());
            }
            case "record_type" -> {
                if (state.workspace() == TerminalWorkspace.PROCESSING)
                    state.work().recordRecipeType(!state.work().recordRecipeType());
            }
            case "pattern_info" -> {
                if (state.workspace() != TerminalWorkspace.PROCESSING)
                    throw new IllegalArgumentException("Recipe information is only configurable for processing patterns");
                var selected = TerminalPatternContext.load(data);
                if (selected.recipeType() == null || selected.recipeId() == null)
                    throw new IllegalArgumentException("Selecting recipe information requires a recipe type and ID");
                state.work().context(selected.equals(state.work().context()) ? TerminalPatternContext.EMPTY : selected);
            }
            case "recipe_transfer" -> message = TerminalRecipeTransfer.apply(player, state, data, runtime.connection(), data.getBoolean("to_network"));
            case "clear" -> message = TerminalRecipeTransfer.clear(player, state, runtime.connection(), data.getBoolean("to_network"));
            case "processing_amount" -> message = TerminalProcessingAmounts.apply(state, TerminalProcessingAmounts.Operation.valueOf(data.getString("operation")));
            case "processing_match" -> {
                if (state.workspace() != TerminalWorkspace.PROCESSING)
                    throw new IllegalArgumentException("Matching is only configurable for processing patterns");
                String group = data.getString("inventory");
                if (!group.equals("inputs") && !group.equals("outputs"))
                    throw new IllegalArgumentException("Invalid processing match inventory");
                boolean output = group.equals("outputs");
                var inventory = output ? state.work().patternOutputs : state.work().patternInputs;
                int index = data.getInt("index");
                int mode = data.getInt("mode");
                if (index < 0 || index >= inventory.size() || mode < 0 || mode >= ProcessingMatchMode.values().length)
                    throw new IllegalArgumentException("Invalid processing match request");
                var stack = inventory.get(index);
                if (stack != null && stack.what() instanceof AEItemKey && stack.what().equals(key(player, data)))
                    state.work().matching.set(output, index, ProcessingMatchMode.values()[mode]);
            }
            case "slot" -> message = TerminalSlotActions.physical(player, state, data,
                    data.getString("inventory").equals("encoded") ? runtime.connection() : null);
            case "slot_drag" -> TerminalInputDistribution.apply(player, state, data);
            case "ghost" -> {
                if (data.getString("inventory").equals("maintenance")) maintenanceGhost(player, state, data);
                else {
                    if (data.getString("inventory").equals("pickup") || data.getString("inventory").equals("insert"))
                        requireMagnet(player);
                    message = TerminalSlotActions.ghost(player, state, data);
                }
            }
            case "maintenance_add" -> state.maintenance().add();
            case "maintenance_value" -> maintenanceValue(state, data);
            case "maintenance_enabled" -> state.maintenance().enabled(maintenanceIndex(state, data), data.getBoolean("value"));
            case "maintenance_delete" -> {
                int index = maintenanceIndex(state, data);
                if (maintenanceDeleteSelection == index) {
                    state.maintenance().remove(index);
                    maintenanceDeleteSelection = -1;
                } else maintenanceDeleteSelection = index;
            }
            case "recipe", "cut" -> {
                int index = data.getInt("index");
                if (state.workspace() != TerminalWorkspace.STONECUTTING || index < 0 ||
                        index >= TerminalWorkstation.stonecuttingRecipes(player, state.work(), true).size())
                    return;
                state.work().recipeIndex(index);
                if (action.equals("cut")) takeResult(player, runtime, false);
            }
            case "crafting_recipe" -> {
                if (state.workspace() == TerminalWorkspace.CRAFTING &&
                        TerminalCraftingRecipes.resolve(player, state.work(), true).select(state.work(), ResourceLocation.parse(data.getString("id"))))
                    refill = null;
            }
            case "name" -> {
                String name = StringUtil.filterText(data.getString("value"));
                if (name.length() <= 50) state.work(TerminalWorkspace.ANVIL).name(name);
            }
            case "boost" -> {
                if (ResearchAccess.hasPlayerUpgrade(player, PlayerTerminalResearch.anvilUpgradeId(DigitalAnvilUpgrade.UNRESTRICTED_LEVELS)))
                    state.work(TerminalWorkspace.ANVIL).boost(data.getInt("value"));
            }
            case "result" -> takeResult(player, runtime, data.getBoolean("shift"));
            case "magnet_mode" -> {
                requireMagnet(player);
                state.magnet().mode(TerminalMagnetSettings.Mode.valueOf(data.getString("value")));
            }
            case "magnet_restock" -> state.magnet().restock(!state.magnet().restock());
            case "magnet_pick_block" -> state.magnet().pickBlock(!state.magnet().pickBlock());
            case "magnet_craft_if_missing" -> state.magnet().craftIfMissing(!state.magnet().craftIfMissing());
            case "pickup_whitelist" -> {
                requireMagnet(player);
                state.magnet().pickupWhitelist(!state.magnet().pickupWhitelist());
            }
            case "insert_whitelist" -> {
                requireMagnet(player);
                state.magnet().insertWhitelist(!state.magnet().insertWhitelist());
            }
            case "filter_copy_up" -> {
                requireMagnet(player);
                state.magnet().pickup.copyFrom(state.magnet().insert);
            }
            case "filter_copy_down" -> {
                requireMagnet(player);
                state.magnet().insert.copyFrom(state.magnet().pickup);
            }
            case "filter_swap" -> {
                requireMagnet(player);
                state.magnet().pickup.swap(state.magnet().insert);
            }
            default -> networkAction(player, runtime, action, data);
        }
        if (player.containerMenu == menu) menu.broadcastChanges();
    }

    private void networkAction(ServerPlayer player, TerminalPlayerRuntime runtime, String action, CompoundTag data) {
        TerminalConnection connection = runtime.connection();
        if (connection == null) {
            message = "offline";
            return;
        }
        switch (action) {
            case "storage" -> TerminalStorageActions.interact(player, runtime.state(), connection,
                    data.contains("key", Tag.TAG_COMPOUND) ? key(player, data) : null, InventoryAction.valueOf(data.getString("interaction")));
            case "blank_pattern" -> {
                int button = data.getInt("button");
                if (button < 0 || button > 1) throw new IllegalArgumentException("Invalid blank pattern button");
                if (runtime.state().workspace().supportsEncoding() && (menu.getCarried().isEmpty() || AEItems.BLANK_PATTERN.is(menu.getCarried())))
                    TerminalStorageActions.interact(player, runtime.state(), connection, AEItemKey.of(AEItems.BLANK_PATTERN),
                            button == 0 ? InventoryAction.PICKUP_OR_SET_DOWN : menu.getCarried().isEmpty() ?
                                    InventoryAction.PICKUP_SINGLE : InventoryAction.SPLIT_OR_PLACE_SINGLE);
            }
            case "inventory_insert" -> {
                if (visible)
                    TerminalNetworkStorage.insertInventorySlot(player, connection, data.getInt("slot"), key(player, data));
            }
            case "stow" -> {
                if (!menu.getCarried().isEmpty())
                    TerminalStorageActions.interact(player, runtime.state(), connection, null, InventoryAction.PICKUP_OR_SET_DOWN);
                else if (data.contains("slot", Tag.TAG_INT))
                    TerminalNetworkStorage.stowSlot(player, runtime.state(), connection, data.getInt("slot"), key(player, data));
                else if (data.contains("inventory", Tag.TAG_STRING))
                    message = TerminalSlotActions.physical(player, runtime.state(), data, connection);
            }
            case "transfer_processing" -> {
                if (runtime.state().workspace() == TerminalWorkspace.PROCESSING)
                    message = TerminalContainerTransfer.transfer(player, connection, runtime.state());
            }
            case "container_recipe" -> {
                if (data.contains("recipe", Tag.TAG_STRING)) {
                    transferMachine(player, runtime, connection, data);
                    return;
                }
                var targets = TerminalViewerTransfer.targets(player, data);
                refill = null;
                var result = TerminalIngredientSupply.supply(player, runtime.state(), connection, targets);
                if (result.status() != SupplyStatus.SUCCESS) supplyStatus = result.status();
                if (result.status() == SupplyStatus.MISSING_INPUTS)
                    requestMaterials(player, connection, result.missing(), targets, () -> true, false);
            }
            case "craft_request" -> TerminalAeNavigation.openCrafting(player, this, connection, key(player, data));
            case "cpu_list" -> TerminalAeNavigation.open(player, this, connection);
            case "upload_open" -> {
                var targets = upload.openTargets(player, runtime.state(), connection, data);
                if (targets.isEmpty()) message = "upload_unavailable";
                else if (!TerminalAeNavigation.openProvider(player, this, connection, targets))
                    message = "upload_unavailable";
            }
            case "upload_refresh", "upload_pattern", "upload_rename", "upload_history" -> message = upload.action(player, runtime.state(), connection, action, data);
            default -> throw new IllegalArgumentException("Unknown player terminal action " + action);
        }
    }

    private void transferMachine(ServerPlayer player, TerminalPlayerRuntime runtime, TerminalConnection connection, CompoundTag data) {
        var machine = TerminalViewerTransfer.machine(player, data, sequence);
        if (machine == null) {
            refill = null;
            supplyStatus = SupplyStatus.UNSUPPORTED_CONTAINER;
            return;
        }
        if (refill != null && refill.matches(connection, machine)) return;
        refill = null;
        var result = TerminalIngredientSupply.supplyMachine(player, runtime.state(), connection, machine);
        recordSupply(result.status(), machine.handlerSequence());
        if (supplyStatus == SupplyStatus.MISSING_INPUTS) {
            refill = new TerminalRecipeRefill(connection, machine, result.missing());
            if (machine.usesCapability()) TerminalAeNavigation.openMachineCrafting(player, this, connection, result.missing());
            else TerminalAeNavigation.openCraftingList(player, this, connection, result.missing());
        }
    }

    private void recordSupply(SupplyStatus status, long handlerSequence) {
        preparedHandler = status == SupplyStatus.SUCCESS ? handlerSequence : 0;
        supplyStatus = preparedHandler == 0 ? status : SupplyStatus.HANDLER_READY;
    }

    private void takeResult(ServerPlayer player, TerminalPlayerRuntime runtime, boolean shift) {
        TerminalPlayerState state = runtime.state();
        TerminalConnection connection = runtime.connection();
        refill = null;
        var result = TerminalWorkstation.take(player, state, connection, shift);
        supplyStatus = result.status();
        if (connection != null && supplyStatus == SupplyStatus.MISSING_INPUTS) {
            var work = state.work();
            var configuration = work.patternInputs.save(player.registryAccess());
            int recipe = work.recipeIndex();
            var context = work.context();
            requestMaterials(player, connection, result.missing(), TerminalWorkstation.materialTargets(state),
                    () -> configuration.equals(work.patternInputs.save(player.registryAccess())) && work.recipeIndex() == recipe && work.context().equals(context), true);
        }
    }

    private void requestMaterials(ServerPlayer player, TerminalConnection connection, ObjectList<GenericStack> missing,
                                  ObjectList<TerminalIngredientSupply.Target> targets, BooleanSupplier recipeCurrent, boolean networkOnly) {
        refill = new TerminalRecipeRefill(connection.frequency(), targets, recipeCurrent, networkOnly);
        TerminalAeNavigation.openCraftingList(player, this, connection, missing);
    }

    public void tick(ServerPlayer player, TerminalPlayerRuntime runtime, @Nullable TerminalConnection connection) {
        if (refill == null || player.containerMenu != menu || player.tickCount % 5 != 0) return;
        if (!refill.valid(connection)) {
            refill = null;
            return;
        }
        if (connection == null || !refill.ready(connection)) return;
        TerminalIngredientSupply.Result result;
        try {
            result = refill.supply(player, runtime.state(), connection);
        } catch (RuntimeException failure) {
            refill = null;
            throw failure;
        }
        var status = result.status();
        if (refill.retries(status)) return;
        recordSupply(status, refill.handlerSequence());
        refill = null;
        lastAction = "refill";
    }

    private static String supplyMessage(SupplyStatus status) {
        return status == SupplyStatus.SUCCESS ? "transferred" : status.name().toLowerCase(Locale.ROOT);
    }

    private static AEKey key(ServerPlayer player, CompoundTag data) {
        AEKey key = AEKey.fromTagGeneric(player.registryAccess(), data.getCompound("key"));
        if (key == null) throw new IllegalArgumentException("Unknown terminal resource");
        return key;
    }

    private void maintenanceGhost(ServerPlayer player, TerminalPlayerState state, CompoundTag data) {
        int index = maintenanceIndex(state, data);
        AEKey previous = state.maintenance().entry(index).resource();
        if (data.contains("expected", Tag.TAG_COMPOUND) &&
                (previous == null || !previous.equals(AEKey.fromTagGeneric(player.registryAccess(), data.getCompound("expected")))))
            return;
        if (data.contains("stack", Tag.TAG_COMPOUND)) {
            markMaintenanceResource(state, index, GenericStack.readTag(player.registryAccess(), data.getCompound("stack")));
        } else if (data.contains("interaction", Tag.TAG_STRING)) {
            if (menu.getCarried().isEmpty()) state.maintenance().resource(index, null);
            else markMaintenanceResource(state, index, TerminalGhostClicks.apply(
                    previous == null ? null : new GenericStack(previous, 1), menu.getCarried(),
                    InventoryAction.valueOf(data.getString("interaction"))));
        } else markMaintenanceResource(state, index, GenericStack.fromItemStack(menu.getCarried()));
    }

    private static void markMaintenanceResource(TerminalPlayerState state, int index, @Nullable GenericStack selected) {
        state.maintenance().resource(index, selected == null ? null : selected.what());
    }

    private static int maintenanceIndex(TerminalPlayerState state, CompoundTag data) {
        int index = data.getInt("index");
        if (index < 0 || index >= state.maintenance().size())
            throw new IllegalArgumentException("Invalid terminal maintenance entry");
        return index;
    }

    private static void maintenanceValue(TerminalPlayerState state, CompoundTag data) {
        int index = maintenanceIndex(state, data);
        long value = data.getLong("value");
        switch (data.getString("field")) {
            case "lower" -> state.maintenance().lower(index, value);
            case "upper" -> state.maintenance().upper(index, value);
            case "batch" -> state.maintenance().batch(index, value);
            default -> throw new IllegalArgumentException("Unknown terminal maintenance amount field");
        }
    }

    private static void requireMagnet(ServerPlayer player) {
        if (!ResearchAccess.hasPlayerUpgrade(player, PlayerTerminalResearch.MAGNET))
            throw new IllegalArgumentException("Player magnet research is locked");
    }

    public void send(ServerPlayer player, TerminalPlayerRuntime runtime, @Nullable TerminalConnection connection) {
        if (closed || TerminalAeNavigation.suspended(player, this)) return;
        TerminalPlayerState state = runtime.state();
        CompoundTag snapshot = new CompoundTag();
        snapshot.putBoolean("enabled", true);
        snapshot.putBoolean("connected", connection != null);
        if (connection != null) {
            var machine = ((TerminalMachineMenu) menu).dataEnergistics$machine();
            if (machine != null) snapshot.putLong("machine_position", machine.getBlockPos().asLong());
        }
        snapshot.putString("reason", connection == null ? "offline" : "online");
        snapshot.putString("message", supplyStatus == null ? message : supplyMessage(supplyStatus));
        snapshot.putString("action", lastAction);
        if (preparedHandler != 0) {
            snapshot.putLong("handler_ready", preparedHandler);
            preparedHandler = 0;
        } else if (refill != null) {
            long pending = refill.handlerSequence();
            if (pending != 0) snapshot.putLong("handler_pending", pending);
        }
        if (TerminalCursorActions.usesCursor(lastAction))
            snapshot.put("carried", menu.getCarried().saveOptional(player.registryAccess()));
        snapshot.putString("workspace", state.workspace().id());
        snapshot.putBoolean("substitutes", state.work().substitutes());
        snapshot.putBoolean("fluid_substitutes", state.work().fluidSubstitutes());
        snapshot.putBoolean("record_recipe_type", state.work().recordRecipeType());
        snapshot.putBoolean("magnet_unlocked", ResearchAccess.hasPlayerUpgrade(player, PlayerTerminalResearch.MAGNET));
        snapshot.put("magnet", state.magnet().save(player.registryAccess()));
        snapshot.put("maintenance", runtime.maintenance().snapshot(state.maintenance(), player.registryAccess()));
        snapshot.putInt("maintenance_delete_selection", maintenanceDeleteSelection);
        snapshot.put("pins", state.pins().save(player.registryAccess()));
        snapshot.put("work", state.work().save(player.registryAccess()));
        if (state.workspace().supportsEncoding()) {
            snapshot.put("encoding_preview", TerminalPatternEncoding.encode(player, state).saveOptional(player.registryAccess()));
            long blanks = connection == null ? 0 : connection.storage().getAvailableStacks().get(AEItemKey.of(AEItems.BLANK_PATTERN));
            snapshot.putLong("blank_patterns", blanks);
            snapshot.putBoolean("blank_patterns_craftable", connection != null && !connection.grid().getCraftingService().getCraftingFor(AEItemKey.of(AEItems.BLANK_PATTERN)).isEmpty());
        }
        upload.refresh(player, state, connection, false);
        upload.snapshot(snapshot);
        storage.snapshot(snapshot, connection, player.registryAccess());
        TerminalWorkstation.snapshot(player, state, snapshot);
        snapshot.putLong("sequence", sequence);
        if (!snapshot.equals(previousSnapshot)) {
            PacketDistributor.sendToPlayer(player, new TerminalSnapshotPayload(menu.containerId, id, sequence, snapshot));
            previousSnapshot = snapshot;
        }
    }

    public void close() {
        if (closed) return;
        closed = true;
        refill = null;
        upload.close();
        TerminalAeNavigation.abandon(owner, id);
    }

    void failure(ServerPlayer player) {
        previousSnapshot = null;
        CompoundTag fault = new CompoundTag();
        fault.putBoolean("enabled", true);
        fault.putString("reason", "fault");
        PacketDistributor.sendToPlayer(player, new TerminalSnapshotPayload(menu.containerId, id, sequence, fault));
    }
}
