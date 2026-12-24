/*
 * CalculatorCirrus, Copyright (c) 2024 vfyjxf, MIT. Upstream c9ae9cf0. Full license in
 * META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Single source of truth for Cirrus Daylight color tokens and 7-step lookup ramps,
 * transcribed directly from {@code docs/theme/cirrus_daylight_tokens.json}.
 */
public final class CirrusDaylightTokens {

    private CirrusDaylightTokens() {}

    public record Ramp(int wash, int tint, int border, int line, int ink, int deep, int groupFill) {}

    public static int opaque(int argb) {
        return argb | 0xFF000000;
    }

    public static int withAlphaByte(int argb, int alphaByte) {
        return ((alphaByte & 0xFF) << 24) | (argb & 0x00FFFFFF);
    }

    public static final class Neutral {

        public static final int white = 0xFFFFFFFF;
        public static final int popover = 0xFFFCFDFF;
        public static final int cardHover = 0xFFFAFCFE;
        public static final int buttonFace = 0xFFF9FAFC;
        public static final int card = 0xFFF6F8FA;
        public static final int dock = 0xFFEFF1F4;
        public static final int swimAlt = 0xFFEBEEF1;
        public static final int canvas = 0xFFE6E9EC;
        public static final int buttonDown = 0xFFE3E7EB;
        public static final int recessed = 0xFFDEE2E6;
        public static final int borderSubtle = 0xFFD3D8DD;
        public static final int switchOff = 0xFFC6CBD1;
        public static final int borderDefault = 0xFFB5BBC2;
        public static final int borderCard = 0xFFA4ACB4;
        public static final int slotCavity = 0xFF959AA0;
        public static final int textDisabled = 0xFF9299A1;
        public static final int slotDark = 0xFF878D93;
        public static final int borderStrong = 0xFF858D96;
        public static final int slotShadow = 0xFF7B8187;
        /** OreWidget H1 steady outer border for interactive 3D brick controls. */
        public static final int ctrlBorder = 0xFF777F8A;
        public static final int slotDarkShadow = 0xFF6C7279;
        public static final int edgeMaterial = 0xFF6C7680;
        public static final int textMuted = 0xFF5C646D;
        public static final int textSecondary = 0xFF454E58;
        public static final int textPrimary = 0xFF1C242B;

        private Neutral() {}
    }

    public static final class Extra {

        public static final int blueTintHover = 0xFFE0EEFF;
        public static final int tealTintHover = 0xFFD5F5EE;
        public static final int selHighlight = 0xFFF4F9FF;
        public static final int factoryCanvas = 0xFFE2EBE9;
        public static final int chamberFill = 0xFFF1EEFA;
        public static final int groupBlueFill = 0xFFE9EFF8;
        public static final int ctaGreenHover = 0xFF297B42;
        public static final int ctaGreenHighlight = 0xFF519962;
        public static final int ctaBlueHover = 0xFF3065CC;
        public static final int ctaBlueHighlight = 0xFF6591E1;
        public static final int ctaRedHighlight = 0xFFC8635D;
        public static final int ctaAmberHighlight = 0xFFB38236;
        public static final int utilLow = 0xFF798898;
        public static final int cardHoverLedge = 0xFFC9CED4;
        public static final int ctaRedHover = 0xFFAE4440;
        public static final int ctaAmberHover = 0xFF8E6219;
        public static final int magentaTintHover = 0xFFFEE4F2;
        public static final int amberTintHover = 0xFFF9EBD7;
        public static final int energyEu = 0xFF756208;
        public static final int energySu = 0xFF77563A;
        public static final int energyFuel = 0xFFA05000;
        /** OreWidget two-tone bottom lip mid-tones (and pressed face) for semantic CTAs. */
        public static final int ctaGreenLipMid = 0xFF14622F;
        public static final int ctaBlueLipMid = 0xFF1E4BA5;
        public static final int ctaRedLipMid = 0xFF8C2D2B;
        public static final int ctaAmberLipMid = 0xFF754700;
        /** OreWidget H1 lift brighter 4-sided inner rims for hovered semantic CTAs. */
        public static final int ctaGreenRimHover = 0xFF72B882;
        public static final int ctaBlueRimHover = 0xFF83AAF0;
        public static final int ctaRedRimHover = 0xFFDD807A;
        public static final int ctaAmberRimHover = 0xFFCC9D52;

        private Extra() {}
    }

    public static final class Alpha {

        public static final int gridMinor = 0x0F1C242B;
        public static final int gridMajor = 0x1F1C242B;
        public static final int factoryGridMinor = 0x12005749;
        public static final int factoryGridMajor = 0x24005749;
        public static final int dropShadow = 0x291C242B;
        public static final int scrim = 0x661C242B;
        public static final int highlight = 0xCCFFFFFF;
        public static final int haloCanvas = 0xE6E6E9EC;
        public static final int haloCard = 0xE6F6F8FA;
        public static final int labelPlate = 0xF2FCFDFF;
        public static final int ringTrack = 0x241C242B;
        /** {@code n.dock} at 0xF0 alpha (spec §5.1 / guide §2.2). */
        public static final int minimapFrame = 0xF0EFF1F4;
        public static final int stepTintBgAlpha = 0x18;

        private Alpha() {}
    }

    public static final class Ramps {

        // Semantic (9 hues)
        public static final Ramp blue = new Ramp(0xFFEAF4FF, 0xFFD3E7FF, 0xFF94B8F8, 0xFF3F77E5, 0xFF2456B9, 0xFF184192, 0xFFEBF0FA);
        public static final Ramp cyan = new Ramp(0xFFE8F6FD, 0xFFCEECF9, 0xFF89C1DA, 0xFF008AB5, 0xFF00688F, 0xFF005070, 0xFFE7F2F8);
        public static final Ramp green = new Ramp(0xFFEBF7ED, 0xFFD5EED9, 0xFF97C59F, 0xFF3A9253, 0xFF1A7037, 0xFF0E5628, 0xFFEAF3EB);
        public static final Ramp violet = new Ramp(0xFFF5F1FF, 0xFFEAE0FF, 0xFFBFACE4, 0xFF8B67C4, 0xFF6A489C, 0xFF52367B, 0xFFF1EEF8);
        public static final Ramp orange = new Ramp(0xFFFFEFE8, 0xFFFFDECF, 0xFFE4A78D, 0xFFC05D2A, 0xFF983F08, 0xFF772E00, 0xFFF9EDE9);
        public static final Ramp amber = new Ramp(0xFFFBF2E6, 0xFFF6E3CB, 0xFFD3B183, 0xFFA97000, 0xFF845100, 0xFF673D00, 0xFFF6EFE6);
        public static final Ramp teal = new Ramp(0xFFE8F7F4, 0xFFCFEEE7, 0xFF8AC5B9, 0xFF009280, 0xFF007060, 0xFF005749, 0xFFE7F3F0);
        public static final Ramp red = new Ramp(0xFFFFEEEC, 0xFFFFDBD7, 0xFFE9A29C, 0xFFC7524E, 0xFF9D3533, 0xFF7C2524, 0xFFFAEDEB);
        public static final Ramp magenta = new Ramp(0xFFFFEEF7, 0xFFFCDBED, 0xFFDEA3C3, 0xFFB65690, 0xFF8F396F, 0xFF702956, 0xFFF8EDF2);

        // Origin (14 source-origin hues; line = origin palette color)
        public static final Ramp origin1 = new Ramp(0xFFECF4FF, 0xFFD7E7FF, 0xFF9BB8EC, 0xFF4571C6, 0xFF325AA8, 0xFF234484, 0xFFEBF0FA);
        public static final Ramp origin2 = new Ramp(0xFFFFEFE8, 0xFFFFDECF, 0xFFE4A78D, 0xFFB55422, 0xFF983F08, 0xFF772E00, 0xFFF9EDE9);
        public static final Ramp origin3 = new Ramp(0xFFEAF8EC, 0xFFD3EFD8, 0xFF92C69C, 0xFF218A45, 0xFF007131, 0xFF005823, 0xFFEAF3EB);
        public static final Ramp origin4 = new Ramp(0xFFF5F1FF, 0xFFEAE0FF, 0xFFBFACE4, 0xFF825EB9, 0xFF6A489C, 0xFF52367B, 0xFFF1EEF8);
        public static final Ramp origin5 = new Ramp(0xFFFFEEEC, 0xFFFFDCD8, 0xFFE7A49D, 0xFFB84D49, 0xFF9B3835, 0xFF792826, 0xFFFAEDEB);
        public static final Ramp origin6 = new Ramp(0xFFE6F7FF, 0xFFC9EDFD, 0xFF7EC2E0, 0xFF0085AC, 0xFF006A97, 0xFF005177, 0xFFE7F2F8);
        public static final Ramp origin7 = new Ramp(0xFFFCF2E5, 0xFFF8E2C8, 0xFFD7B07D, 0xFF9F6800, 0xFF894E00, 0xFF6B3A00, 0xFFF6EFE6);
        public static final Ramp origin8 = new Ramp(0xFFFFEEF7, 0xFFFCDBED, 0xFFDEA3C3, 0xFFAC4E87, 0xFF8F396F, 0xFF702956, 0xFFF8EDF2);
        public static final Ramp origin9 = new Ramp(0xFFE6F8F3, 0xFFC9F0E6, 0xFF7CC9B6, 0xFF008E78, 0xFF00745C, 0xFF005A46, 0xFFE7F3F0);
        public static final Ramp origin10 = new Ramp(0xFFF0F2FF, 0xFFE0E4FF, 0xFFADB2EB, 0xFF6668C4, 0xFF5151A6, 0xFF3D3D83, 0xFFEEEFFA);
        public static final Ramp origin11 = new Ramp(0xFFFFF0E6, 0xFFFDE0CB, 0xFFE0AB85, 0xFFAE5C00, 0xFF934500, 0xFF733300, 0xFFF8EEE7);
        public static final Ramp origin12 = new Ramp(0xFFF0F6E7, 0xFFDFECCD, 0xFFABC188, 0xFF628202, 0xFF4D6900, 0xFF3A5100, 0xFFEEF2E8);
        public static final Ramp origin13 = new Ramp(0xFFE8F6FF, 0xFFCFEAFF, 0xFF8ABEE7, 0xFF007CBD, 0xFF0063A2, 0xFF004C7F, 0xFFE8F1F9);
        public static final Ramp origin14 = new Ramp(0xFFFFEEF0, 0xFFFFDBE0, 0xFFE6A2AC, 0xFFB74B61, 0xFF99364C, 0xFF782739, 0xFFF9ECEE);

        public static final List<Ramp> origins = List.of(
                origin1,
                origin2,
                origin3,
                origin4,
                origin5,
                origin6,
                origin7,
                origin8,
                origin9,
                origin10,
                origin11,
                origin12,
                origin13,
                origin14);

        // Energy (3 extra energy hues; ink = energy text color)
        public static final Ramp eu = new Ramp(0xFFF7F4E7, 0xFFEDE7CE, 0xFFC4B889, 0xFF927C1B, Extra.energyEu, 0xFF574600, 0xFFF3F0E6);
        public static final Ramp su = new Ramp(0xFFF9F2ED, 0xFFF1E3D9, 0xFFCAB29F, 0xFF9B7453, Extra.energySu, 0xFF5D4129, 0xFFF5EFEA);
        public static final Ramp fuel = new Ramp(0xFFFFF0E7, 0xFFFEDFCC, 0xFFE1AA86, 0xFFBC6110, Extra.energyFuel, 0xFF743200, 0xFFF8EEE8);

        // Neutral
        public static final Ramp neutral = new Ramp(
                Neutral.card,
                Neutral.dock,
                Neutral.borderDefault,
                Extra.utilLow,
                Neutral.textMuted,
                Neutral.textSecondary,
                Neutral.swimAlt);

        private static final Int2ObjectMap<Ramp> byOpaqueRgb = buildLookup();

        private Ramps() {}

        public static Ramp origin(int index) {
            return origins.get(Math.floorMod(index, origins.size()));
        }

        public static @Nullable Ramp find(int argb) {
            return byOpaqueRgb.get(opaque(argb));
        }

        private static Int2ObjectMap<Ramp> buildLookup() {
            Int2ObjectMap<Ramp> map = new Int2ObjectOpenHashMap<>(256);
            // Strict precedence: semantic > origin > energy > neutral
            register(map, blue);
            register(map, cyan);
            register(map, green);
            register(map, violet);
            register(map, orange);
            register(map, amber);
            register(map, teal);
            register(map, red);
            register(map, magenta);
            for (Ramp ramp : origins) {
                register(map, ramp);
            }
            register(map, eu);
            register(map, su);
            register(map, fuel);
            register(map, neutral);
            int[] neutralTokens = {
                    Neutral.white,
                    Neutral.popover,
                    Neutral.cardHover,
                    Neutral.buttonFace,
                    Neutral.card,
                    Neutral.dock,
                    Neutral.swimAlt,
                    Neutral.canvas,
                    Neutral.buttonDown,
                    Neutral.recessed,
                    Neutral.borderSubtle,
                    Neutral.switchOff,
                    Neutral.borderDefault,
                    Neutral.borderCard,
                    Neutral.slotCavity,
                    Neutral.textDisabled,
                    Neutral.slotDark,
                    Neutral.borderStrong,
                    Neutral.slotShadow,
                    Neutral.ctrlBorder,
                    Neutral.slotDarkShadow,
                    Neutral.edgeMaterial,
                    Neutral.textMuted,
                    Neutral.textSecondary,
                    Neutral.textPrimary
            };
            for (int token : neutralTokens) {
                map.putIfAbsent(opaque(token), neutral);
            }
            return Int2ObjectMaps.unmodifiable(map);
        }

        private static void register(Int2ObjectMap<Ramp> map, Ramp ramp) {
            map.putIfAbsent(opaque(ramp.wash()), ramp);
            map.putIfAbsent(opaque(ramp.tint()), ramp);
            map.putIfAbsent(opaque(ramp.border()), ramp);
            map.putIfAbsent(opaque(ramp.line()), ramp);
            map.putIfAbsent(opaque(ramp.ink()), ramp);
            map.putIfAbsent(opaque(ramp.deep()), ramp);
            map.putIfAbsent(opaque(ramp.groupFill()), ramp);
        }
    }
}
