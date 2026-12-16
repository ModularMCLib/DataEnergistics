package com.fish_dan_.data_energistics.common.menu.timeemitter;

import com.fish_dan_.data_energistics.common.data.DEMenus;
import com.fish_dan_.data_energistics.common.gui.timeemitter.TimeEmitterUi;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterConfig;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterPart;

import com.lowdragmc.lowdraglib2.gui.factory.IContainerUIHolder;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerMenu;
import com.lowdragmc.lowdraglib2.gui.sync.SyncValue;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.time.ZoneId;

@NullMarked
public final class TimeEmitterMenu implements IContainerUIHolder {

    private final @Nullable TimeEmitterPart part;
    private @Nullable TimeEmitterConfig sent;
    private long lastSync;
    private CompoundTag snapshot = new CompoundTag();
    private CompoundTag encodedConfig = new CompoundTag();
    private @Nullable TimeEmitterConfig received;
    private Status status = new Status(0, false, 0, "UTC", false, false, false, 0);

    public record Status(long dayTime, boolean daylight, long wallMillis, String zone, boolean online,
                         boolean configured, boolean emitting, int countdown) {

        static final Codec<Status> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("dayTime").forGetter(Status::dayTime),
                Codec.BOOL.fieldOf("daylight").forGetter(Status::daylight),
                Codec.LONG.fieldOf("wallMillis").forGetter(Status::wallMillis),
                Codec.STRING.fieldOf("zone").forGetter(Status::zone),
                Codec.BOOL.fieldOf("online").forGetter(Status::online),
                Codec.BOOL.fieldOf("configured").forGetter(Status::configured),
                Codec.BOOL.fieldOf("emitting").forGetter(Status::emitting),
                Codec.INT.fieldOf("countdown").forGetter(Status::countdown)).apply(instance, Status::new));
    }

    public Status status() {
        return status;
    }

    public TimeEmitterMenu(@Nullable TimeEmitterPart part) {
        this.part = part;
    }

    public static void open(ServerPlayer player, TimeEmitterPart part) {
        var holder = new TimeEmitterMenu(part);
        if (holder.isStillValid(player)) {
            player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new ModularUIContainerMenu(DEMenus.TIME_EMITTER.get(), id, inventory, holder),
                    Component.translatable("item.data_energistics.time_emitter")));
        }
    }

    @Override
    public boolean isStillValid(Player player) {
        if (part == null) return player.level().isClientSide();
        if (part.getLevel() != player.level() || !part.getHost().isInWorld() ||
                part.getHost().getPart(part.getSide()) != part)
            return false;
        var pos = part.getBlockEntity().getBlockPos();
        return player.canInteractWithBlock(pos, 1.0) && player.mayInteract(player.level(), pos);
    }

    public void apply(Player player, CompoundTag input) {
        if (part == null || player.isSpectator() ||
                !(player.containerMenu instanceof ModularUIContainerMenu menu) ||
                menu.uiHolder != this || !isStillValid(player))
            return;
        TimeEmitterConfig.CODEC.parse(NbtOps.INSTANCE, input).result().ifPresent(part::configure);
    }

    @Override
    public ModularUI createUI(Player player) {
        var ui = TimeEmitterUi.create(this, player);
        var config = new SyncValue<>("time_config", CompoundTag.class, new CompoundTag());
        var state = new SyncValue<>("time_state", CompoundTag.class, new CompoundTag());
        boolean client = player.level().isClientSide();
        config.setToSync(!client);
        config.setAcceptSync(client);
        state.setToSync(!client);
        state.setAcceptSync(client);
        if (part != null) {
            config.setValueProvider(() -> {
                if (sent != part.config()) {
                    sent = part.config();
                    snapshot = new CompoundTag();
                    encodedConfig = encode(sent);
                }
                return encodedConfig;
            });
            state.setValueProvider(() -> sample(part));
        } else {
            config.addListener(value -> received = TimeEmitterConfig.CODEC.parse(NbtOps.INSTANCE, value).getOrThrow());
            state.addListener(data -> status = Status.CODEC.parse(NbtOps.INSTANCE, data).getOrThrow());
        }
        ui.syncManager.registerSyncValue(config);
        ui.syncManager.registerSyncValue(state);
        return ui;
    }

    public static CompoundTag encode(TimeEmitterConfig config) {
        return (CompoundTag) TimeEmitterConfig.CODEC.encodeStart(NbtOps.INSTANCE, config).getOrThrow();
    }

    public @Nullable TimeEmitterConfig received() {
        return received;
    }

    private CompoundTag sample(TimeEmitterPart host) {
        var level = host.getLevel();
        long tick = level.getGameTime();
        boolean powered = host.getMainNode().isActive();
        boolean output = host.isProvidingStrongPower() != 0;
        if (snapshot.isEmpty() || status.online != powered || status.emitting != output ||
                tick - lastSync >= 10 || level.getDayTime() != status.dayTime + (status.daylight ? tick - lastSync : 0)) {
            lastSync = tick;
            status = new Status(level.getDayTime(), level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT),
                    System.currentTimeMillis(), ZoneId.systemDefault().getId(), powered, host.configured(), output, host.countdown());
            snapshot = (CompoundTag) Status.CODEC.encodeStart(NbtOps.INSTANCE, status).getOrThrow();
        }
        return snapshot;
    }
}
