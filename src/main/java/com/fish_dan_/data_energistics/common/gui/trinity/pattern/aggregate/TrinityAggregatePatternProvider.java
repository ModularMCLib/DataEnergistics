package com.fish_dan_.data_energistics.common.gui.trinity.pattern.aggregate;

import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.api.gui.DEUiResources.Template;
import com.fish_dan_.data_energistics.api.gui.host.protocol.HostUiKey;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUi;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiContext;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiProvider;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiRoot;
import com.fish_dan_.data_energistics.common.gui.trinity.core.TrinityDataCoreHostUiKeys;
import com.fish_dan_.data_energistics.common.trinity.host.TrinityPatternCatalogView;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternMaintenanceSnapshot;

import com.lowdragmc.lowdraglib2.gui.sync.bindings.IDataProvider;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.util.function.IntConsumer;
import java.util.function.LongConsumer;

/**
 * Hosts the Data Core's aggregate installed-pattern catalog window.
 */
public final class TrinityAggregatePatternProvider implements HostSubUiProvider {

    private final IDataProvider<TrinityPatternCatalogView> catalogView;
    private final IDataProvider<TrinityPatternMaintenanceSnapshot> maintenance;
    private final IntConsumer pageRequest;
    private final Level level;
    private final TrinityPatternSlotActionSender slotActionSender;
    private final TrinityPatternQuickMoveSender quickMoveSender;
    private final LongConsumer migratePatterns;
    private final Runnable openPriority;
    private final Runnable refundPatterns;
    private final Runnable refundRetained;

    public TrinityAggregatePatternProvider(IDataProvider<TrinityPatternCatalogView> catalogView,
                                           IDataProvider<TrinityPatternMaintenanceSnapshot> maintenance,
                                           IntConsumer pageRequest,
                                           Level level,
                                           TrinityPatternSlotActionSender slotActionSender,
                                           TrinityPatternQuickMoveSender quickMoveSender,
                                           LongConsumer migratePatterns,
                                           Runnable openPriority,
                                           Runnable refundPatterns,
                                           Runnable refundRetained) {
        this.catalogView = catalogView;
        this.maintenance = maintenance;
        this.pageRequest = pageRequest;
        this.level = level;
        this.slotActionSender = slotActionSender;
        this.quickMoveSender = quickMoveSender;
        this.migratePatterns = migratePatterns;
        this.openPriority = openPriority;
        this.refundPatterns = refundPatterns;
        this.refundRetained = refundRetained;
    }

    @Override
    public HostUiKey key() {
        return TrinityDataCoreHostUiKeys.PATTERN;
    }

    @Override
    public HostSubUi create(HostSubUiContext context) {
        if (!key().equals(context.key())) {
            throw new IllegalArgumentException("Trinity aggregate pattern provider received the wrong host context");
        }
        HostSubUiRoot root = context.createRoot();
        Template.PATTERN.get().initUI(root);
        Label title = DEUiResources.require(root, "trinity_pattern_hosted_window_title", Label.class);
        title.setText(Component.translatable("screen.data_energistics.trinity_data_core.pattern.title"));
        title.setAllowHitTest(false);
        UIElement content = DEUiResources.require(root, "pattern_content", UIElement.class);
        Button refund = DEUiResources.require(root, "pattern_refund", Button.class);
        Button retained = DEUiResources.require(root, "pattern_refund_retained", Button.class);
        Button migrate = DEUiResources.require(root, "pattern_migrate", Button.class);

        TrinityAggregatePatternSlots patterns = new TrinityAggregatePatternSlots(
                "pattern_slots",
                context.generation(),
                this.level,
                this.pageRequest,
                this.slotActionSender,
                this.quickMoveSender);
        patterns.bindDataSource(this.catalogView);
        content.addChildAt(patterns, 0);
        patterns.bindControls(
                DEUiResources.require(content, "pattern_scroll", Scroller.Vertical.class),
                DEUiResources.require(root, "pattern_search", TextField.class),
                DEUiResources.require(root, "pattern_search_mode", Button.class));

        TrinityPatternMaintenanceBar maintenanceBar = new TrinityPatternMaintenanceBar("pattern_maintenance", active -> {
            refund.setActive(!active).setAllowHitTest(!active);
            retained.setActive(!active).setAllowHitTest(!active);
            migrate.setActive(!active).setAllowHitTest(!active);
            patterns.setMaintenanceActive(active);
        });
        maintenanceBar.bindDataSource(this.maintenance);
        DEUiResources.require(root, "trinity_pattern_hosted_window_maintenance_host", UIElement.class).addChild(maintenanceBar);

        DEUiResources.require(root, "pattern_close", Button.class).setOnClick(event -> context.requestClose());
        DEUiResources.require(root, "pattern_priority", Button.class).setOnClick(event -> this.openPriority.run());
        refund.setOnClick(event -> this.refundPatterns.run());
        retained.setOnClick(event -> this.refundRetained.run());
        migrate.setOnClick(event -> this.migratePatterns.accept(context.generation()));
        return new HostSubUi(root, root);
    }
}
