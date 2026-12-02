package com.fish_dan_.data_energistics.common.entrypoint.provider;

import com.fish_dan_.data_energistics.api.registry.provider.callback.PatternProviderMenuOpenResult;
import com.fish_dan_.data_energistics.api.registry.provider.definition.PatternProviderRuntimeRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.dispatch.PatternProviderDispatchHooks;
import com.fish_dan_.data_energistics.api.registry.provider.runtime.PatternProviderMatchingMetadata;
import com.fish_dan_.data_energistics.common.pattern.ProviderIdentity;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.helpers.patternprovider.PatternContainer;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.function.Function;

/** Selects registered callbacks against the live provider in priority order. */
public final class PatternProviderRuntimeAdapters {

    private final ObjectList<PatternProviderRuntimeRegistration<?>> registrations = new ObjectArrayList<>();

    void register(PatternProviderRuntimeRegistration<?> registration) {
        if (registration.runtimeLink() == null && registration.identitySource() == null && registration.matchingMetadataSource() == null &&
                registration.menuOpener() == null && registration.upgradeInventorySource() == null && registration.dispatchHooks() == null)
            throw new IllegalArgumentException("Pattern provider runtime registration requires a callback: " + registration.registrationId());
        this.registrations.add(registration);
        this.registrations.sort(Comparator.comparingInt(
                (PatternProviderRuntimeRegistration<?> entry) -> entry.priority()).reversed());
    }

    @Nullable
    PatternContainer container(Object provider) {
        var link = callback(provider, PatternProviderRuntimeRegistration::runtimeLink);
        return link == null ? null : link.patternContainer(provider);
    }

    @Nullable
    ProviderIdentity identity(Object provider) {
        var source = callback(provider, PatternProviderRuntimeRegistration::identitySource);
        return source == null ? null : ProviderIdentity.fromExternal(source.providerIdentity(provider), "Registered provider");
    }

    @Nullable
    public PatternProviderMatchingMetadata matchingMetadata(PatternContainer provider, @Nullable ResourceLocation recipeCategoryId) {
        var source = callback(provider, PatternProviderRuntimeRegistration::matchingMetadataSource);
        return source == null ? null : source.matchingMetadata(provider, recipeCategoryId);
    }

    public boolean hasMenuOpener(PatternContainer provider) {
        return callback(provider, PatternProviderRuntimeRegistration::menuOpener) != null;
    }

    public PatternProviderMenuOpenResult openMenu(PatternContainer provider, ServerPlayer player) {
        var opener = callback(provider, PatternProviderRuntimeRegistration::menuOpener);
        return opener == null ? PatternProviderMenuOpenResult.PASS : opener.apply(provider, player);
    }

    @Nullable
    public IUpgradeInventory upgradeInventory(Object host) {
        var source = callback(host, PatternProviderRuntimeRegistration::upgradeInventorySource);
        return source == null ? null : source.apply(host);
    }

    @Nullable
    public PatternProviderDispatchHooks createDispatchHooks(Object logic) {
        var factory = callback(logic, PatternProviderRuntimeRegistration::dispatchHooks);
        return factory == null ? null : factory.apply(logic);
    }

    private <C> @Nullable C callback(Object provider, Function<PatternProviderRuntimeRegistration<Object>, @Nullable C> select) {
        for (var registration : this.registrations) {
            if (!registration.providerType().isInstance(provider)) continue;
            // Callers invoke the chosen callback only with this checked provider.
            @SuppressWarnings("unchecked")
            var typed = (PatternProviderRuntimeRegistration<Object>) registration;
            var callback = select.apply(typed);
            if (callback != null) return callback;
        }
        return null;
    }
}
