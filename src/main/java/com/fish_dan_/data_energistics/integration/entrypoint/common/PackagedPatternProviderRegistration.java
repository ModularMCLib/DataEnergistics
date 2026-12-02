package com.fish_dan_.data_energistics.integration.entrypoint.common;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsRegistry;
import com.fish_dan_.data_energistics.api.registry.adaptive.AdaptivePatternProviderProfile;
import com.fish_dan_.data_energistics.api.registry.adaptive.AdaptivePatternProviderRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.definition.PatternProviderRuntimeRegistration;
import com.fish_dan_.data_energistics.common.blockentity.patternprovider.DigitalPackagedPatternProviderBlockEntity;
import com.fish_dan_.data_energistics.common.entrypoint.provider.AdaptivePatternProviderRegistrationFactory;
import com.fish_dan_.data_energistics.integration.ae.ae2.patternprovider.packaged.PackagedAdaptiveRoute;

import appeng.api.stacks.AEItemKey;

import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** Registers the digital packaged provider as one adaptive profile handling all installed machine adapters. */
@DataEnergisticsEntrypoint
public final class PackagedPatternProviderRegistration implements DataEnergisticsPlugin {

    @Override
    public void register(DataEnergisticsRegistry registry) {
        registry.patternProviders().registerRuntime(PatternProviderRuntimeRegistration
                .<DigitalPackagedPatternProviderBlockEntity>builder()
                .registrationId(Data_Energistics.id("digital_packaged_provider_runtime"))
                .providerType(DigitalPackagedPatternProviderBlockEntity.class)
                .matchingMetadataSource(DigitalPackagedPatternProviderBlockEntity::matchingMetadata)
                .build());
        var matcher = AdaptivePatternProviderRegistrationFactory.itemIds(
                "data_energistics:digital_packaged_pattern_provider");
        registry.adaptivePatternProviders().register(new AdaptivePatternProviderRegistration(
                Data_Energistics.id("adaptive_pattern_provider/digital_packaged"),
                providerStack -> resolveProfile(matcher, providerStack),
                new PackagedAdaptiveRoute()));
    }

    private static @Nullable AdaptivePatternProviderProfile resolveProfile(
                                                                           Predicate<ItemStack> matcher,
                                                                           ItemStack providerStack) {
        if (!matcher.test(providerStack)) {
            return null;
        }
        ItemStack icon = providerStack.copyWithCount(1);
        AEItemKey terminalIcon = AEItemKey.of(icon);
        if (terminalIcon == null) {
            throw new IllegalStateException("Adaptive pattern provider item has no AE item key");
        }
        return new AdaptivePatternProviderProfile(
                36,
                icon,
                terminalIcon,
                icon.getHoverName(),
                ObjectList.of(),
                ObjectList.of(),
                AdaptivePatternProviderRegistrationFactory.capabilities());
    }
}
