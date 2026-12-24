/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;

import java.util.Objects;
import java.util.Set;

/**
 * Per-tab visual presentation toggles for Factory Planner Mode (v2.4 spec §5–§8).
 */
public record LayoutOptions(
                            ColorMode colorMode,
                            ContextStripMode contextStripMode,
                            LabelLevel labelLevel,
                            LodOverride lodOverride,
                            boolean bundleTrunks,
                            boolean inlineSingleUseSources,
                            boolean showSubsystemFrames,
                            Set<String> soloKeys) {

    public enum ColorMode {
        origin,
        port,
        sourceRole,
        subsystem,
        util
    }

    public enum ContextStripMode {
        always,
        diffOnly,
        hidden
    }

    public enum LabelLevel {
        all,
        trunk,
        hover
    }

    public enum LodOverride {
        auto,
        l0,
        l1,
        l2,
        l3
    }

    public static final LayoutOptions defaults = new LayoutOptions(
            ColorMode.origin,
            ContextStripMode.always,
            LabelLevel.trunk,
            LodOverride.auto,
            true,
            false,
            false,
            Set.of());

    public LayoutOptions {
        colorMode = colorMode == null ? ColorMode.origin : colorMode;
        contextStripMode = contextStripMode == null ? ContextStripMode.always : contextStripMode;
        labelLevel = labelLevel == null ? LabelLevel.trunk : labelLevel;
        lodOverride = lodOverride == null ? LodOverride.auto : lodOverride;
        soloKeys = soloKeys == null || soloKeys.isEmpty() ? Set.of() : Set.copyOf(soloKeys);
    }

    public LayoutOptions withColorMode(ColorMode mode) {
        return new LayoutOptions(
                mode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                Set.of());
    }

    public LayoutOptions withContextStripMode(ContextStripMode mode) {
        return new LayoutOptions(
                colorMode,
                mode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                soloKeys);
    }

    public LayoutOptions withLabelLevel(LabelLevel level) {
        return new LayoutOptions(
                colorMode,
                contextStripMode,
                level,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                soloKeys);
    }

    public LayoutOptions withLodOverride(LodOverride override) {
        return new LayoutOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                override,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                soloKeys);
    }

    public LayoutOptions withBundleTrunks(boolean bundle) {
        return new LayoutOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundle,
                inlineSingleUseSources,
                showSubsystemFrames,
                soloKeys);
    }

    public LayoutOptions withInlineSingleUseSources(boolean inline) {
        return new LayoutOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inline,
                showSubsystemFrames,
                soloKeys);
    }

    public LayoutOptions withShowSubsystemFrames(boolean show) {
        return new LayoutOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                show,
                soloKeys);
    }

    public LayoutOptions withSoloKeys(Set<String> keys) {
        return new LayoutOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                keys);
    }

    public LayoutOptions toggleSolo(String key, boolean multiSelect) {
        Objects.requireNonNull(key, "key");
        if (!multiSelect) {
            if (soloKeys.size() == 1 && soloKeys.contains(key)) {
                return withSoloKeys(Set.of());
            }
            return withSoloKeys(Set.of(key));
        }
        var next = new ObjectLinkedOpenHashSet<>(soloKeys);
        if (!next.remove(key)) {
            next.add(key);
        }
        return withSoloKeys(next);
    }
}
