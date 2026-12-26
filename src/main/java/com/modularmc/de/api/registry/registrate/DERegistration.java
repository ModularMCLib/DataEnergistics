package com.modularmc.de.api.registry.registrate;

import com.modularmc.de.DataEnergistics;
import com.modularmc.registrate.AbstractRegistrate;
import com.modularmc.registrate.localization.MinecraftLocale;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class DERegistration extends AbstractRegistrate<DERegistration> {

    // TODO: Attach Registrate to the mod event bus when content registration is added.
    public static final DERegistration REGISTRATE = new DERegistration();

    private DERegistration() {
        super(DataEnergistics.MOD_ID);
        sourceLocale(MinecraftLocale.EN_US);
    }
}
