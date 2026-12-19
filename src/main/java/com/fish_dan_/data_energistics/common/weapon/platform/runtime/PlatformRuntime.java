package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.terminal.player.connection.TerminalQuantumAccess;
import com.fish_dan_.data_energistics.common.weapon.platform.ability.PlatformAbilityRuntime;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargetScan;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargeting;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.GunRallyPoint;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunLockAction;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks.Feature;
import com.fish_dan_.data_energistics.common.weapon.platform.network.NetworkShotPayment;
import com.fish_dan_.data_energistics.common.weapon.platform.prospecting.PlatformOreSurvey;
import com.fish_dan_.data_energistics.common.weapon.platform.shield.PlatformShield;
import com.fish_dan_.data_energistics.common.weapon.platform.shield.ShieldState;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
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
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.UUID;

/** One equipped stack's server-thread firing state. Item contents, settings and heat remain component-owned. */
public final class PlatformRuntime {

    public final ServerPlayer player;
    public final ServerLevel level;
    public final ItemStack platform;
    public final WeaponPlatformInventory inventory;
    public final TargetSight sight;
    public final ObjectList<GunSlot.Status> guns = new ObjectArrayList<>(WeaponPlatformInventory.CHIP_SLOT);
    public final ObjectLinkedOpenHashSet<UUID> locks = new ObjectLinkedOpenHashSet<>();
    private final PlatformRadar radar = new PlatformRadar();
    public final PlatformAbilityRuntime abilities = new PlatformAbilityRuntime();
    public final PlatformOreSurvey oreSurvey = new PlatformOreSurvey();
    private final MountedGuns mounted;
    private final ScoutDispatch scouts;
    private final GunSlot[] slots = new GunSlot[WeaponPlatformInventory.CHIP_SLOT];
    public boolean failed;
    public boolean snapshotSyncFailed;
    private GunLockAction sweep = GunLockAction.STOP;

    public PlatformRuntime(ServerPlayer player, ItemStack platform) {
        this.player = player;
        this.level = player.serverLevel();
        this.platform = platform;
        this.inventory = new WeaponPlatformInventory(platform);
        sight = new TargetSight(player);
        mounted = new MountedGuns(platform);
        scouts = new ScoutDispatch(mounted);
        for (int index = 0; index < slots.length; index++) slots[index] = new GunSlot(index, platform, mounted);
    }

    public void tick() {
        guns.clear();
        var chip = inventory.upgrades();
        GunTargeting targeting = targeting();
        GunTargetScan scan = scan(targeting);
        boolean attackEnabled = platform.getOrDefault(DEDataComponents.PLATFORM_ATTACK_ENABLED, true);
        var connection = TerminalQuantumAccess.resolve(player);
        if (connection != null) NetworkShotPayment.refund(platform, connection);
        PlatformShield.tick(this, connection);
        abilities.tick(this, connection);
        locks.removeIf(id -> !(level.getEntity(id) instanceof LivingEntity living) || !scan.inRange(living) ||
                !targeting.canAttack(living));
        long now = level.getGameTime();
        var tick = new GunSlot.Tick(scan, chip.capacity, attackEnabled, connection != null, chip.cooling, now);
        boolean thermal = (abilities.active & PlatformAbility.THERMAL_IMAGING.flag) != 0;
        boolean linked = chip.unlocks.has(Feature.RADAR);
        sight.begin(thermal);
        boolean canScout = linked && attackEnabled && tick.connected();
        if (canScout) {
            for (var slot : slots) slot.relayTo(sight, tick);
        }
        boolean newContact = scouts.confirm(tick, sight, canScout);
        scan.sensors(thermal, linked ? sight::visible : null, newContact);
        if (player.containerMenu != player.inventoryMenu) sweep = GunLockAction.STOP;
        if (sweep != GunLockAction.STOP) updateLock(scan, sweep);
        try {
            for (int i = 0; i < slots.length; i++) {
                var status = slots[i].tick(tick, scouts.orderFor(i));
                if (status != null) guns.add(status);
            }
        } finally {
            mounted.flush();
        }
        radar.tick(this, targeting);
        if (canScout) scouts.assign(tick, guns, sight.echoes);
    }

    /** Releases only derived flight entities; the equipped item remains the source of assembly and heat. */
    public void close() {
        abilities.close(player);
        var shield = platform.getOrDefault(DEDataComponents.PLATFORM_SHIELD, ShieldState.EMPTY);
        if (shield.active())
            platform.set(DEDataComponents.PLATFORM_SHIELD, new ShieldState(shield.charge(), shield.overloadedUntil(), false));
        sweep = GunLockAction.STOP;
        for (var slot : slots) slot.close();
    }

    private GunTargeting targeting() {
        return new GunTargeting(player, platform.getOrDefault(DEDataComponents.PLATFORM_FRIENDLY_PROTECTION, true));
    }

    private GunTargetScan scan(GunTargeting targeting) {
        return new GunTargetScan(targeting, locks,
                platform.getOrDefault(DEDataComponents.PLATFORM_TARGETS, GunConfiguration.DEFAULT.targetMask()));
    }

    public void lock(GunLockAction action) {
        if (action != GunLockAction.TOGGLE) {
            sweep = action;
            return;
        }
        updateLock(scan(targeting()), action);
    }

    /** A blind tap may release an existing order, but cannot identify a new target. */
    private void updateLock(GunTargetScan scan, GunLockAction action) {
        LivingEntity aimed = scan.aimed();
        if (aimed == null) return;
        var id = aimed.getUUID();
        if (action == GunLockAction.REMOVE) {
            locks.remove(id);
            return;
        }
        if (action == GunLockAction.TOGGLE && locks.remove(id)) return;
        if (sight.visible(aimed)) locks.add(id);
    }

    /** Resolves the pointed surface on the server; an unloaded chunk terminates the ray without loading it. */
    public void rally() {
        Vec3 start = player.getEyePosition(), look = player.getViewVector(1),
                end = start.add(look.scale(GunTargeting.FIRE_CONTROL_RADIUS));
        var ray = new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player);
        var miss = BlockHitResult.miss(end, Direction.getNearest(-look.x, -look.y, -look.z), BlockPos.containing(end));
        BlockHitResult hit = BlockGetter.traverseBlocks(start, end, ray, (context, position) -> {
            if (!level.getChunkSource().hasChunk(position.getX() >> 4, position.getZ() >> 4)) return miss;
            var state = level.getBlockState(position);
            return level.clipWithInteractionOverride(start, end, position, context.getBlockShape(state, level, position),
                    state);
        }, context -> miss);
        if (hit.getType() != HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.translatable("gui.data_energistics.weapon_platform.rally_no_surface",
                    GunTargeting.FIRE_CONTROL_RADIUS), true);
            return;
        }
        Vec3 anchor = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(1.5));
        BlockPos anchorBlock = BlockPos.containing(anchor);
        if (!level.getWorldBorder().isWithinBounds(anchorBlock) || level.isOutsideBuildHeight(anchorBlock) ||
                !level.getChunkSource().hasChunk(anchorBlock.getX() >> 4, anchorBlock.getZ() >> 4))
            return;
        rally(new GunRallyPoint(level.dimension(), anchor));
        player.displayClientMessage(Component.translatable("gui.data_energistics.weapon_platform.rally_set",
                hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ()), true);
    }

    private void rally(GunRallyPoint rally) {
        int capacity = inventory.upgrades().capacity;
        for (int slot = 0; slot < capacity; slot++) {
            ItemStack gun = mounted.get(slot);
            if (gun.isEmpty()) continue;
            gun.set(DEDataComponents.GUN_RALLY_POINT, rally);
            mounted.changed(slot);
        }
        mounted.flush();
    }
}
