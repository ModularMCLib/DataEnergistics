package com.fish_dan_.data_energistics.common.gui.trinity.storage;

import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.api.gui.DEUiResources.Template;
import com.fish_dan_.data_energistics.api.gui.host.protocol.HostUiKey;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUi;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiContext;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiProvider;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiRoot;
import com.fish_dan_.data_energistics.common.gui.trinity.core.TrinityDataCoreHostUiKeys;
import com.fish_dan_.data_energistics.common.trinity.host.TrinityDataCoreStorageView;

import com.lowdragmc.lowdraglib2.gui.sync.bindings.IDataProvider;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/**
 * Creates the independent exact-key storage window from its editor-authored NBT layout.
 */
public final class TrinityDataCoreStorageProvider implements HostSubUiProvider {

    private final IDataProvider<TrinityDataCoreStorageView> storageView;
    private final IntConsumer storagePageRequest;
    private final Runnable openPriority;

    public TrinityDataCoreStorageProvider(IDataProvider<TrinityDataCoreStorageView> storageView,
                                          IntConsumer storagePageRequest,
                                          Runnable openPriority) {
        this.storageView = storageView;
        this.storagePageRequest = storagePageRequest;
        this.openPriority = openPriority;
    }

    @Override
    public HostUiKey key() {
        return TrinityDataCoreHostUiKeys.STORAGE;
    }

    @Override
    public HostSubUi create(HostSubUiContext context) {
        if (!key().equals(context.key())) {
            throw new IllegalArgumentException("Trinity storage provider received the wrong host context");
        }
        HostSubUiRoot root = context.createRoot();
        Template.STORAGE.get().initUI(root);
        UIElement content = DEUiResources.require(root, "trinity_storage_hosted_window_content", UIElement.class);
        Label typeCapacity = DEUiResources.require(content, "trinity_storage_hosted_window_type_capacity", Label.class);
        Button close = DEUiResources.require(root, "trinity_storage_hosted_window_close", Button.class);
        Button priority = DEUiResources.require(root, "trinity_storage_hosted_window_priority", Button.class);
        Label title = createTitle();
        root.addChild(title);

        TrinityStorageContentsList contents = new TrinityStorageContentsList(
                "trinity_storage_hosted_window_entries",
                this.storagePageRequest);
        TrinityStorageCapacityDisplay capacity = new TrinityStorageCapacityDisplay("trinity_storage_hosted_window_capacity_bar");
        content.addChildren(contents, capacity);
        contents.bindDataSource(this.storageView);
        capacity.bindDataSource(this.storageView);
        bindTypeCapacity(typeCapacity);

        close.setOnClick(event -> context.requestClose());
        priority.setOnClick(event -> this.openPriority.run());
        return new HostSubUi(root, root);
    }

    private static Label createTitle() {
        Label title = new Label();
        title.setId("trinity_storage_hosted_window_title");
        title.setText(Component.translatable("screen.data_energistics.trinity_data_core.storage.title"));
        title.setAllowHitTest(false);
        title.addClass("trinity-storage-title");
        return title;
    }

    private void bindTypeCapacity(Label label) {
        var subscription = this.storageView.registerListener(value -> label.setText(typeCapacity(value)));
        label.addEventListener(UIEvents.REMOVED, ignored -> subscription.unsubscribe());
        label.setText(typeCapacity(this.storageView.getValue()));
    }

    private static Component typeCapacity(TrinityDataCoreStorageView view) {
        return Component.translatable(
                "screen.data_energistics.trinity_data_core.storage.type_capacity",
                view.status().typeCount(),
                view.status().unlimited() ?
                        Component.translatable("gui.data_energistics.trinity.unlimited") :
                        Component.literal(Integer.toString(view.status().typeCapacity())));
    }
}
