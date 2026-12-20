package com.fish_dan_.data_energistics.common.gui.trinity.autobuild;

import com.fish_dan_.data_energistics.api.gui.DEUiResources.Template;
import com.fish_dan_.data_energistics.api.gui.host.protocol.HostUiKey;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUi;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiContext;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiProvider;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiRoot;
import com.fish_dan_.data_energistics.common.gui.multiblock.autobuild.AutoBuildComposition;
import com.fish_dan_.data_energistics.common.gui.multiblock.preview.StructurePreviewPanel;
import com.fish_dan_.data_energistics.common.gui.multiblock.preview.StructurePreviewUiFactory;
import com.fish_dan_.data_energistics.common.gui.trinity.core.TrinityDataCoreHostUiKeys;
import com.fish_dan_.data_energistics.common.multiblock.preview.catalog.MultiblockPreviewSpec;
import com.fish_dan_.data_energistics.common.trinity.autobuild.TrinityAutoBuildDraft;
import com.fish_dan_.data_energistics.common.trinity.autobuild.TrinityAutoBuildSubmission;

import com.lowdragmc.lowdraglib2.integration.xei.IngredientIO;

import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.LongPredicate;
import java.util.function.Supplier;

/**
 * Creates a fresh automatic-build draft, preview, and draggable window for every accepted hosted OPEN generation.
 */
final class TrinityDataCoreAutoBuildProvider implements HostSubUiProvider {

    private final Supplier<MultiblockPreviewSpec> previewSpec;
    private final StructurePreviewUiFactory previewFactory;
    private final BooleanSupplier logicalClient;
    private final BiConsumer<Long, TrinityAutoBuildSubmission> hostedAutoBuildAction;
    private final LongPredicate hostedAutoBuildPending;

    TrinityDataCoreAutoBuildProvider(Supplier<MultiblockPreviewSpec> previewSpec,
                                     StructurePreviewUiFactory previewFactory,
                                     BooleanSupplier logicalClient,
                                     BiConsumer<Long, TrinityAutoBuildSubmission> hostedAutoBuildAction,
                                     LongPredicate hostedAutoBuildPending) {
        this.previewSpec = previewSpec;
        this.previewFactory = previewFactory;
        this.logicalClient = logicalClient;
        this.hostedAutoBuildAction = hostedAutoBuildAction;
        this.hostedAutoBuildPending = hostedAutoBuildPending;
    }

    @Override
    public HostUiKey key() {
        return TrinityDataCoreHostUiKeys.AUTO_BUILD;
    }

    @Override
    public HostSubUi create(HostSubUiContext context) {
        if (!key().equals(context.key())) {
            throw new IllegalArgumentException("Trinity automatic-build provider received the wrong host context");
        }
        HostSubUiRoot root = context.createRoot();
        Template.AUTO_BUILD.get().initUI(root);

        MultiblockPreviewSpec spec = this.previewSpec.get();
        if (spec == null) {
            throw new IllegalStateException("Trinity automatic-build preview supplier returned null");
        }
        TrinityAutoBuildDraft draft = TrinityAutoBuildDraft.initial(spec);
        StructurePreviewPanel preview = this.previewFactory.create(
                spec,
                draft.previewSelection(),
                draft.structureKeys(),
                "trinity_auto_build_preview",
                this.logicalClient.getAsBoolean());
        AutoBuildComposition composition = new AutoBuildComposition(preview, root, IngredientIO.NONE);

        new TrinityDataCoreAutoBuildPanel(
                root,
                preview,
                draft,
                context,
                this.hostedAutoBuildAction,
                this.hostedAutoBuildPending,
                composition);
        return new HostSubUi(root, root);
    }
}
