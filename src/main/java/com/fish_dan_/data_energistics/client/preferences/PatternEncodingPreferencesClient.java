package com.fish_dan_.data_energistics.client.preferences;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedRecipeCatalog;
import com.fish_dan_.data_energistics.common.menu.patternencoding.PatternEncodingPreferenceMenu;
import com.fish_dan_.data_energistics.common.menu.patternencoding.PatternEncodingPreferenceSession;
import com.fish_dan_.data_energistics.common.menu.patternencoding.PatternEncodingPreviewMenu;
import com.fish_dan_.data_energistics.common.menu.patternencoding.PatternEncodingRankingContext;
import com.fish_dan_.data_energistics.common.menu.patternencoding.PatternEncodingSourceAware;
import com.fish_dan_.data_energistics.common.menu.patternencoding.source.PatternEncodingSourceHelper;
import com.fish_dan_.data_energistics.common.menu.patternprovider.PatternProviderClickStatistic;
import com.fish_dan_.data_energistics.common.network.packets.patternencoding.PatternEncodingPreferencesSyncPayload;
import com.fish_dan_.data_energistics.config.client.ClientConfigurations;
import com.fish_dan_.data_energistics.config.client.patternencoding.PatternEncodingClientPreferences;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronPattern;

import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.EncodingMode;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

/**
 * Applies local JSON preferences to client menus and publishes one bounded authoritative snapshot.
 */
public final class PatternEncodingPreferencesClient {

    private PatternEncodingPreferencesClient() {}

    /**
     * Initializes menu preferences from the local JSON values or their defaults.
     */
    public static void initializeMenu(AbstractContainerMenu menu) {
        Interfaces interfaces = Interfaces.require(menu);
        PatternEncodingClientPreferences preferences = ClientConfigurations.PATTERN_ENCODING_PREFERENCES;
        interfaces.sourceAware().data_energistics$setUploadEnabled(preferences.uploadEnabled());
        interfaces.sourceAware().data_energistics$setPatternSourceEnabled(preferences.patternSourceEnabled());
        ResourceLocation workstation = preferences.lastWorkstation();
        interfaces.sourceAware().data_energistics$setLastEncodedPatternSource(workstation.getPath().isEmpty() ? null : workstation);
        PatternEncodingPreferenceSession session = interfaces.preferenceMenu().data_energistics$getPreferenceSession();
        restoreEncodedPattern(menu, interfaces);
        if (session.rankingContext() == null && !session.hasDeferredSnapshot()) {
            ResourceLocation fixedWorkstation = PatternEncodingSourceHelper.resolveFallbackWorkstationForMode(
                    interfaces.previewMenu().data_energistics$getEncodingMode());
            PatternEncodingRankingContext fixedContext = PatternEncodingSourceHelper.resolveFixedModeRankingContext(
                    interfaces.previewMenu().data_energistics$getEncodingMode(), fixedWorkstation);
            session.setRecipeContext(fixedContext, fixedContext == null ? session.recipeId() : null);
        }
        sendSnapshot(menu);
    }

    /**
     * Persists the fixed vanilla context using the mode resolved for this exact successful viewer transfer.
     */
    public static void captureTransferredRecipe(AbstractContainerMenu menu, EncodingMode transferMode) {
        Interfaces interfaces = Interfaces.require(menu);
        ResourceLocation fixedWorkstation = PatternEncodingSourceHelper.resolveFallbackWorkstationForMode(
                transferMode);
        if (fixedWorkstation == null) {
            throw new IllegalStateException("Processing transfers require an exact viewer context");
        }
        PatternEncodingPreferenceSession session = interfaces.preferenceMenu().data_energistics$getPreferenceSession();
        session.rememberEncodedPattern(interfaces.previewMenu());
        session.setRankingContext(
                PatternEncodingSourceHelper.resolveFixedModeRankingContext(
                        transferMode, fixedWorkstation));
        session.deferSnapshotUntil(transferMode);
    }

    /**
     * Persists a successful processing transfer with its exact recipe-type context.
     */
    public static void captureTransferredProcessingRecipe(AbstractContainerMenu menu,
                                                          PatternEncodingRankingContext rankingContext,
                                                          @Nullable ResourceLocation recipeId) {
        Interfaces interfaces = Interfaces.require(menu);
        PatternEncodingPreferenceSession session = interfaces.preferenceMenu().data_energistics$getPreferenceSession();
        session.rememberEncodedPattern(interfaces.previewMenu());
        if (interfaces.sourceAware().data_energistics$isPatternSourceEnabled() ||
                PackagedRecipeCatalog.supportsType(rankingContext.recipeTypeId())) {
            session.setRecipeContext(rankingContext, recipeId);
        } else {
            session.setRecipeContext(null, recipeId);
        }
        session.deferSnapshotUntil(EncodingMode.PROCESSING);
    }

    public static void toggleGoetyItemBrew(PatternEncodingTermMenu menu) {
        var interfaces = Interfaces.require(menu);
        if (interfaces.previewMenu().data_energistics$getEncodingMode() != EncodingMode.PROCESSING) return;
        var session = interfaces.preferenceMenu().data_energistics$getPreferenceSession();
        session.rememberEncodedPattern(interfaces.previewMenu());
        if (GoetyCauldronPattern.ITEM_BREW.equals(session.recipeId())) {
            session.setRecipeContext(null, null);
        } else {
            session.setRecipeContext(PatternEncodingRankingContext.of(GoetyCauldronPattern.BREWING_TYPE), GoetyCauldronPattern.ITEM_BREW);
        }
        interfaces.sourceAware().data_energistics$setPendingPatternSource(null);
        sendSnapshot(menu);
    }

    /**
     * Publishes one transfer snapshot after the target menu mode has been synchronized for at least one client tick.
     */
    public static void flushDeferredSnapshot(AbstractContainerMenu menu) {
        Interfaces interfaces = Interfaces.require(menu);
        restoreEncodedPattern(menu, interfaces);
        PatternEncodingPreferenceSession session = interfaces.preferenceMenu().data_energistics$getPreferenceSession();
        if (session.consumeDeferredSnapshotIfReady(interfaces.previewMenu().data_energistics$getEncodingMode())) {
            sendSnapshot(menu);
        }
    }

    /**
     * Removes stale recipe-viewer context after category or workstation lookup fails.
     */
    public static void clearTransferredRecipeContext(PatternEncodingTermMenu menu) {
        try {
            Interfaces interfaces = Interfaces.require(menu);
            interfaces.preferenceMenu().data_energistics$getPreferenceSession().rememberEncodedPattern(
                    interfaces.previewMenu());
            PatternEncodingSourceHelper.clearViewerTransferContext(menu);
            sendSnapshot(menu);
        } catch (RuntimeException exception) {
            Data_Energistics.LOGGER.error(
                    "Failed to clear stale pattern recipe-viewer context after a transfer lookup error",
                    exception);
        }
    }

    /**
     * Persists and synchronizes the global upload-owner preference.
     */
    public static void setUploadEnabled(AbstractContainerMenu menu, boolean enabled) {
        Interfaces interfaces = Interfaces.require(menu);
        ClientConfigurations.PATTERN_ENCODING_PREFERENCES.setUploadEnabled(enabled);
        interfaces.sourceAware().data_energistics$setUploadEnabled(enabled);
        sendSnapshot(menu);
    }

    /**
     * Persists and synchronizes recipe-type recording while retaining the existing preference key.
     */
    public static void setPatternSourceEnabled(AbstractContainerMenu menu, boolean enabled) {
        Interfaces interfaces = Interfaces.require(menu);
        restoreEncodedPattern(menu, interfaces);
        ClientConfigurations.PATTERN_ENCODING_PREFERENCES.setPatternSourceEnabled(enabled);
        interfaces.sourceAware().data_energistics$setPatternSourceEnabled(enabled);
        if (!enabled) {
            PatternEncodingPreferenceSession session = interfaces.preferenceMenu()
                    .data_energistics$getPreferenceSession();
            PatternEncodingRankingContext context = session.rankingContext();
            session.setRecipeContext(
                    context != null && PackagedRecipeCatalog.supportsType(context.recipeTypeId()) ? context : null,
                    session.recipeId());
            interfaces.sourceAware().data_energistics$setPendingPatternSource(null);
        }
        sendSnapshot(menu);
    }

    /**
     * Sends one monotonic snapshot for the exact current menu.
     */
    public static void sendSnapshot(AbstractContainerMenu menu) {
        Interfaces interfaces = Interfaces.require(menu);
        restoreEncodedPattern(menu, interfaces);
        PatternEncodingClientPreferences preferences = ClientConfigurations.PATTERN_ENCODING_PREFERENCES;
        PatternEncodingPreferenceSession session = interfaces.preferenceMenu().data_energistics$getPreferenceSession();
        if (session.hasDeferredSnapshot()) {
            return;
        }
        ObjectSet<String> leafDigests = new ObjectLinkedOpenHashSet<>();
        for (PatternEncodingPreviewMenu.SyncedPatternProvider provider : interfaces.previewMenu().data_energistics$getSyncedPatternProviders()) {
            for (PatternEncodingPreviewMenu.SyncedPatternProviderLeaf leaf : provider.leaves()) {
                leafDigests.add(leaf.providerDigest());
            }
        }
        PatternEncodingRankingContext rankingContext = session.rankingContext();
        ObjectList<PatternEncodingPreferencesSyncPayload.LeafStatistic> statistics = ObjectLists.emptyList();
        if (rankingContext != null) {
            statistics = new ObjectArrayList<>();
            for (PatternProviderClickStatistic statistic : preferences.statistics(rankingContext, leafDigests)) {
                statistics.add(toPayloadStatistic(statistic));
            }
        }

        PacketDistributor.sendToServer(new PatternEncodingPreferencesSyncPayload(
                menu.containerId,
                session.nextOutgoingSequence(),
                preferences.uploadEnabled(),
                preferences.patternSourceEnabled(),
                rankingContext,
                session.recipeId(),
                statistics));
    }

    private static void restoreEncodedPattern(AbstractContainerMenu menu, Interfaces interfaces) {
        PatternEncodingPreferenceSession session = interfaces.preferenceMenu().data_energistics$getPreferenceSession();
        EncodingMode restoredMode = session.restoreEncodedPattern(
                interfaces.previewMenu(), ((PatternEncodingTermMenu) menu).getPlayer().level());
        if (restoredMode != null) {
            session.deferSnapshotUntil(restoredMode);
        }
    }

    private static PatternEncodingPreferencesSyncPayload.LeafStatistic toPayloadStatistic(
                                                                                          PatternProviderClickStatistic statistic) {
        return new PatternEncodingPreferencesSyncPayload.LeafStatistic(
                statistic.providerDigest(), statistic.count());
    }

    private record Interfaces(PatternEncodingPreferenceMenu preferenceMenu,
                              PatternEncodingPreviewMenu previewMenu,
                              PatternEncodingSourceAware sourceAware) {

        private static Interfaces require(AbstractContainerMenu menu) {
            if (!(menu instanceof PatternEncodingPreferenceMenu preferenceMenu) || !(menu instanceof PatternEncodingPreviewMenu previewMenu) || !(menu instanceof PatternEncodingSourceAware sourceAware)) {
                throw new IllegalArgumentException("Menu does not support pattern encoding preferences: " + menu);
            }
            return new Interfaces(preferenceMenu, previewMenu, sourceAware);
        }
    }
}
