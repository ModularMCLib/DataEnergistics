package com.fish_dan_.data_energistics.common.weapon.platform.storage;

import com.fish_dan_.data_energistics.Data_Energistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

import java.util.Locale;
import java.util.function.Predicate;

/** Optional protection groups are persisted on the platform; research is evaluated at the mutation boundary. */
@Builder(toBuilder = true)
public record DisarmProtection(boolean enabled, boolean armor, boolean curios, boolean mainHand, boolean offHand) {

    public static final DisarmProtection DEFAULT = new DisarmProtection(true, false, false, false, false);
    public static final Codec<DisarmProtection> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(DisarmProtection::enabled),
            Codec.BOOL.optionalFieldOf("armor", false).forGetter(DisarmProtection::armor),
            Codec.BOOL.optionalFieldOf("curios", false).forGetter(DisarmProtection::curios),
            Codec.BOOL.optionalFieldOf("main_hand", false).forGetter(DisarmProtection::mainHand),
            Codec.BOOL.optionalFieldOf("off_hand", false).forGetter(DisarmProtection::offHand))
            .apply(instance, DisarmProtection::new));

    @RequiredArgsConstructor
    public enum Group {

        ENABLED(DisarmProtection::enabled),
        ARMOR(DisarmProtection::armor),
        CURIOS(DisarmProtection::curios),
        MAIN_HAND(DisarmProtection::mainHand),
        OFF_HAND(DisarmProtection::offHand);

        public static final ObjectList<Group> ALL = ObjectList.of(values());
        public final String translationKey = Data_Energistics.id("weapon_platform.disarm").toLanguageKey("gui", name().toLowerCase(Locale.ROOT));
        private final Predicate<DisarmProtection> selected;
    }

    public boolean enabled(Group group) {
        return group.selected.test(this);
    }

    public DisarmProtection withGroup(Group group, boolean enabled) {
        return switch (group) {
            case ENABLED -> toBuilder().enabled(enabled).build();
            case ARMOR -> toBuilder().armor(enabled).build();
            case CURIOS -> toBuilder().curios(enabled).build();
            case MAIN_HAND -> toBuilder().mainHand(enabled).build();
            case OFF_HAND -> toBuilder().offHand(enabled).build();
        };
    }
}
