package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.terminal.player.connection.TerminalQuantumAccess;
import com.fish_dan_.data_energistics.common.weapon.platform.ability.PlatformAbilityRuntime;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunShot;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTarget;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargetScan;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargetSelector;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargeting;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.FloatingGunFlight;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.GunRallyPoint;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.network.NetworkShotPayment;
import com.fish_dan_.data_energistics.common.weapon.platform.prospecting.PlatformOreSurvey;
import com.fish_dan_.data_energistics.common.weapon.platform.shield.PlatformShield;
import com.fish_dan_.data_energistics.common.weapon.platform.shield.ShieldState;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunThermalState;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** One equipped stack's server-thread firing state. Item contents, settings and heat remain component-owned. */
public final class PlatformRuntime {

    public final ServerPlayer player;
    public final ServerLevel level;
    public final ItemStack platform;
    public final WeaponPlatformInventory inventory;
    public final ObjectArrayList<GunStatus> guns = new ObjectArrayList<>();
    public final ObjectLinkedOpenHashSet<UUID> locks = new ObjectLinkedOpenHashSet<>();
    public final PlatformRadar radar = new PlatformRadar();
    public final PlatformAbilityRuntime abilities = new PlatformAbilityRuntime();
    public final PlatformOreSurvey oreSurvey = new PlatformOreSurvey();
    private final @Nullable Deployment[] deployments = new Deployment[WeaponPlatformInventory.CHIP_SLOT];
    private final long[] retryAt = new long[deployments.length];
    public boolean connected;
    public boolean failed;
    public boolean snapshotSyncFailed;
    public boolean sweepingLocks;
    public boolean removingLocks;

    public PlatformRuntime(ServerPlayer player, ItemStack platform) {
        this.player = player;
        this.level = player.serverLevel();
        this.platform = platform;
        this.inventory = new WeaponPlatformInventory(platform);
    }

    public void tick() {
        guns.clear();
        ItemStack chip = inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT);
        int capacity = PlatformChipUpgrades.capacity(chip);
        double cooling = PlatformChipUpgrades.cooling(chip);
        GunTargeting targeting = targeting();
        GunTargetScan scan = scan(targeting);
        boolean attackEnabled = platform.getOrDefault(DEDataComponents.PLATFORM_ATTACK_ENABLED, true);
        var connection = TerminalQuantumAccess.resolve(player);
        connected = connection != null;
        if (connection != null) NetworkShotPayment.refund(platform, connection);
        PlatformShield.tick(this, connection);
        abilities.tick(this, connection);
        locks.removeIf(id -> !(level.getEntity(id) instanceof LivingEntity living) || !scan.inRange(living) || !targeting.canAttack(living));
        long now = level.getGameTime();
        if (player.containerMenu != player.inventoryMenu) sweepingLocks = false;
        if (sweepingLocks) {
            LivingEntity aimed = scan.aimed();
            if (aimed != null) {
                if (removingLocks) {
                    locks.remove(aimed.getUUID());
                } else locks.add(aimed.getUUID());
            }
        }
        for (int slot = 0; slot < deployments.length; slot++) {
            ItemStack gun = slot < capacity ? inventory.getStackInSlot(slot) : ItemStack.EMPTY;
            Deployment deployment = deployments[slot];
            if (gun.isEmpty()) {
                retryAt[slot] = 0;
                if (deployment == null) continue;
                deployment.flight.discard();
                deployments[slot] = null;
                continue;
            }
            GunForm form = GunForm.of(gun);
            GunConfiguration settings = gun.getOrDefault(DEDataComponents.GUN_SETTINGS, GunConfiguration.DEFAULT);
            boolean medical = form == GunForm.MEDICAL;
            boolean enabled = settings.enabled() && (medical || attackEnabled);
            GunThermalState thermal = gun.getOrDefault(DEDataComponents.GUN_THERMAL, GunThermalState.COLD);
            double heat = thermal.currentHeat(now, cooling);
            boolean overheated = thermal.overheated() && heat > 0;
            GunAmmunition selected = medical ? GunAmmunition.BINARY : settings.ammunition();
            if (deployment == null || deployment.flight.isRemoved() || deployment.flight.level() != level) {
                deployment = deploy(slot, form, now);
                deployments[slot] = deployment;
                if (deployment == null) {
                    Vec3 origin = player.getEyePosition();
                    guns.add(new GunStatus(slot, form, heat, overheated, selected, selected, -1, GunState.ERROR, -1, origin, origin));
                    continue;
                }
            }
            FloatingGunFlight flight = deployment.flight;
            GunRallyPoint rally = gun.get(DEDataComponents.GUN_RALLY_POINT);
            GunTarget selectedTarget = deployment.select(scan, form, settings, enabled, now);
            boolean active = connected && !overheated;
            GunTarget accepted = flight.command(player, form, active ? selectedTarget : null, rally);
            GunTarget target = active ? accepted : selectedTarget;
            boolean changed = rally != null && !flight.rallying();
            if (changed) gun.remove(DEDataComponents.GUN_RALLY_POINT);
            GunAmmunition actual = selected;
            long ready = thermal.readyAt();
            GunState state;
            if (!enabled) state = GunState.DISABLED;
            else if (overheated) state = GunState.OVERHEATED;
            else if (!connected) state = GunState.NETWORK;
            else if (now < retryAt[slot]) state = GunState.ERROR;
            else if (target == null) state = GunState.SEARCHING;
            else if (!target.clear()) state = GunState.APPROACHING;
            else if (ready > now) state = GunState.COOLDOWN;
            else {
                // Each shot re-resolves the same public quantum access as the terminal; it does not charge terminal
                // upkeep.
                connection = TerminalQuantumAccess.resolve(player);
                var paid = connection == null ? null : NetworkShotPayment.tryPay(platform, connection, form.energy, selected, selected.amount, medical,
                        ammunition -> GunShot.fire(targeting, target.entity(), target.solution(), ammunition));
                if (paid == null) state = GunState.RESOURCES;
                else if (!paid.accepted()) {
                    retryAt[slot] = now + form.interval;
                    state = GunState.ERROR;
                } else {
                    actual = paid.ammunition();
                    heat = Math.min(100, heat + form.heat);
                    overheated = heat >= 100;
                    ready = now + form.interval;
                    state = overheated ? GunState.OVERHEATED : GunState.FIRING;
                }
            }
            if (heat != thermal.heat() || ready != thermal.readyAt() || overheated != thermal.overheated()) {
                gun.set(DEDataComponents.GUN_THERMAL, new GunThermalState(heat, now, ready, overheated));
                changed = true;
            }
            if (changed) inventory.setStackInSlot(slot, gun);
            int targetId = -1;
            Vec3 origin, destination;
            if (target == null) origin = destination = flight.getBoundingBox().getCenter();
            else {
                targetId = target.entity().getId();
                origin = target.solution().origin();
                destination = target.solution().impact();
            }
            guns.add(new GunStatus(slot, form, heat, overheated, selected, actual, targetId, state, flight.getId(), origin, destination));
        }
    }

    private @Nullable Deployment deploy(int slot, GunForm form, long now) {
        if (now < retryAt[slot]) return null;
        var flight = new FloatingGunFlight(player, platform, slot, form);
        if (level.addFreshEntity(flight)) return new Deployment(flight);
        // Another mod can veto the join. Keep the equipped item and other slots operational.
        retryAt[slot] = now + 20;
        return null;
    }

    /** Releases only derived flight entities; the equipped item remains the source of assembly and heat. */
    public void close() {
        abilities.close(player);
        var shield = platform.getOrDefault(DEDataComponents.PLATFORM_SHIELD, ShieldState.EMPTY);
        if (shield.active()) platform.set(DEDataComponents.PLATFORM_SHIELD, new ShieldState(shield.charge(), shield.overloadedUntil(), false));
        sweepingLocks = false;
        for (Deployment deployment : deployments) if (deployment != null) deployment.flight.discard();
    }

    private GunTargeting targeting() {
        return new GunTargeting(player, platform.getOrDefault(DEDataComponents.PLATFORM_FRIENDLY_PROTECTION, true));
    }

    private GunTargetScan scan(GunTargeting targeting) {
        return new GunTargetScan(targeting, locks, platform.getOrDefault(DEDataComponents.PLATFORM_TARGETS, GunConfiguration.HOSTILE));
    }

    public void toggleLock() {
        LivingEntity aimed = scan(targeting()).aimed();
        if (aimed != null && !locks.remove(aimed.getUUID())) locks.add(aimed.getUUID());
    }

    /** Resolves the pointed surface on the server; an unloaded chunk terminates the ray without loading it. */
    public void rally() {
        Vec3 start = player.getEyePosition(), look = player.getViewVector(1), end = start.add(look.scale(GunTargeting.FIRE_CONTROL_RADIUS));
        var ray = new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player);
        var miss = BlockHitResult.miss(end, Direction.getNearest(-look.x, -look.y, -look.z), BlockPos.containing(end));
        BlockHitResult hit = BlockGetter.traverseBlocks(start, end, ray, (context, position) -> {
            if (!level.getChunkSource().hasChunk(position.getX() >> 4, position.getZ() >> 4)) return miss;
            var state = level.getBlockState(position);
            return level.clipWithInteractionOverride(start, end, position, context.getBlockShape(state, level, position), state);
        }, context -> miss);
        if (hit.getType() != HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.translatable("gui.data_energistics.weapon_platform.rally_no_surface", GunTargeting.FIRE_CONTROL_RADIUS), true);
            return;
        }
        Vec3 anchor = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(1.5));
        BlockPos anchorBlock = BlockPos.containing(anchor);
        if (!level.getWorldBorder().isWithinBounds(anchorBlock) || level.isOutsideBuildHeight(anchorBlock) || !level.getChunkSource().hasChunk(anchorBlock.getX() >> 4, anchorBlock.getZ() >> 4)) return;
        rally(new GunRallyPoint(level.dimension(), anchor));
        player.displayClientMessage(Component.translatable("gui.data_energistics.weapon_platform.rally_set", hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ()), true);
    }

    private void rally(GunRallyPoint rally) {
        int capacity = inventory.capacity();
        for (int slot = 0; slot < capacity; slot++) {
            ItemStack gun = inventory.getStackInSlot(slot);
            if (gun.isEmpty()) continue;
            gun.set(DEDataComponents.GUN_RALLY_POINT, rally);
            inventory.setStackInSlot(slot, gun);
        }
    }

    /** The selector lives exactly as long as its deployed entity. Only the player's manual locks outlive it. */
    private record Deployment(FloatingGunFlight flight, GunTargetSelector selector) {

        private Deployment(FloatingGunFlight flight) {
            this(flight, new GunTargetSelector(flight, flight::canPursue));
        }

        private @Nullable GunTarget select(GunTargetScan scan, GunForm form, GunConfiguration settings, boolean enabled, long now) {
            if (!enabled) {
                selector.clear();
                return null;
            }
            if (flight.form() != form) selector.clear();
            return selector.select(scan, form, settings, now);
        }
    }

    public record GunStatus(int slot, GunForm form, double heat, boolean overheated, GunAmmunition selected, GunAmmunition actual, int target, GunState state,
                            int flight, Vec3 origin, Vec3 destination) {}
}
