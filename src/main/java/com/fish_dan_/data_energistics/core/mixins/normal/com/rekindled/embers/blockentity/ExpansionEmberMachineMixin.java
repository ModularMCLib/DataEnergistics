package com.fish_dan_.data_energistics.core.mixins.normal.com.rekindled.embers.blockentity;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;

import com.rekindled.embers.api.power.IEmberCapability;
import com.rekindled.embers.blockentity.AutomaticHammerBlockEntity;
import com.rekindled.embers.blockentity.BeamCannonBlockEntity;
import com.rekindled.embers.blockentity.CinderPlinthBlockEntity;
import com.rekindled.embers.blockentity.CopperCellBlockEntity;
import com.rekindled.embers.blockentity.CopperChargerBlockEntity;
import com.rekindled.embers.blockentity.CrystalCellBlockEntity;
import com.rekindled.embers.blockentity.EmberEmitterBlockEntity;
import com.rekindled.embers.blockentity.EmberInjectorBlockEntity;
import com.rekindled.embers.blockentity.EmberReceiverBlockEntity;
import com.rekindled.embers.blockentity.HearthCoilBlockEntity;
import com.rekindled.embers.blockentity.IgnemReactorBlockEntity;
import com.rekindled.embers.blockentity.InfernoForgeBottomBlockEntity;
import com.rekindled.embers.blockentity.MechanicalPumpBottomBlockEntity;
import com.rekindled.embers.blockentity.MelterBottomBlockEntity;
import com.rekindled.embers.blockentity.StamperBlockEntity;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Restriction(require = @Condition("embers"))
@Mixin(value = {
        AutomaticHammerBlockEntity.class,
        BeamCannonBlockEntity.class,
        CinderPlinthBlockEntity.class,
        CopperCellBlockEntity.class,
        CopperChargerBlockEntity.class,
        CrystalCellBlockEntity.class,
        EmberEmitterBlockEntity.class,
        EmberInjectorBlockEntity.class,
        EmberReceiverBlockEntity.class,
        HearthCoilBlockEntity.class,
        IgnemReactorBlockEntity.class,
        InfernoForgeBottomBlockEntity.class,
        MechanicalPumpBottomBlockEntity.class,
        MelterBottomBlockEntity.class,
        StamperBlockEntity.class
}, remap = false)
public abstract class ExpansionEmberMachineMixin implements ExpansionCapacity {

    @Shadow(remap = false)
    public IEmberCapability capability;

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        if (capability instanceof ExpansionCapacity storage) storage.dataEnergistics$updateExpansionCapacity(level);
    }
}
