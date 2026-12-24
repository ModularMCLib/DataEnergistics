/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import it.unimi.dsi.fastutil.ints.IntList;

import java.util.Locale;
import java.util.Objects;

/**
 * Factory planner mode theme tokens paired with {@link CirrusPalette}.
 *
 * <p>
 * Light theme strictly implements the finalized Cyanotype Paper ("Option B") palette from
 * {@code docs/factory/factory_ui_spec.md} §2.6 and the source-origin palettes from
 * {@code docs/factory/factory_layout_v2_spec.md} §5.2.
 */
public record CirrusFactoryPalette(
                                   boolean dark,
                                   int modeSingleAccent,
                                   int modeFactoryAccent,
                                   int modeFactoryAccentDeep,
                                   int modeFactoryTintBg,
                                   int modeFactoryCanvas,
                                   int modeFactoryGridMinor,
                                   int modeFactoryGridMajor,
                                   int modeFactoryRivet,
                                   int modeReverseAccent,
                                   int modeReverseTintBg,
                                   int layerSteadyInk,
                                   int layerBuildAccent,
                                   int layerBuildTintBg,
                                   int layerBuildHatch,
                                   int utilLow,
                                   int utilHealthy,
                                   int utilNearFull,
                                   int utilBottleneck,
                                   int utilTrack,
                                   int utilTick,
                                   int energyEu,
                                   int energyFe,
                                   int energyAe,
                                   int energyMana,
                                   int energyVis,
                                   int energySu,
                                   int energyFuel,
                                   int byproductVoid,
                                   int byproductRecycle,
                                   int byproductNoSurplus,
                                   int byproductRevenue,
                                   int warnUnknownDuration,
                                   int warnUnknownHatch,
                                   int hintManualCraft,
                                   int conflictInk,
                                   int conflictTintBg,
                                   int edgeItemFlow,
                                   int edgeFluidFlow,
                                   int edgeRecycleFlow,
                                   int edgeBottleneckFlow,
                                   int edgeLabelPlate,
                                   int edgeLabelBorder,
                                   int portNubIdle,
                                   int inkOutline,
                                   int slotSurface,
                                   int slotBevelDark,
                                   int slotBevelLight,
                                   int badgePlate,
                                   int sourceRolePrimary,
                                   int sourceRoleByproduct,
                                   int sourceRoleRecycle,
                                   int sourceRoleAutoLine,
                                   int sourceRoleExternal,
                                   int sourceRoleCatalyst,
                                   IntList originPalette) {

    /** 14-color full-hue origin palette for Obsidian Blueprint (all >= 5.24:1 against #1C2528). */
    public static final IntList obsidianOriginPalette = IntList.of(
            0xFF60A5FA,
            0xFFFB923C,
            0xFF4ADE80,
            0xFFC084FC,
            0xFFF87171,
            0xFF22D3EE,
            0xFFFACC15,
            0xFFF472B6,
            0xFF2DD4BF,
            0xFF818CF8,
            0xFFD9A066,
            0xFFA3E635,
            0xFF38BDF8,
            0xFFFB7185);

    /** 14-color full-hue origin palette for Cyanotype Paper (all >= 3.71:1 against #D6E2E1). */
    public static final IntList cyanotypeOriginPalette = IntList.of(
            0xFF1D4ED8,
            0xFFC2410C,
            0xFF15803D,
            0xFF7E22CE,
            0xFFB91C1C,
            0xFF0E7490,
            0xFFA16207,
            0xFFBE185D,
            0xFF0F766E,
            0xFF4338CA,
            0xFF6D4C1D,
            0xFF4D7C0F,
            0xFF0369A1,
            0xFF9F1239);

    public static final CirrusFactoryPalette obsidianBlueprint = new CirrusFactoryPalette(
            true,
            0xFF63BCFC,
            0xFF3CCB9F,
            0xFF1F6E58,
            0x1F3CCB9F,
            0xFF1C2528,
            0x33BFF2E0,
            0x1FBFF2E0,
            0x593CCB9F,
            0xFFF08AC6,
            0x1FF08AC6,
            0xFF3CCB9F,
            0xFFD9A95B,
            0x1FD9A95B,
            0x38D9A95B,
            0xFF8AA4C2,
            0xFF56DB8B,
            0xFFF6BD4B,
            0xFFFF7A59,
            0xFF222834,
            0x66F2F5FA,
            0xFFE8D44D,
            0xFFFF8F6B,
            0xFFB49CFF,
            0xFF6FD3FF,
            0xFFF29AD8,
            0xFFD8B67E,
            0xFFE39A5C,
            0xFF9BA8BC,
            0xFFCBA8FF,
            0xFFFF858E,
            0xFF56DB8B,
            0xFFF6BD4B,
            0x2EF6BD4B,
            0xFFE7B37E,
            0xFFFF858E,
            0x24FF858E,
            0xD9AABBD0,
            0xD98FCBE8,
            0xE6CBA8FF,
            0xFFFF7A59,
            0xF2222834,
            0xFF434C5E,
            0xFF687386,
            0xFF161A22,
            0xFF666E7D,
            0xFF2A2F3A,
            0xFF8A92A2,
            0xE6181C24,
            0xFF60A5FA,
            0xFFFACC15,
            0xFFC084FC,
            0xFF2DD4BF,
            0xFFFB7185,
            0xFFCBD5E1,
            obsidianOriginPalette);

    /** Cyanotype Paper ("Option B") light factory palette. */
    public static final CirrusFactoryPalette cyanotypePaper = new CirrusFactoryPalette(
            false,
            0xFF1C5FD6,
            0xFF0B7A60,
            0xFF096A53,
            0x1C0B7A60,
            0xFFD6E2E1,
            0x400D4A44,
            0x2A0D4A44,
            0x730B7A60,
            0xFFA3307A,
            0x1CA3307A,
            0xFF0B7A60,
            0xFF87590C,
            0x1F87590C,
            0x3387590C,
            0xFF56708F,
            0xFF1C7838,
            0xFF8A5A00,
            0xFFBD3D18,
            0xFFC9D3DE,
            0x80111826,
            0xFF6C5E00,
            0xFFAE3B20,
            0xFF5A3CC4,
            0xFF08699A,
            0xFF9E317C,
            0xFF7A581E,
            0xFF964A12,
            0xFF667085,
            0xFF673BBE,
            0xFFBA2828,
            0xFF1C7838,
            0xFF8A5A00,
            0x33B07A00,
            0xFF874C1A,
            0xFFBA2828,
            0x1CBA2828,
            0xE0394456,
            0xE0156690,
            0xE6673BBE,
            0xFFBD3D18,
            0xF2F5F8FB,
            0xFF95A2B4,
            0xFF8590A3,
            0xFF3A4556,
            0xFF8E99A6,
            0xFF64707F,
            0xFFE8EDF3,
            0xF2F5F8FB,
            0xFF1D4ED8,
            0xFFA16207,
            0xFF7E22CE,
            0xFF0F766E,
            0xFFBE123C,
            0xFF475569,
            cyanotypeOriginPalette);

    /** 14-color full-hue origin palette for Cirrus Daylight (OKLCH L=0.56, C=0.14; spec §6.4). */
    public static final IntList daylightOriginPalette = IntList.of(CirrusDaylightTokens.Ramps.origins.stream()
            .mapToInt(CirrusDaylightTokens.Ramp::line).toArray());

    /** Legacy alias for {@link #cyanotypePaper}. */
    @Deprecated(forRemoval = false)
    public static final CirrusFactoryPalette atelierStone = cyanotypePaper;

    /** Cirrus Daylight light factory palette (spec §7, derived from {@link CirrusDaylightTokens}). */
    public static final CirrusFactoryPalette cirrusDaylight = new CirrusFactoryPalette(
            false,
            CirrusDaylightTokens.Ramps.blue.ink(),
            CirrusDaylightTokens.Ramps.teal.ink(),
            CirrusDaylightTokens.Ramps.teal.deep(),
            CirrusDaylightTokens.withAlphaByte(CirrusDaylightTokens.Ramps.teal.ink(), 0x18),
            CirrusDaylightTokens.Extra.factoryCanvas,
            CirrusDaylightTokens.Alpha.factoryGridMinor,
            CirrusDaylightTokens.Alpha.factoryGridMajor,
            0x00000000,
            CirrusDaylightTokens.Ramps.magenta.ink(),
            CirrusDaylightTokens.withAlphaByte(CirrusDaylightTokens.Ramps.magenta.ink(), 0x18),
            CirrusDaylightTokens.Ramps.teal.ink(),
            CirrusDaylightTokens.Ramps.amber.ink(),
            CirrusDaylightTokens.withAlphaByte(CirrusDaylightTokens.Ramps.amber.ink(), 0x18),
            CirrusDaylightTokens.withAlphaByte(CirrusDaylightTokens.Ramps.amber.ink(), 0x1E),
            CirrusDaylightTokens.Extra.utilLow,
            CirrusDaylightTokens.Ramps.green.line(),
            CirrusDaylightTokens.Ramps.amber.line(),
            CirrusDaylightTokens.Ramps.red.line(),
            CirrusDaylightTokens.Neutral.recessed,
            CirrusDaylightTokens.Alpha.scrim,
            CirrusDaylightTokens.Extra.energyEu,
            CirrusDaylightTokens.Ramps.orange.ink(),
            CirrusDaylightTokens.Ramps.violet.ink(),
            CirrusDaylightTokens.Ramps.cyan.ink(),
            CirrusDaylightTokens.Ramps.magenta.ink(),
            CirrusDaylightTokens.Extra.energySu,
            CirrusDaylightTokens.Extra.energyFuel,
            CirrusDaylightTokens.Neutral.textMuted,
            CirrusDaylightTokens.Ramps.violet.ink(),
            CirrusDaylightTokens.Ramps.red.ink(),
            CirrusDaylightTokens.Ramps.green.ink(),
            CirrusDaylightTokens.Ramps.amber.ink(),
            CirrusDaylightTokens.withAlphaByte(CirrusDaylightTokens.Ramps.amber.line(), 0x1F),
            CirrusDaylightTokens.Ramps.orange.ink(),
            CirrusDaylightTokens.Ramps.red.ink(),
            CirrusDaylightTokens.withAlphaByte(CirrusDaylightTokens.Ramps.red.ink(), 0x14),
            CirrusDaylightTokens.Neutral.edgeMaterial,
            CirrusDaylightTokens.Ramps.cyan.line(),
            CirrusDaylightTokens.Ramps.violet.line(),
            CirrusDaylightTokens.Ramps.red.line(),
            CirrusDaylightTokens.Alpha.labelPlate,
            CirrusDaylightTokens.Neutral.borderDefault,
            CirrusDaylightTokens.Neutral.borderStrong,
            CirrusDaylightTokens.Neutral.borderCard,
            CirrusDaylightTokens.Neutral.slotCavity,
            CirrusDaylightTokens.Neutral.slotShadow,
            CirrusDaylightTokens.Neutral.buttonFace,
            CirrusDaylightTokens.Alpha.labelPlate,
            CirrusDaylightTokens.Ramps.blue.line(),
            CirrusDaylightTokens.Ramps.amber.line(),
            CirrusDaylightTokens.Ramps.violet.line(),
            CirrusDaylightTokens.Ramps.teal.line(),
            CirrusDaylightTokens.Ramps.red.line(),
            CirrusDaylightTokens.Neutral.textMuted,
            daylightOriginPalette);

    public CirrusFactoryPalette {
        originPalette = IntList.of(Objects.requireNonNull(originPalette, "originPalette").toIntArray());
        if (originPalette.isEmpty()) {
            throw new IllegalArgumentException("originPalette must not be empty");
        }
    }

    public int originColorCount() {
        return originPalette.size();
    }

    public int originColor(int index) {
        return originPalette.getInt(Math.floorMod(index, originPalette.size()));
    }

    /**
     * Utilization tier color: <50% low, 50-84% healthy, 85-100% busy/full; red only when actually bottlenecked by a
     * cap.
     */
    public int utilizationColor(double utilization, boolean bottleneck) {
        if (bottleneck) {
            return utilBottleneck;
        }
        if (utilization >= 0.85) {
            return utilNearFull;
        }
        if (utilization >= 0.50) {
            return utilHealthy;
        }
        return utilLow;
    }

    /** Label ink for a distinct energy channel (never combines incompatible energy systems). */
    public int energyChannelColor(String channelKey) {
        String lower = channelKey == null ? "" : channelKey.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        String path = colon >= 0 ? lower.substring(colon + 1) : lower;
        if (path.equals("eu") || path.contains("gregtech") || path.endsWith("_eu")) {
            return energyEu;
        }
        if (path.equals("ae") || path.contains("ae2") || path.endsWith("_ae")) {
            return energyAe;
        }
        if (path.contains("mana")) {
            return energyMana;
        }
        if (path.contains("vis")) {
            return energyVis;
        }
        if (path.equals("su") || path.contains("stress") || path.contains("kinetic")) {
            return energySu;
        }
        if (path.contains("fuel") || path.contains("burn")) {
            return energyFuel;
        }
        if (path.equals("energy") || path.equals("fe") || path.equals("rf") || path.contains("power")) {
            return energyFe;
        }
        return originColor(path.hashCode());
    }
}
