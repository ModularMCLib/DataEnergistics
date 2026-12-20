package com.fish_dan_.data_energistics.common.gui.trinity.exchange;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.api.gui.DEUiResources.Template;
import com.fish_dan_.data_energistics.common.blockentity.trinity.TrinityInformationExchangeDepotBlockEntity.StorageMode;
import com.fish_dan_.data_energistics.common.gui.trinity.progress.TrinityPatternProgressBar;
import com.fish_dan_.data_energistics.common.menu.trinity.TrinityInformationExchangeDepotMenu;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternMaintenanceSnapshot.Operation;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternMaintenanceSnapshot.Stage;
import com.fish_dan_.data_energistics.integration.ae.ae2.gui.bridge.AeMenuBridge;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Toggle;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ToggleGroupElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.util.WindowDragHelper;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** Binds the authored information-exchange-depot NBT to its server-authoritative storage mode. */
public final class TrinityInformationExchangeDepotUi {

    private static final double TICK_BUDGET_NANOS = 50_000_000.0D;

    private TrinityInformationExchangeDepotUi() {}

    public static ModularUI mount(TrinityInformationExchangeDepotMenu menu, Component title) {
        try {
            UI ui = Template.INFORMATION_EXCHANGE_DEPOT.get().createUI();
            UIElement root = ui.rootElement;
            Label caption = DEUiResources.require(root, "trinity_information_exchange_depot_title", Label.class);
            caption.setText(title);
            caption.setAllowHitTest(false);
            caption.addClass("trinity-information-exchange-title");
            UIElement content = DEUiResources.require(root, "trinity_information_exchange_depot_content", UIElement.class);
            bindModes(menu, content);
            TelemetryArea.bind(content).bind(menu, root);
            DEUiResources.require(root, "trinity_information_exchange_depot_close", Button.class)
                    .setOnClick(event -> menu.getPlayer().closeContainer());
            WindowDragHelper.setDragMove(root, root, event -> event.button == 0 && event.target == root, ignored -> {});

            ModularUI modularUI = ModularUI.of(ui, menu.getPlayer());
            AeMenuBridge.create(menu).mount(modularUI);
            return modularUI;
        } catch (RuntimeException | Error failure) {
            Data_Energistics.LOGGER.error("Failed to create the Trinity information exchange depot LDLib2 UI", failure);
            throw failure;
        }
    }

    private static void bindModes(TrinityInformationExchangeDepotMenu menu, UIElement content) {
        var group = DEUiResources.require(content, "trinity_information_exchange_depot_mode_group", ToggleGroupElement.class);
        Toggle storage = DEUiResources.require(group, "trinity_information_exchange_depot_mode_storage", Toggle.class);
        bindMode(menu, storage, StorageMode.STORAGE);
        DEUiResources.require(content, "trinity_information_exchange_depot_mode_storage_label", Label.class)
                .setText(Component.translatable("gui.data_energistics.trinity_information_exchange_depot.mode.storage"));
        Toggle input = DEUiResources.require(group, "trinity_information_exchange_depot_mode_input", Toggle.class);
        bindMode(menu, input, StorageMode.INPUT);
        DEUiResources.require(content, "trinity_information_exchange_depot_mode_input_label", Label.class)
                .setText(Component.translatable("gui.data_energistics.trinity_information_exchange_depot.mode.input"));
        Toggle output = DEUiResources.require(group, "trinity_information_exchange_depot_mode_output", Toggle.class);
        bindMode(menu, output, StorageMode.OUTPUT);
        DEUiResources.require(content, "trinity_information_exchange_depot_mode_output_label", Label.class)
                .setText(Component.translatable("gui.data_energistics.trinity_information_exchange_depot.mode.output"));
        content.addEventListener(UIEvents.TICK, ignored -> {
            StorageMode mode = menu.mode();
            input.setOn(mode == StorageMode.INPUT, false);
            storage.setOn(mode == StorageMode.STORAGE, false);
            output.setOn(mode == StorageMode.OUTPUT, false);
        });
    }

    private static void bindMode(TrinityInformationExchangeDepotMenu menu, Toggle toggle, StorageMode mode) {
        toggle.noText();
        toggle.setOnToggleChanged(on -> {
            if (on && menu.mode() != mode) {
                menu.sendSetMode(mode);
            }
        });
    }

    private static Component maintenanceState(Operation operation, Stage stage) {
        if (operation == Operation.IDLE) {
            return operation.displayName();
        }
        return Component.translatable(
                "gui.data_energistics.trinity_information_exchange_depot.migration.state", operation.displayName(), stage.displayName());
    }

    private static Component maintenanceProgress(Stage stage, long completed, long total) {
        long percentage = Math.round(maintenanceProgressRatio(stage, completed, total) * 100.0D);
        return Component.translatable(
                "gui.data_energistics.trinity_information_exchange_depot.migration.progress",
                completed,
                total,
                percentage);
    }

    private static double maintenanceProgressRatio(Stage stage, long completed, long total) {
        if (stage.terminal()) {
            return 1.0D;
        }
        return total == 0L ? 0.0D : Math.clamp(completed / (double) total, 0.0D, 1.0D);
    }

    private static Component duration(long nanos) {
        if (nanos < 1_000_000L) {
            return Component.literal(nanos == 0L ? "0 µs" : String.format(Locale.ROOT, "%.2f µs", nanos / 1_000.0D));
        }
        double milliseconds = nanos / 1_000_000.0D;
        double budgetPercentage = nanos * 100.0D / TICK_BUDGET_NANOS;
        return Component.literal(String.format(Locale.ROOT, "%.2f ms · %.1f%%", milliseconds, budgetPercentage));
    }

    private static final class TelemetryArea {

        private final TrinityPatternProgressBar progressBar;
        private final UIElement progressHost;
        private final Label state;
        private final Label exchangeTick;
        private final Label coreTick;
        private final Label migrationTick;
        private @Nullable Operation operation;
        private @Nullable Stage stage;
        private long completed = -1L;
        private long total = -1L;
        private long exchangeTickNanos = -1L;
        private long coreTickNanos = -1L;
        private long migrationTickNanos = -1L;
        private long migrationTickWorkUnits = -1L;

        private TelemetryArea(
                              TrinityPatternProgressBar progressBar,
                              UIElement progressHost,
                              Label state,
                              Label exchangeTick,
                              Label coreTick,
                              Label migrationTick) {
            this.progressBar = progressBar;
            this.progressHost = progressHost;
            this.state = state;
            this.exchangeTick = exchangeTick;
            this.coreTick = coreTick;
            this.migrationTick = migrationTick;
        }

        private static TelemetryArea bind(UIElement content) {
            Label state = DEUiResources.require(content, "trinity_information_exchange_depot_migration_state", Label.class);
            UIElement progressHost = DEUiResources.require(content, "trinity_information_exchange_depot_migration_track", UIElement.class);
            progressHost.setAllowHitTest(true);
            TrinityPatternProgressBar progressBar = TrinityPatternProgressBar.horizontal("trinity_information_exchange_depot_migration_track_live");
            progressHost.addChild(progressBar);

            UIElement panel = DEUiResources.require(content, "trinity_information_exchange_depot_performance", UIElement.class);
            Label exchangeTick = DEUiResources.require(panel, "trinity_information_exchange_depot_performance_exchange_tick_value", Label.class);
            Label coreTick = DEUiResources.require(panel, "trinity_information_exchange_depot_performance_core_tick_value", Label.class);
            Label migrationTick = DEUiResources.require(panel, "trinity_information_exchange_depot_performance_migration_tick_value", Label.class);
            return new TelemetryArea(progressBar, progressHost, state, exchangeTick, coreTick, migrationTick);
        }

        private void bind(TrinityInformationExchangeDepotMenu menu, UIElement tickSource) {
            refresh(menu);
            tickSource.addEventListener(UIEvents.TICK, ignored -> refresh(menu));
        }

        private void refresh(TrinityInformationExchangeDepotMenu menu) {
            Operation operation = menu.maintenanceOperation();
            Stage stage = menu.maintenanceStage();
            long nextCompleted = menu.maintenanceCompletedUnits;
            long nextTotal = menu.maintenanceTotalUnits;
            if (this.operation != operation || this.stage != stage ||
                    this.completed != nextCompleted || this.total != nextTotal) {
                this.operation = operation;
                this.stage = stage;
                this.completed = nextCompleted;
                this.total = nextTotal;
                this.state.setText(maintenanceState(operation, stage));
                Component progressTooltip = maintenanceProgress(stage, nextCompleted, nextTotal);
                this.progressHost.style(style -> style.tooltips(progressTooltip));
                if (operation == Operation.IDLE) {
                    this.progressBar.clearProgress();
                } else {
                    this.progressBar.setProgress(
                            (float) maintenanceProgressRatio(stage, nextCompleted, nextTotal),
                            operation, stage);
                }
            }

            if (this.exchangeTickNanos != menu.exchangeDepotTickNanos) {
                this.exchangeTickNanos = menu.exchangeDepotTickNanos;
                this.exchangeTick.setText(duration(this.exchangeTickNanos));
            }
            if (this.coreTickNanos != menu.coreTickNanos) {
                this.coreTickNanos = menu.coreTickNanos;
                this.coreTick.setText(duration(this.coreTickNanos));
            }
            if (this.migrationTickNanos != menu.maintenanceTickNanos ||
                    this.migrationTickWorkUnits != menu.maintenanceTickWorkUnits) {
                this.migrationTickNanos = menu.maintenanceTickNanos;
                this.migrationTickWorkUnits = menu.maintenanceTickWorkUnits;
                this.migrationTick.setText(Component.translatable(
                        "gui.data_energistics.trinity_information_exchange_depot.performance.migration_value",
                        duration(this.migrationTickNanos),
                        this.migrationTickWorkUnits));
            }
        }
    }
}
