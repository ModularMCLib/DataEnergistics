package com.fish_dan_.data_energistics.common.entity.doll;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import org.jspecify.annotations.Nullable;

/** Server-side menu endpoint shared by a placed entity and a legacy doll block during migration. */
public interface DollHost {

    /** Returns the authoritative inventory for this host's lifetime. */
    DollInventory dollInventory();

    /** Returns the current appearance and status for synchronization with the menu. */
    View dollView();

    /** Applies an already authorized appearance on the server thread. */
    void applyAppearance(DollAppearance appearance);

    /** Confirms this player is still close to a live host and is entitled to use it. */
    boolean mayEdit(Player player);

    /** Starts or stops work and returns the translation key of a rejected action, if any. */
    @Nullable
    String toggleActivation(ServerPlayer player);

    /** Toggles carrier locking and returns the translation key of a rejected action, if any. */
    @Nullable
    String toggleLock();

    /** Releases any legacy block editing reservation owned by the player. */
    default void closeMenu(Player player) {}

    enum Work {

        IDLE,
        ROAMING,
        CRANKING,
        BLOCKED;

        private static final Work[] VALUES = values();
        public static final StreamCodec<RegistryFriendlyByteBuf, Work> STREAM_CODEC = ByteBufCodecs.VAR_INT
                .map(Work::byIndex, Work::ordinal).cast();

        public static Work byIndex(int index) {
            if (index < 0 || index >= VALUES.length) throw new IllegalArgumentException("Invalid doll work state: " + index);
            return VALUES[index];
        }
    }

    record View(DollAppearance appearance, float health, boolean active, boolean locked, Work work, int workers) {

        public static final View DEFAULT = new View(DollAppearance.DEFAULT, DollContents.MAX_HEALTH, false, false, Work.IDLE, 0);
        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
                DollAppearance.STREAM_CODEC, View::appearance,
                ByteBufCodecs.FLOAT, View::health,
                ByteBufCodecs.BOOL, View::active,
                ByteBufCodecs.BOOL, View::locked,
                Work.STREAM_CODEC, View::work,
                ByteBufCodecs.VAR_INT, View::workers,
                View::new);
    }
}
