package com.fish_dan_.data_energistics.common.gui.trinity.autobuild;

import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.api.gui.host.window.HostSubUiContext;
import com.fish_dan_.data_energistics.common.gui.multiblock.autobuild.AutoBuildComposition;
import com.fish_dan_.data_energistics.common.gui.multiblock.preview.StructurePreviewUi;
import com.fish_dan_.data_energistics.common.multiblock.preview.catalog.MultiblockPreviewSpec;
import com.fish_dan_.data_energistics.common.multiblock.preview.model.PreviewSelection;
import com.fish_dan_.data_energistics.common.multiblock.preview.model.PreviewTierDomain;
import com.fish_dan_.data_energistics.common.multiblock.preview.projection.SubstructureSelection;
import com.fish_dan_.data_energistics.common.trinity.autobuild.TrinityAutoBuildDraft;
import com.fish_dan_.data_energistics.common.trinity.autobuild.TrinityAutoBuildSubmission;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.OptionalInt;
import java.util.function.BiConsumer;
import java.util.function.LongPredicate;

/**
 * Binds one automatic-build draft to the controls authored in the hosted-window NBT.
 */
final class TrinityDataCoreAutoBuildPanel {

    private final StructurePreviewUi preview;
    private final HostSubUiContext context;
    private final BiConsumer<Long, TrinityAutoBuildSubmission> hostedAutoBuildAction;
    private final LongPredicate hostedAutoBuildPending;
    private final AutoBuildComposition composition;
    private final Button confirmButton;
    private TrinityAutoBuildDraft draft;

    TrinityDataCoreAutoBuildPanel(UIElement root,
                                  StructurePreviewUi preview,
                                  TrinityAutoBuildDraft draft,
                                  HostSubUiContext context,
                                  BiConsumer<Long, TrinityAutoBuildSubmission> hostedAutoBuildAction,
                                  LongPredicate hostedAutoBuildPending,
                                  AutoBuildComposition composition) {
        validateSupportedSelection(draft.spec(), draft.previewSelection());
        if (!preview.session().selection().equals(draft.previewSelection())) {
            throw new IllegalArgumentException("Trinity automatic-build draft and preview must start synchronized");
        }
        if (!preview.session().allowedStructureKeys().equals(draft.structureKeys())) {
            throw new IllegalArgumentException("Trinity automatic-build preview must allow all draft structures");
        }

        this.preview = preview;
        this.draft = draft;
        this.context = context;
        this.hostedAutoBuildAction = hostedAutoBuildAction;
        this.hostedAutoBuildPending = hostedAutoBuildPending;
        this.composition = composition;
        Label title = DEUiResources.require(root, "build_title", Label.class);
        title.setText(Component.translatable("screen.data_energistics.trinity_data_core.auto_build.title"));
        title.setAllowHitTest(false);
        DEUiResources.require(root, "build_close", Button.class).setOnClick(event -> context.requestClose());
        this.confirmButton = DEUiResources.require(root, "build_confirm", Button.class);
        this.composition.bindStructureActions(new AutoBuildComposition.StructureActions(
                () -> selectRelativeStructure(-1),
                () -> selectRelativeStructure(1)));
        this.confirmButton.setText(Component.empty());
        this.confirmButton.setOnClick(event -> submit());
        DEUiResources.require(this.confirmButton, "build_confirm_text", TextElement.class)
                .setText(Component.translatable("screen.data_energistics.multiblock_auto_build.confirm"));
        this.preview.panel().setSelectionChangeListener(this::replacePreviewSelection);
        root.addEventListener(UIEvents.TICK, ignored -> screenTick());
        refreshBoundState(null);
        screenTick();
    }

    private void screenTick() {
        long generation = this.context.generation();
        this.confirmButton.setActive(
                this.context.canSendServerAction() && !this.hostedAutoBuildPending.test(generation));
    }

    private void selectRelativeStructure(int direction) {
        this.preview.panel().selectStructure(relativeStructureKey(direction));
    }

    private void replacePreviewSelection(PreviewSelection selection) {
        String retainedContextId = activeAdjustmentContextId();
        validateSupportedSelection(this.draft.spec(), selection);
        TrinityAutoBuildDraft updated = this.draft;
        for (String structureKey : updated.structureKeys()) {
            SubstructureSelection structureSelection = selection.selection(structureKey);
            updated = updated.select(structureKey)
                    .withVariantIndex(structureSelection.variantIndex());
            String tierDomainId = updated.activeTierDomain().id();
            int tierValue = structureSelection.tierSelections().getInt(tierDomainId);
            if (!structureSelection.tierSelections().containsKey(tierDomainId)) {
                throw new IllegalStateException("Trinity automatic-build selection lacks tier domain " + tierDomainId);
            }
            updated = updated.withTier(tierValue);
            for (int unitIndex = 0; unitIndex < structureSelection.repeatCounts().size(); unitIndex++) {
                updated = updated.withRepeat(unitIndex, structureSelection.repeatCounts().getInt(unitIndex));
            }
            for (var candidate : structureSelection.candidateSelections().object2IntEntrySet()) {
                updated = updated.withCandidate(candidate.getKey(), candidate.getIntValue());
            }
        }
        updated = updated.select(selection.activeSubstructureId());
        if (!updated.previewSelection().equals(selection)) {
            throw new IllegalStateException("Trinity automatic-build draft could not reproduce its preview selection");
        }
        this.draft = updated;
        refreshBoundState(retainedContextId);
    }

    private void submit() {
        long generation = this.context.generation();
        if (!this.context.canSendServerAction() || this.hostedAutoBuildPending.test(generation)) {
            return;
        }
        if (!this.draft.previewSelection().equals(this.preview.session().selection())) {
            throw new IllegalStateException("Trinity automatic-build draft diverged from its preview session");
        }
        validateSupportedSelection(this.draft.spec(), this.draft.previewSelection());
        TrinityAutoBuildDraft submittedDraft = this.draft.withBuildRequested(true);
        this.hostedAutoBuildAction.accept(generation, submittedDraft.submission());
        this.draft = submittedDraft;
    }

    private void refreshBoundState(@Nullable String retainedContextId) {
        this.composition.setStructureTitle(structureTitle(this.draft.previewSelection().activeSubstructureId()));
        this.composition.setMaterials(this.preview.session().recipeView().inputs());
        this.composition.refreshLayers();
        rebuildAdjustmentContexts(retainedContextId);
        refreshStructureNavigationTooltips();
    }

    private void rebuildAdjustmentContexts(@Nullable String retainedContextId) {
        ObjectList<AutoBuildComposition.Adjustment> contexts = new ObjectArrayList<>();
        PreviewTierDomain tierDomain = this.draft.activeTierDomain();
        contexts.add(new AutoBuildComposition.Adjustment(
                "tier:" + tierDomain.id(),
                tierDomain::label,
                () -> tierDomain.option(this.draft.activeTierValue()).label(),
                this.preview.panel()::previousTier,
                this.preview.panel()::nextTier,
                () -> tierDomain.options().size() > 1));

        OptionalInt repeatUnit = this.draft.activeVariableRepeatUnit();
        if (repeatUnit.isPresent()) {
            int unitIndex = repeatUnit.getAsInt();
            contexts.add(new AutoBuildComposition.Adjustment(
                    "repeat:" + unitIndex,
                    () -> Component.translatable("screen.data_energistics.trinity_data_core.auto_build.adjustment.repeat"),
                    () -> Component.literal(Integer.toString(this.draft.activeRepeatCount())),
                    () -> this.preview.panel().previousRepeat(unitIndex),
                    () -> this.preview.panel().nextRepeat(unitIndex),
                    () -> true));
        }

        this.composition.setAdjustments(contexts, retainedContextId);
    }

    @Nullable
    private String activeAdjustmentContextId() {
        return this.composition.activeAdjustmentKey();
    }

    private void refreshStructureNavigationTooltips() {
        this.composition.setStructureTooltips(
                Component.translatable(
                        "screen.data_energistics.multiblock_preview.previous",
                        structureTitle(relativeStructureKey(-1))),
                Component.translatable(
                        "screen.data_energistics.multiblock_preview.next",
                        structureTitle(relativeStructureKey(1))));
        setTooltip(this.confirmButton, Component.translatable(
                "screen.data_energistics.multiblock_auto_build.confirm"));
    }

    private static void setTooltip(Button button, Component tooltip) {
        button.text.style(style -> style.tooltips(tooltip));
        button.style(style -> style.tooltips(tooltip));
    }

    private String relativeStructureKey(int direction) {
        List<String> structureKeys = this.draft.structureKeys();
        int current = structureKeys.indexOf(this.draft.previewSelection().activeSubstructureId());
        if (current < 0) {
            throw new IllegalStateException("Active Trinity automatic-build structure is absent from its draft");
        }
        return structureKeys.get(Math.floorMod(current + direction, structureKeys.size()));
    }

    private static Component structureTitle(String structureKey) {
        return Component.translatable(
                "screen.data_energistics.trinity_data_core.auto_build.structure." + structureKey);
    }

    private static void validateSupportedSelection(MultiblockPreviewSpec spec, PreviewSelection selection) {
        selection.validateAgainst(spec);
        for (var substructure : spec.substructures()) {
            SubstructureSelection structureSelection = selection.selection(substructure.id());
            if (substructure.variantCount() != 1 || structureSelection.variantIndex() != 0) {
                throw new IllegalStateException("Trinity automatic build currently requires one variant for " +
                        substructure.id());
            }
        }
    }
}
