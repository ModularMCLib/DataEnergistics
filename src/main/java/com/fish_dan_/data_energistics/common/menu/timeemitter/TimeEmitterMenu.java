package com.fish_dan_.data_energistics.common.menu.timeemitter;

import com.fish_dan_.data_energistics.common.data.DEMenus;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterConfig;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterPart;

import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.GameRules;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.jspecify.annotations.Nullable;

import java.time.ZoneId;

public final class TimeEmitterMenu extends AEBaseMenu {

    private static final String APPLY = "apply";
    private final @Nullable TimeEmitterPart part;
    private @Nullable TimeEmitterConfig sent;
    private long lastSync = Long.MIN_VALUE;

    @GuiSync(801)
    public String configuration = "";
    @GuiSync(802)
    public long dayTime;
    @GuiSync(803)
    public long wallMillis;
    @GuiSync(804)
    public String zone = "UTC";
    @GuiSync(805)
    public boolean daylight;
    @GuiSync(806)
    public boolean online;
    @GuiSync(807)
    public boolean configured;
    @GuiSync(808)
    public boolean emitting;
    @GuiSync(809)
    public int countdown;

    public TimeEmitterMenu(int id, Inventory inventory, @Nullable TimeEmitterPart part) {
        super(DEMenus.TIME_EMITTER.get(), id, inventory, part);
        this.part = part;
        createPlayerInventorySlots(inventory);
        registerClientAction(APPLY, JsonObject.class, this::apply);
    }

    public void submit(TimeEmitterConfig config) {
        sendClientAction(APPLY, encode(config));
    }

    private static JsonObject encode(TimeEmitterConfig config) {
        return TimeEmitterConfig.CODEC.encodeStart(JsonOps.INSTANCE, config).getOrThrow().getAsJsonObject();
    }

    public TimeEmitterConfig readConfig() {
        return TimeEmitterConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(configuration)).getOrThrow();
    }

    private void apply(@Nullable JsonObject input) {
        var player = getPlayer();
        if (input == null || part == null || player.containerMenu != this || !stillValid(player) ||
                player.isSpectator() || part.getLevel() != player.level() ||
                !part.getHost().isInWorld() || part.getHost().getPart(part.getSide()) != part)
            return;
        var pos = part.getBlockEntity().getBlockPos();
        if (!player.canInteractWithBlock(pos, 1.0) || !player.mayInteract(player.level(), pos)) return;
        TimeEmitterConfig.CODEC.parse(JsonOps.INSTANCE, input).result().ifPresent(part::configure);
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide() && part != null) {
            var level = part.getLevel();
            long tick = level.getGameTime();
            boolean powered = part.getMainNode().isActive();
            boolean output = part.isProvidingStrongPower() != 0;
            if (sent != part.config() || online != powered || emitting != output ||
                    tick - lastSync >= 10 || level.getDayTime() != dayTime + (daylight ? tick - lastSync : 0)) {
                if (sent != part.config()) {
                    sent = part.config();
                    configuration = encode(sent).toString();
                }
                lastSync = tick;
                dayTime = level.getDayTime();
                daylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
                wallMillis = System.currentTimeMillis();
                zone = ZoneId.systemDefault().getId();
                online = powered;
                configured = part.configured();
                emitting = output;
                countdown = part.countdown();
            }
        }
        super.broadcastChanges();
    }
}
