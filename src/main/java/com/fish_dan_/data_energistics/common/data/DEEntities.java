package com.fish_dan_.data_energistics.common.data;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.entity.anvil.FallingDigitalAnvilEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.entity.explosive.DataNukePrimedEntity;
import com.fish_dan_.data_energistics.common.entity.explosive.TntConfigurablePrimedEntity;
import com.fish_dan_.data_energistics.common.entity.projectile.MatterConvergingBoltEntity;
import com.fish_dan_.data_energistics.common.entity.projectile.OrbitalAnnihilatorProjectileEntity;
import com.fish_dan_.data_energistics.common.entity.projectile.OrbitingLightSaberEntity;
import com.fish_dan_.data_energistics.common.entity.projectile.SanctifierBladeEntity;
import com.fish_dan_.data_energistics.common.entity.projectile.SwordQiEntity;
import com.fish_dan_.data_energistics.common.entity.projectile.ThrownLightSaberEntity;
import com.fish_dan_.data_energistics.common.entity.resource.DispersingDataEntity;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.FloatingGunFlight;
import com.fish_dan_.data_energistics.common.weapon.platform.projectile.FloatingGunProjectile;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DEEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Data_Energistics.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<FloatingGunFlight>> FLOATING_GUN_FLIGHT = ENTITY_TYPES.register("floating_gun_flight", () -> EntityType.Builder
            .<FloatingGunFlight>of(FloatingGunFlight::new, MobCategory.MISC).sized(0.5F, 0.3F)
            .clientTrackingRange(8).updateInterval(1).noSave().fireImmune().build("floating_gun_flight"));

    public static final DeferredHolder<EntityType<?>, EntityType<FloatingGunProjectile>> FLOATING_GUN_PROJECTILE = ENTITY_TYPES.register("floating_gun_projectile", () -> EntityType.Builder
            .<FloatingGunProjectile>of(FloatingGunProjectile::new, MobCategory.MISC).sized(0.15F, 0.15F)
            .clientTrackingRange(8).updateInterval(1).build("floating_gun_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<FallingDigitalAnvilEntity>> FALLING_DIGITAL_ANVIL = ENTITY_TYPES.register("falling_digital_anvil", () -> EntityType.Builder
            .<FallingDigitalAnvilEntity>of(FallingDigitalAnvilEntity::new, MobCategory.MISC)
            .sized(0.98F, 0.98F)
            .clientTrackingRange(10)
            .updateInterval(20)
            .build("falling_digital_anvil"));

    public static final DeferredHolder<EntityType<?>, EntityType<DispersingDataEntity>> DISPERSING_DATA = ENTITY_TYPES.register("dispersing_data", () -> EntityType.Builder
            .<DispersingDataEntity>of(DispersingDataEntity::new, MobCategory.MISC)
            .sized(0.25F, 0.25F)
            .eyeHeight(0.125F)
            .clientTrackingRange(8)
            .updateInterval(1)
            .build("dispersing_data"));
    public static final DeferredHolder<EntityType<?>, EntityType<MatterConvergingBoltEntity>> MATTER_CONVERGING_BOLT = ENTITY_TYPES.register("matter_converging_bolt", () -> EntityType.Builder
            .<MatterConvergingBoltEntity>of(MatterConvergingBoltEntity::new, MobCategory.MISC)
            .sized(0.25F, 0.25F)
            .clientTrackingRange(8)
            .updateInterval(1)
            .setShouldReceiveVelocityUpdates(false)
            .build("matter_converging_bolt"));
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownLightSaberEntity>> THROWN_LIGHT_SABER = ENTITY_TYPES.register("thrown_light_saber", () -> EntityType.Builder
            .<ThrownLightSaberEntity>of(ThrownLightSaberEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .clientTrackingRange(8)
            .updateInterval(1)
            .build("thrown_light_saber"));
    public static final DeferredHolder<EntityType<?>, EntityType<OrbitingLightSaberEntity>> ORBITING_LIGHT_SABER = ENTITY_TYPES.register("orbiting_light_saber", () -> EntityType.Builder
            .<OrbitingLightSaberEntity>of(OrbitingLightSaberEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F).clientTrackingRange(16).updateInterval(1).build("orbiting_light_saber"));
    public static final DeferredHolder<EntityType<?>, EntityType<SanctifierBladeEntity>> SANCTIFIER_BLADE = ENTITY_TYPES.register("sanctifier_blade", () -> EntityType.Builder
            .<SanctifierBladeEntity>of(SanctifierBladeEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F).clientTrackingRange(16).updateInterval(1).build("sanctifier_blade"));
    public static final DeferredHolder<EntityType<?>, EntityType<SwordQiEntity>> SWORD_QI = ENTITY_TYPES.register("sword_qi", () -> EntityType.Builder
            .<SwordQiEntity>of(SwordQiEntity::new, MobCategory.MISC).sized(SwordQiEntity.WIDTH, SwordQiEntity.HEIGHT).eyeHeight(0)
            .clientTrackingRange(8).updateInterval(1).noSave().noSummon().build("sword_qi"));
    public static final DeferredHolder<EntityType<?>, EntityType<TntConfigurablePrimedEntity>> TNT_CONFIGURABLE_PRIMED = ENTITY_TYPES.register("tnt_configurable_primed", () -> EntityType.Builder
            .<TntConfigurablePrimedEntity>of(TntConfigurablePrimedEntity::new, MobCategory.MISC)
            .sized(0.98F, 0.98F)
            .clientTrackingRange(10)
            .updateInterval(10)
            .build("tnt_configurable_primed"));
    public static final DeferredHolder<EntityType<?>, EntityType<DataNukePrimedEntity>> DATA_NUKE_PRIMED = ENTITY_TYPES.register("digital_annihilator_primed", () -> EntityType.Builder
            .<DataNukePrimedEntity>of(DataNukePrimedEntity::new, MobCategory.MISC)
            .sized(0.98F, 0.98F)
            .clientTrackingRange(10)
            .updateInterval(10)
            .build("digital_annihilator_primed"));

    public static final DeferredHolder<EntityType<?>, EntityType<OrbitalAnnihilatorProjectileEntity>> ORBITAL_ANNIHILATOR_PROJECTILE = ENTITY_TYPES.register("orbital_annihilator_projectile", () -> EntityType.Builder
            .<OrbitalAnnihilatorProjectileEntity>of(OrbitalAnnihilatorProjectileEntity::new, MobCategory.MISC)
            .sized(0.25F, 0.8F)
            .clientTrackingRange(64)
            .updateInterval(1)
            .build("orbital_annihilator_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<DollEntity>> DOLL = ENTITY_TYPES.register("doll", () -> EntityType.Builder
            .of(DollEntity::new, MobCategory.MISC).sized(0.62F, 0.95F).eyeHeight(0.7F)
            .clientTrackingRange(8).updateInterval(2).build("doll"));

    private DEEntities() {}

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DOLL.get(), DollEntity.attributes().build());
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
        modEventBus.addListener(DEEntities::registerAttributes);
    }
}
