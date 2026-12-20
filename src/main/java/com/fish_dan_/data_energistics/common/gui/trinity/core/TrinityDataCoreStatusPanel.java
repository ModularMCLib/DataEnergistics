package com.fish_dan_.data_energistics.common.gui.trinity.core;

import com.fish_dan_.data_energistics.common.crafting.trinity.status.TrinityCpuListStatus;
import com.fish_dan_.data_energistics.common.multiblock.MultiBlockFailureText;
import com.fish_dan_.data_energistics.common.trinity.host.TrinityDataCoreHostStatus;
import com.fish_dan_.data_energistics.common.trinity.host.TrinityDataCoreHostStatus.StructureStatus;
import com.fish_dan_.data_energistics.common.trinity.host.TrinityDataCoreStorageStatus;
import com.fish_dan_.data_energistics.utils.FormattingUtils;

import com.lowdragmc.lowdraglib2.gui.sync.bindings.IDataProvider;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;

import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.Function;

/** Binds one compact status overview into the Data Core's editor-authored home panel. */
final class TrinityDataCoreStatusPanel {

    static final String PANEL_ID = "trinity_data_core_home_panel";

    private static final String CONTENT_ID = "trinity_data_core_status_overview";

    private enum Tone {

        NORMAL("trinity-normal"),
        SUCCESS("trinity-success"),
        WARNING("trinity-warning"),
        ERROR("trinity-error"),
        BUSY("trinity-busy");

        private final String style;

        Tone(String style) {
            this.style = style;
        }

        private Component apply(Label label, Component text) {
            if (!label.hasClass(this.style)) {
                label.removeClasses(NORMAL.style, SUCCESS.style, WARNING.style, ERROR.style, BUSY.style);
                label.addClass(this.style);
            }
            return text;
        }
    }

    private TrinityDataCoreStatusPanel() {}

    /** Adds the status content without replacing the NBT-authored panel background or geometry. */
    static void bindExisting(UIElement homePanel,
                             IDataProvider<TrinityDataCoreHostStatus> hostStatusProvider,
                             IDataProvider<TrinityDataCoreStorageStatus> storageStatusProvider,
                             IDataProvider<TrinityCpuListStatus> cpuListStatusProvider,
                             IDataProvider<Long> coreTickNanosProvider) {
        UIElement content = new UIElement();
        content.setId(CONTENT_ID);

        row(content, "trinity-status-online", "screen.data_energistics.trinity_data_core.status_label",
                value -> onlineText(value, hostStatusProvider.getValue()));
        row(content, "trinity-status-tick_cost", "screen.data_energistics.trinity_data_core.tick_cost_label",
                ignored -> tickCostText(coreTickNanosProvider.getValue()));

        heading(content, "trinity-section-structure", "screen.data_energistics.trinity_data_core.section.structure");
        row(
                content,
                "trinity-status-main_structure",
                "screen.data_energistics.trinity_data_core.main_structure_label",
                value -> structureText(value, hostStatusProvider.getValue().mainStructure()));
        row(
                content,
                "trinity-status-cpu_structure",
                "screen.data_energistics.trinity_data_core.cpu_structure_label",
                value -> structureText(value, hostStatusProvider.getValue().cpuStructure()));
        row(
                content,
                "trinity-status-crafting_structure",
                "screen.data_energistics.trinity_data_core.crafting_structure_label",
                value -> structureText(value, hostStatusProvider.getValue().craftingStructure()));
        row(
                content,
                "trinity-status-diagnostic",
                "screen.data_energistics.trinity_data_core.diagnostic_label",
                value -> diagnosticText(value, hostStatusProvider.getValue()));

        heading(content, "trinity-section-crafting", "screen.data_energistics.trinity_data_core.section.crafting");
        row(
                content,
                "trinity-status-crafting_cpus",
                "screen.data_energistics.trinity_data_core.cpu_label",
                value -> workingCountText(value,
                        hostStatusProvider.getValue().busyCraftingCpuCount(),
                        cpuListStatusProvider.getValue().cpus().size()));
        row(
                content,
                "trinity-status-cpu_storage",
                "screen.data_energistics.trinity_data_core.cpu_storage_label",
                ignored -> cpuStorageText(hostStatusProvider.getValue().cpuStorageBytes()));
        row(
                content,
                "trinity-status-cpu_coprocessors",
                "screen.data_energistics.trinity_data_core.cpu_coprocessors_label",
                ignored -> cpuCoProcessorsText(hostStatusProvider.getValue().cpuCoProcessors()));

        heading(content, "trinity-section-storage", "screen.data_energistics.trinity_data_core.section.storage");
        row(
                content,
                "trinity-status-storage_types",
                "screen.data_energistics.trinity_data_core.storage_types_label",
                ignored -> storageTypesText(storageStatusProvider.getValue()));
        row(
                content,
                "trinity-status-storage_capacity",
                "screen.data_energistics.trinity_data_core.storage_capacity_label",
                ignored -> storageCapacityText(storageStatusProvider.getValue()));

        homePanel.addChild(content);
    }

    private static void heading(UIElement content, String style, String translationKey) {
        Label heading = new Label();
        heading.setText(Component.translatable(translationKey));
        heading.setAllowHitTest(false);
        heading.addClasses("trinity-status-heading", style);
        content.addChild(heading);
    }

    private static void row(UIElement content,
                            String style,
                            String labelTranslationKey,
                            Function<Label, Component> valueText) {
        Label label = new Label();
        label.setText(Component.translatable(labelTranslationKey));
        label.setAllowHitTest(false);
        label.addClasses("trinity-status-label", style);

        Label value = new Label();
        value.addClasses("trinity-status-value", style);
        value.bindDataSource(SupplierDataSource.of(() -> valueText.apply(value)));

        content.addChildren(label, value);
    }

    private static Component onlineText(Label value, TrinityDataCoreHostStatus status) {
        return (status.online() ? Tone.SUCCESS : Tone.WARNING).apply(value,
                Component.translatable(status.online() ?
                        "screen.data_energistics.trinity_data_core.status_online" :
                        "screen.data_energistics.trinity_data_core.status_offline"));
    }

    private static Component structureText(Label value, StructureStatus structure) {
        return (structure.formed() ? Tone.SUCCESS : Tone.ERROR).apply(value,
                Component.translatable(structure.formed() ?
                        "screen.data_energistics.trinity_data_core.formed.yes" :
                        "screen.data_energistics.trinity_data_core.formed.no"));
    }

    private static Component diagnosticText(Label value, TrinityDataCoreHostStatus status) {
        if (status.mainStructure().hasFailure()) {
            return diagnosticText(value,
                    "screen.data_energistics.trinity_data_core.structure.main",
                    status.mainStructure());
        }
        if (status.cpuStructure().hasFailure()) {
            return diagnosticText(value,
                    "screen.data_energistics.trinity_data_core.structure.cpu",
                    status.cpuStructure());
        }
        if (status.craftingStructure().hasFailure()) {
            return diagnosticText(value,
                    "screen.data_energistics.trinity_data_core.structure.crafting",
                    status.craftingStructure());
        }
        return Tone.SUCCESS.apply(value, Component.translatable("screen.data_energistics.trinity_data_core.no_failure"));
    }

    private static Component diagnosticText(Label value, String structureTranslationKey, StructureStatus structure) {
        Component structureName = Component.translatable(structureTranslationKey);
        Component reason = MultiBlockFailureText.describeTrinityDataCore(structure.failureReason());
        Component diagnostic = structure.failurePosition().isBlank() ?
                Component.translatable(
                        "screen.data_energistics.trinity_data_core.diagnostic_failure",
                        structureName,
                        reason) :
                Component.translatable(
                        "screen.data_energistics.trinity_data_core.diagnostic_failure_at",
                        structureName,
                        reason,
                        structure.failurePosition());
        return Tone.ERROR.apply(value, diagnostic);
    }

    private static Component workingCountText(Label value, int working, int total) {
        return (working > 0 ? Tone.BUSY : Tone.NORMAL).apply(value,
                Component.translatable("screen.data_energistics.trinity_data_core.working_count", compact(working), compact(total)));
    }

    private static Component cpuStorageText(long storageBytes) {
        return storageBytes == Long.MAX_VALUE ? unlimitedText() : valueText(compact(storageBytes));
    }

    private static Component cpuCoProcessorsText(int coProcessors) {
        return coProcessors == Integer.MAX_VALUE ? unlimitedText() : valueText(compact(coProcessors));
    }

    private static Component storageTypesText(TrinityDataCoreStorageStatus status) {
        Component capacity = status.unlimited() ?
                Component.translatable("gui.data_energistics.trinity.unlimited") :
                Component.literal(compact(status.typeCapacity()));
        return Component.empty().append(compact(status.typeCount())).append(" / ").append(capacity);
    }

    private static Component storageCapacityText(TrinityDataCoreStorageStatus status) {
        return status.unlimited() ? unlimitedText() : valueText(status.amountCapacity());
    }

    private static Component tickCostText(long nanos) {
        if (nanos < 1_000L) {
            return valueText(nanos + " ns");
        }
        if (nanos < 1_000_000L) {
            return valueText(String.format(Locale.ROOT, "%.1f µs", nanos / 1_000.0D));
        }
        return valueText(String.format(Locale.ROOT, "%.2f ms", nanos / 1_000_000.0D));
    }

    private static Component unlimitedText() {
        return Component.translatable("gui.data_energistics.trinity.unlimited");
    }

    private static Component valueText(String value) {
        return Component.literal(value);
    }

    private static String compact(int value) {
        return compact(Integer.toString(value));
    }

    private static String compact(long value) {
        return compact(Long.toString(value));
    }

    private static String compact(String value) {
        return FormattingUtils.format(value);
    }
}
