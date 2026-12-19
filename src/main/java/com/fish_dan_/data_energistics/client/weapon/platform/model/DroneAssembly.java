package com.fish_dan_.data_energistics.client.weapon.platform.model;

import com.fish_dan_.data_energistics.client.weapon.platform.animation.DronePose;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.client.resources.model.ModelResourceLocation;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/** The default pairs for the five item forms. Frame and weapon geometry stay interchangeable. */
@NullMarked
public record DroneAssembly(DroneAirframe airframe, DroneWeapon weapon) {

    public static final ObjectList<ModelResourceLocation> PARTS;
    private static final ObjectList<DroneAssembly> FORMS = new ObjectArrayList<>(GunForm.ALL.size());

    static {
        var parts = new ObjectArrayList<ModelResourceLocation>();
        var poses = new PoseStack();
        for (var frame : DroneAirframe.values()) frame.pose(poses, DronePose.PARKED, parts::add);
        for (var weapon : DroneWeapon.values()) weapon.pose(poses, DronePose.PARKED, parts::add);
        PARTS = ObjectList.of(parts.toArray(ModelResourceLocation[]::new));

        for (GunForm form : GunForm.ALL) FORMS.add(switch (form) {
            case NORMAL -> new DroneAssembly(DroneAirframe.WHITE, DroneWeapon.NORMAL);
            case MEDICAL -> new DroneAssembly(DroneAirframe.WHITE, DroneWeapon.MEDICAL);
            case SNIPER -> new DroneAssembly(DroneAirframe.BLACK, DroneWeapon.SNIPER);
            case PLASMA -> new DroneAssembly(DroneAirframe.BLACK, DroneWeapon.PLASMA);
            case GRENADE -> new DroneAssembly(DroneAirframe.BLACK, DroneWeapon.GRENADE);
        });
    }

    public static DroneAssembly forForm(GunForm form) {
        return FORMS.get(form.ordinal());
    }

    /** Each part is consumed immediately with its local transform on the caller's stack. */
    public void pose(PoseStack poses, DronePose pose, Consumer<ModelResourceLocation> part) {
        airframe.pose(poses, pose, part);
        weapon.pose(poses, pose, part);
    }
}
