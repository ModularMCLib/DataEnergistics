package com.fish_dan_.data_energistics.core.mixins.normal.com.klikli_dev.theurgy;

import com.klikli_dev.theurgy.content.apparatus.reformationarray.SulfuricFluxEmitterBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.reformationarray.SulfuricFluxEmitterSelectedPoint;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Restriction(require = @Condition("theurgy"))
@Mixin(value = SulfuricFluxEmitterBlockEntity.class, remap = false)
public interface SulfuricFluxEmitterAccess {

    @Accessor("sourcePedestals")
    List<SulfuricFluxEmitterSelectedPoint> dataEnergistics$sources();

    @Accessor("targetPedestal")
    @Nullable
    SulfuricFluxEmitterSelectedPoint dataEnergistics$target();

    @Accessor("resultPedestal")
    @Nullable
    SulfuricFluxEmitterSelectedPoint dataEnergistics$result();
}
