package com.fish_dan_.data_energistics.common.entity.doll;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;

import com.mojang.serialization.Codec;
import org.jspecify.annotations.Nullable;

/** Menu endpoint shared by doll blocks and entities. The server thread owns the live host. */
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

    /** Selects the behavior for this host on the server thread, including while inactive. */
    void setBehavior(Behavior behavior);

    /** Releases any legacy block editing reservation owned by the player. */
    default void closeMenu(Player player) {}

    enum Behavior implements StringRepresentable {

        WANDER("wander"),
        CRANK("crank");

        public static final Codec<Behavior> CODEC = StringRepresentable.fromEnum(Behavior::values);
        static final StreamCodec<RegistryFriendlyByteBuf, Behavior> STREAM_CODEC = ByteBufCodecs.BOOL
                .map(crank -> crank ? CRANK : WANDER, behavior -> behavior == CRANK).cast();

        private final String name;

        Behavior(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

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

    record View(DollAppearance appearance, float health, boolean active, boolean locked, Work work, int workers, int walkSpeed,
                Behavior behavior) {

        public static final int WALK_SPEED_STEPS = 16;
        public static final View DEFAULT = new View(DollAppearance.DEFAULT, DollContents.MAX_HEALTH, false, false, Work.IDLE, 0, 0, Behavior.CRANK);
        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.of(
                (buffer, view) -> {
                    DollAppearance.STREAM_CODEC.encode(buffer, view.appearance);
                    buffer.writeFloat(view.health);
                    buffer.writeBoolean(view.active);
                    buffer.writeBoolean(view.locked);
                    Work.STREAM_CODEC.encode(buffer, view.work);
                    buffer.writeVarInt(view.workers);
                    buffer.writeByte(view.walkSpeed);
                    Behavior.STREAM_CODEC.encode(buffer, view.behavior);
                },
                buffer -> new View(DollAppearance.STREAM_CODEC.decode(buffer), buffer.readFloat(),
                        buffer.readBoolean(), buffer.readBoolean(), Work.STREAM_CODEC.decode(buffer),
                        buffer.readVarInt(), readWalkSpeed(buffer), Behavior.STREAM_CODEC.decode(buffer)));

        private static int readWalkSpeed(FriendlyByteBuf buffer) {
            int speed = buffer.readUnsignedByte();
            if (speed > WALK_SPEED_STEPS) throw new IllegalArgumentException("Invalid doll walking speed: " + speed);
            return speed;
        }

        public float walkAnimationSpeed() {
            return walkSpeed / (float) WALK_SPEED_STEPS;
        }
    }
}
