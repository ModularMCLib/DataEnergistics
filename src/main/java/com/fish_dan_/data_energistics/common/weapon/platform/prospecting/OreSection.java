package com.fish_dan_.data_energistics.common.weapon.platform.prospecting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;

public record OreSection(long section, IntList positions, IntList states) {

    private static final Codec<IntList> INTS = Codec.INT.listOf(0, 4096).xmap(IntArrayList::new, values -> values);
    public static final Codec<OreSection> CODEC = RecordCodecBuilder.<OreSection>create(instance -> instance.group(
            Codec.LONG.fieldOf("section").forGetter(OreSection::section),
            INTS.fieldOf("positions").forGetter(OreSection::positions),
            INTS.fieldOf("states").forGetter(OreSection::states)).apply(instance, OreSection::new))
            .comapFlatMap(section -> section.positions.size() == section.states.size() ? DataResult.success(section) :
                    DataResult.error(() -> "Mismatched ore section states"), section -> section);
}
