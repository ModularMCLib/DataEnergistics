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
public record FactoryViewOptions(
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

    public static final FactoryViewOptions defaults = new FactoryViewOptions(
            ColorMode.origin,
            ContextStripMode.always,
            LabelLevel.trunk,
            LodOverride.auto,
            true,
            false,
            false,
            Set.of());

    public FactoryViewOptions {
        colorMode = colorMode == null ? ColorMode.origin : colorMode;
        contextStripMode = contextStripMode == null ? ContextStripMode.always : contextStripMode;
        labelLevel = labelLevel == null ? LabelLevel.trunk : labelLevel;
        lodOverride = lodOverride == null ? LodOverride.auto : lodOverride;
        soloKeys = soloKeys == null || soloKeys.isEmpty() ? Set.of() : Set.copyOf(soloKeys);
    }

    public FactoryViewOptions withColorMode(ColorMode mode) {
        return new FactoryViewOptions(
                mode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                Set.of());
    }

    public FactoryViewOptions withContextStripMode(ContextStripMode mode) {
        return new FactoryViewOptions(
                colorMode,
                mode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                soloKeys);
    }

    public FactoryViewOptions withLabelLevel(LabelLevel level) {
        return new FactoryViewOptions(
                colorMode,
                contextStripMode,
                level,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                soloKeys);
    }

    public FactoryViewOptions withLodOverride(LodOverride override) {
        return new FactoryViewOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                override,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                soloKeys);
    }

    public FactoryViewOptions withBundleTrunks(boolean bundle) {
        return new FactoryViewOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundle,
                inlineSingleUseSources,
                showSubsystemFrames,
                soloKeys);
    }

    public FactoryViewOptions withInlineSingleUseSources(boolean inline) {
        return new FactoryViewOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inline,
                showSubsystemFrames,
                soloKeys);
    }

    public FactoryViewOptions withShowSubsystemFrames(boolean show) {
        return new FactoryViewOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                show,
                soloKeys);
    }

    public FactoryViewOptions withSoloKeys(Set<String> keys) {
        return new FactoryViewOptions(
                colorMode,
                contextStripMode,
                labelLevel,
                lodOverride,
                bundleTrunks,
                inlineSingleUseSources,
                showSubsystemFrames,
                keys);
    }

    public FactoryViewOptions toggleSolo(String key, boolean multiSelect) {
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
