package com.fish_dan_.data_energistics.common.weapon.platform.shield;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;

import java.util.Locale;

public record ShieldUpgrades(int capacity, int recovery, int energyPerPoint, int overloadTicks) {

    public static final ShieldUpgrades BASE = of(ObjectLists.emptyList());
    public static final Codec<ShieldUpgrades> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(2000, 100000).fieldOf("capacity").forGetter(ShieldUpgrades::capacity),
            Codec.intRange(20, 1000).fieldOf("recovery").forGetter(ShieldUpgrades::recovery),
            Codec.intRange(25, 100).fieldOf("energy").forGetter(ShieldUpgrades::energyPerPoint),
            Codec.intRange(0, 1200).fieldOf("overload").forGetter(ShieldUpgrades::overloadTicks)).apply(instance, ShieldUpgrades::new));

    public static ShieldUpgrades of(ItemStack chip) {
        return of(ItemResearchUpgrades.of(chip).ids());
    }

    public static ShieldUpgrades of(ObjectList<ResourceLocation> completed) {
        return new ShieldUpgrades(Line.CAPACITY.value(completed), Line.RECOVERY.value(completed),
                Line.EFFICIENCY.value(completed), Line.RESISTANCE.value(completed));
    }

    /** Index zero is the unmodified stat. Each subsequent value corresponds to one research level. */
    public enum Line {

        CAPACITY(2000, 5000, 10000, 25000, 50000, 100000),
        RECOVERY(20, 100, 500, 1000),
        EFFICIENCY(100, 75, 50, 25),
        RESISTANCE(1200, 600, 200, 0);

        public static final ObjectList<Line> ALL = ObjectList.of(values());
        public final ObjectList<ResourceLocation> research;
        private final int[] amounts;

        Line(int... amounts) {
            this.amounts = amounts;
            var prefix = Data_Energistics.id(name().toLowerCase(Locale.ROOT)).withPrefix("biochip/specialized/weapon_platform/shield_").withSuffix("_");
            var ids = new ResourceLocation[amounts.length - 1];
            for (int index = 0; index < ids.length; index++) ids[index] = prefix.withSuffix(Integer.toString(index + 1));
            research = new ObjectImmutableList<>(ids);
        }

        private int value(ObjectList<ResourceLocation> completed) {
            for (int index = research.size() - 1; index >= 0; index--) {
                if (completed.contains(research.get(index))) return amounts[index + 1];
            }
            return amounts[0];
        }
    }
}
