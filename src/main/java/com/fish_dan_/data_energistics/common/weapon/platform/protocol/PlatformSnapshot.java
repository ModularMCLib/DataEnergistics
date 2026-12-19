package com.fish_dan_.data_energistics.common.weapon.platform.protocol;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.terminal.player.connection.TerminalQuantumAccess;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunTargetType;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks.Feature;
import com.fish_dan_.data_energistics.common.weapon.platform.runtime.PlatformRuntime;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.SuppressedEffects;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;

/** One immutable update shared by the complete menu and the tactical HUD. */
public record PlatformSnapshot(boolean present, boolean connected, PlatformUnlocks unlocks, boolean hudEnabled,
                               boolean friendlyProtection, boolean attackEnabled, boolean failed, int capacity, IntSet locks,
                               int targetMask,
                               ObjectList<GunSnapshot> guns, PlatformNetworkSnapshot network, PlatformSystemsSnapshot systems,
                               SuppressedEffects effects) {

    public static final PlatformSnapshot EMPTY = new PlatformSnapshot(false, false, PlatformUnlocks.NONE, true, true, true,
            false, 2, IntSets.emptySet(), GunConfiguration.DEFAULT.targetMask(), ObjectLists.emptyList(),
            PlatformNetworkSnapshot.EMPTY, PlatformSystemsSnapshot.EMPTY, SuppressedEffects.DEFAULT);
    public static final Codec<PlatformSnapshot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("present").forGetter(PlatformSnapshot::present),
            Codec.BOOL.fieldOf("connected").forGetter(PlatformSnapshot::connected),
            PlatformUnlocks.CODEC.fieldOf("unlocks").forGetter(PlatformSnapshot::unlocks),
            Codec.BOOL.optionalFieldOf("hud_enabled", true).forGetter(PlatformSnapshot::hudEnabled),
            Codec.BOOL.fieldOf("protection").forGetter(PlatformSnapshot::friendlyProtection),
            Codec.BOOL.optionalFieldOf("attack_enabled", true).forGetter(PlatformSnapshot::attackEnabled),
            Codec.BOOL.fieldOf("failed").forGetter(PlatformSnapshot::failed),
            Codec.intRange(2, WeaponPlatformInventory.CHIP_SLOT).fieldOf("capacity").forGetter(PlatformSnapshot::capacity),
            Codec.INT.listOf().xmap(list -> IntSets.unmodifiable(new IntOpenHashSet(list)), IntArrayList::new).fieldOf("locks")
                    .forGetter(PlatformSnapshot::locks),
            Codec.intRange(0, GunTargetType.ALL_MASK).fieldOf("target_mask").forGetter(PlatformSnapshot::targetMask),
            GunSnapshot.CODEC.listOf(0, WeaponPlatformInventory.CHIP_SLOT)
                    .<ObjectList<GunSnapshot>>xmap(ObjectArrayList::new, list -> list).fieldOf("guns")
                    .forGetter(PlatformSnapshot::guns),
            PlatformNetworkSnapshot.CODEC.fieldOf("network").forGetter(PlatformSnapshot::network),
            PlatformSystemsSnapshot.CODEC.fieldOf("systems").forGetter(PlatformSnapshot::systems),
            SuppressedEffects.CODEC.optionalFieldOf("effects", SuppressedEffects.DEFAULT).forGetter(PlatformSnapshot::effects))
            .apply(instance, PlatformSnapshot::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlatformSnapshot> STREAM_CODEC = ByteBufCodecs
            .fromCodecWithRegistries(CODEC);

    public boolean hud() {
        return unlocks.has(Feature.TACTICAL_HUD);
    }

    public static PlatformSnapshot capture(PlatformRuntime runtime) {
        var upgrades = runtime.inventory.upgrades();
        boolean protection = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_FRIENDLY_PROTECTION, true);
        boolean hudEnabled = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_ENABLED, true);
        boolean showGuidance = hudEnabled && upgrades.unlocks.has(Feature.TACTICAL_HUD);
        var guns = new ObjectArrayList<GunSnapshot>(runtime.guns.size());
        for (var gun : runtime.guns) {
            ItemStack item = runtime.inventory.getStackInSlot(gun.slot());
            if (item.isEmpty()) continue;
            boolean visible = showGuidance && gun.target() >= 0 && runtime.sight.visible(gun.target());
            guns.add(GunSnapshot.capture(gun.slot(), item, gun.thermal().heat(), gun.thermal().overheated(), gun.actual(),
                    visible ? gun.target() : -1, gun.state(), gun.flight(), gun.origin(),
                    visible ? gun.destination() : gun.origin()));
        }
        var locks = new IntOpenHashSet(runtime.locks.size());
        for (var id : runtime.locks) {
            if (runtime.level.getEntity(id) instanceof LivingEntity living) locks.add(living.getId());
        }
        var connection = TerminalQuantumAccess.resolve(runtime.player);
        return new PlatformSnapshot(true, connection != null, upgrades.unlocks, hudEnabled, protection,
                runtime.platform.getOrDefault(DEDataComponents.PLATFORM_ATTACK_ENABLED, true), runtime.failed,
                upgrades.capacity, IntSets.unmodifiable(locks),
                runtime.platform.getOrDefault(DEDataComponents.PLATFORM_TARGETS, GunConfiguration.DEFAULT.targetMask()),
                ObjectLists.unmodifiable(guns),
                connection == null ? PlatformNetworkSnapshot.EMPTY : PlatformNetworkSnapshot.capture(connection),
                PlatformSystemsSnapshot.capture(runtime),
                runtime.platform.getOrDefault(DEDataComponents.PLATFORM_EFFECT_SUPPRESSION, SuppressedEffects.DEFAULT));
    }
}
