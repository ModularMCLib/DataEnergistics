package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunTargetType;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/** The same target choices appear in the platform defaults and the individual gun's override. */
@NullMarked
final class GunTargetOptions {

    private final ObjectList<WeaponPlatformToggleRow> rows = new ObjectArrayList<>(GunTargetType.ALL.size());

    GunTargetOptions(String style, Consumer<WeaponPlatformToggleRow> add, Consumer<GunTargetType> toggle) {
        for (var type : GunTargetType.ALL) {
            var row = new WeaponPlatformToggleRow(Component.translatable(type.translationKey), on -> toggle.accept(type));
            row.addClass(style);
            rows.add(row);
            add.accept(row);
        }
    }

    void bind(int mask, boolean editable) {
        for (var type : GunTargetType.ALL) {
            var row = rows.get(type.ordinal());
            row.setActive(editable);
            row.toggle.setOn(type.selected(mask), false);
        }
    }
}
