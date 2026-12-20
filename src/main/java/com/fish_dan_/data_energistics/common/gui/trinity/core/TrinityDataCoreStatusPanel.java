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
import java.util.function.Supplier;

/** Binds one compact status overview into the Data Core's editor-authored home panel. */
final class TrinityDataCoreStatusPanel {

    static final String PANEL_ID = "trinity_data_core_home_panel";

    private static final String CONTENT_ID = "trinity_data_core_status_overview";
    private static final int VALUE_COLOR = 0x246082;
    private static final int SUCCESS_COLOR = 0x207A35;
    private static final int WARNING_COLOR = 0x9A5A00;
    private static final int ERROR_COLOR = 0xA12424;
    private static final int BUSY_COLOR = 0x8A6300;

    private TrinityDataCoreStatusPanel() {}

    /** Adds the status content without replacing the NBT-authored panel background or geometry. */
    static void bindExisting(UIElement homePanel,
                             IDataProvider<TrinityDataCoreHostStatus> hostStatusProvider,
                             IDataProvider<TrinityDataCoreStorageStatus> storageStatusProvider,
                             IDataProvider<TrinityCpuListStatus> cpuListStatusProvider,
                             IDataProvider<Long> coreTickNanosProvider) {
        UIElement content = new UIElement();
        content.setId(CONTENT_ID);

        row(content, "online", "screen.data_energistics.trinity_data_core.status_label",
                () -> onlineText(hostStatusProvider.getValue()));
        row(content, "tick_cost", "screen.data_energistics.trinity_data_core.tick_cost_label",
                () -> tickCostText(coreTickNanosProvider.getValue()));

        heading(content, "structure");
        row(
                content,
                "main_structure",
                "screen.data_energistics.trinity_data_core.main_structure_label",
                () -> structureText(hostStatusProvider.getValue().mainStructure()));
        row(
                content,
                "cpu_structure",
                "screen.data_energistics.trinity_data_core.cpu_structure_label",
                () -> structureText(hostStatusProvider.getValue().cpuStructure()));
        row(
                content,
                "crafting_structure",
                "screen.data_energistics.trinity_data_core.crafting_structure_label",
                () -> structureText(hostStatusProvider.getValue().craftingStructure()));
        row(
                content,
                "diagnostic",
                "screen.data_energistics.trinity_data_core.diagnostic_label",
                () -> diagnosticText(hostStatusProvider.getValue()));

        heading(content, "crafting");
        row(
                content,
                "crafting_cpus",
                "screen.data_energistics.trinity_data_core.cpu_label",
                () -> workingCountText(
                        hostStatusProvider.getValue().busyCraftingCpuCount(),
                        cpuListStatusProvider.getValue().cpus().size()));
        row(
                content,
                "cpu_storage",
                "screen.data_energistics.trinity_data_core.cpu_storage_label",
                () -> cpuStorageText(hostStatusProvider.getValue().cpuStorageBytes()));
        row(
                content,
                "cpu_coprocessors",
                "screen.data_energistics.trinity_data_core.cpu_coprocessors_label",
                () -> cpuCoProcessorsText(hostStatusProvider.getValue().cpuCoProcessors()));

        heading(content, "storage");
        row(
                content,
                "storage_types",
                "screen.data_energistics.trinity_data_core.storage_types_label",
                () -> storageTypesText(storageStatusProvider.getValue()));
        row(
                content,
                "storage_capacity",
                "screen.data_energistics.trinity_data_core.storage_capacity_label",
                () -> storageCapacityText(storageStatusProvider.getValue()));

        homePanel.addChild(content);
    }

    private static void heading(UIElement content, String id) {
        Label heading = new Label();
        heading.setId(CONTENT_ID + "_" + id + "_heading");
        heading.setText(Component.translatable("screen.data_energistics.trinity_data_core.section." + id));
        heading.setAllowHitTest(false);
        heading.addClass("trinity-status-heading");
        content.addChild(heading);
    }

    private static void row(UIElement content,
                            String id,
                            String labelTranslationKey,
                            Supplier<Component> valueSupplier) {
        Label label = new Label();
        label.setId(CONTENT_ID + "_" + id + "_label");
        label.setText(Component.translatable(labelTranslationKey));
        label.setAllowHitTest(false);
        label.addClass("trinity-status-label");

        Label value = new Label();
        value.setId(CONTENT_ID + "_" + id + "_value");
        value.bindDataSource(SupplierDataSource.of(valueSupplier));
        value.addClass("trinity-status-value");

        content.addChildren(label, value);
    }

    private static Component onlineText(TrinityDataCoreHostStatus status) {
        return colored(
                Component.translatable(status.online() ?
                        "screen.data_energistics.trinity_data_core.status_online" :
                        "screen.data_energistics.trinity_data_core.status_offline"),
                status.online() ? SUCCESS_COLOR : WARNING_COLOR);
    }

    private static Component structureText(StructureStatus structure) {
        return colored(
                Component.translatable(structure.formed() ?
                        "screen.data_energistics.trinity_data_core.formed.yes" :
                        "screen.data_energistics.trinity_data_core.formed.no"),
                structure.formed() ? SUCCESS_COLOR : ERROR_COLOR);
    }

    private static Component diagnosticText(TrinityDataCoreHostStatus status) {
        if (status.mainStructure().hasFailure()) {
            return diagnosticText(
                    "screen.data_energistics.trinity_data_core.structure.main",
                    status.mainStructure());
        }
        if (status.cpuStructure().hasFailure()) {
            return diagnosticText(
                    "screen.data_energistics.trinity_data_core.structure.cpu",
                    status.cpuStructure());
        }
        if (status.craftingStructure().hasFailure()) {
            return diagnosticText(
                    "screen.data_energistics.trinity_data_core.structure.crafting",
                    status.craftingStructure());
        }
        return colored(
                Component.translatable("screen.data_energistics.trinity_data_core.no_failure"),
                SUCCESS_COLOR);
    }

    private static Component diagnosticText(String structureTranslationKey, StructureStatus structure) {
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
        return colored(diagnostic, ERROR_COLOR);
    }

    private static Component workingCountText(int working, int total) {
        return colored(
                Component.translatable(
                        "screen.data_energistics.trinity_data_core.working_count",
                        compact(working),
                        compact(total)),
                working > 0 ? BUSY_COLOR : VALUE_COLOR);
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
        return colored(
                Component.empty()
                        .append(compact(status.typeCount()))
                        .append(" / ")
                        .append(capacity),
                VALUE_COLOR);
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
        return colored(Component.translatable("gui.data_energistics.trinity.unlimited"), VALUE_COLOR);
    }

    private static Component valueText(String value) {
        return colored(Component.literal(value), VALUE_COLOR);
    }

    private static Component colored(Component component, int color) {
        return component.copy().withStyle(style -> style.withColor(color));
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
