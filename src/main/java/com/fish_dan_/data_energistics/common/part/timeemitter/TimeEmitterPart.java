package com.fish_dan_.data_energistics.common.part.timeemitter;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.menu.timeemitter.TimeEmitterMenu;
import com.fish_dan_.data_energistics.common.part.timeemitter.scheduling.TimeEmitterSchedule;
import com.fish_dan_.data_energistics.common.part.timeemitter.scheduling.TimeEmitterSchedule.Progress;

import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.parts.IPartModel;
import appeng.api.util.AECableType;
import appeng.items.parts.PartModels;
import appeng.parts.AEBasePart;
import appeng.parts.PartModel;
import appeng.parts.automation.StorageLevelEmitterPart;
import appeng.util.Platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class TimeEmitterPart extends AEBasePart implements IGridTickable {

    @PartModels
    public static final ResourceLocation OFF = Data_Energistics.id("part/time_emitter_off");
    @PartModels
    public static final ResourceLocation ON = Data_Energistics.id("part/time_emitter_on");
    private static final PartModel UNPOWERED = new PartModel(OFF, StorageLevelEmitterPart.MODEL_STATUS_OFF);
    private static final PartModel BOOTING = new PartModel(OFF, StorageLevelEmitterPart.MODEL_STATUS_ON);
    private static final PartModel READY = new PartModel(OFF, StorageLevelEmitterPart.MODEL_STATUS_HAS_CHANNEL);
    private static final PartModel EMITTING = new PartModel(ON, StorageLevelEmitterPart.MODEL_STATUS_HAS_CHANNEL);
    private static final DustParticleOptions PULSE_DUST = new DustParticleOptions(Vec3.fromRGB24(0xFFDB4C).toVector3f(), 1.0F);
    private static final TickingRequest REQUEST = new TickingRequest(1, 10, false, 1);

    private TimeEmitterConfig config = TimeEmitterConfig.INITIAL;
    private TimeEmitterSchedule schedule = new TimeEmitterSchedule(config.mode(), config.selected());
    private boolean configured;
    private long lastTick;
    private boolean running;
    private boolean emitting;

    public TimeEmitterPart(IPartItem<?> item) {
        super(item);
        getMainNode().setFlags().setIdlePowerUsage(0.5).addService(IGridTickable.class, this);
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 hit) {
        if (player instanceof ServerPlayer serverPlayer) TimeEmitterMenu.open(serverPlayer, this);
        return true;
    }

    public TimeEmitterConfig config() {
        return config;
    }

    public boolean configured() {
        return configured;
    }

    public int countdown() {
        if (!running) return 0;
        int ticks = emitting ? schedule.remaining() : schedule.next();
        return ticks == 0 ? 0 : (int) Math.max(0, ticks - (getLevel().getGameTime() - lastTick));
    }

    public void configure(TimeEmitterConfig config) {
        if (configured && this.config.equals(config)) return;
        setOutput(false);
        this.config = config;
        configured = true;
        schedule = new TimeEmitterSchedule(config.mode(), config.selected());
        running = false;
        getHost().markForSave();
        updateRunning();
    }

    @Override
    protected void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
        updateRunning();
    }

    private void updateRunning() {
        var node = getGridNode();
        boolean active = configured && node != null && node.isActive();
        if (active == running) return;
        running = active;
        if (active) {
            lastTick = getLevel().getGameTime();
            tickSchedule();
            node.getGrid().getTickManager().alertDevice(node);
        } else {
            schedule.pause(getLevel().getGameTime() - lastTick);
            setOutput(false);
            getHost().markForSave();
        }
    }

    @Override
    public void removeFromWorld() {
        running = false;
        if (!isClientSide()) setOutput(false);
        super.removeFromWorld();
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return REQUEST;
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        updateRunning();
        if (!running) return TickRateModulation.SLEEP;
        int delay = tickSchedule();
        return delay > REQUEST.maxTickRate() ? TickRateModulation.IDLE : TickRateModulation.URGENT;
    }

    private int tickSchedule() {
        long now = getLevel().getGameTime();
        int delay = schedule.advance(now - lastTick, getLevel().getDayTime());
        lastTick = now;
        setOutput(schedule.remaining() > 0);
        return delay;
    }

    private void setOutput(boolean value) {
        if (emitting == value) return;
        emitting = value;
        getHost().markForSave();
        getHost().markForUpdate();
        var pos = getBlockEntity().getBlockPos();
        Platform.notifyBlocksOfNeighbors(getLevel(), pos);
        Platform.notifyBlocksOfNeighbors(getLevel(), pos.relative(getSide()));
    }

    @Override
    public int isProvidingStrongPower() {
        return emitting ? 15 : 0;
    }

    @Override
    public int isProvidingWeakPower() {
        return isProvidingStrongPower();
    }

    @Override
    public boolean canConnectRedstone() {
        return true;
    }

    @Override
    public float getCableConnectionLength(AECableType cable) {
        return 16;
    }

    @Override
    public AECableType getDesiredConnectionType() {
        return AECableType.SMART;
    }

    @Override
    public void getBoxes(IPartCollisionHelper boxes) {
        boxes.addBox(7, 7, 11, 9, 9, 16);
    }

    @Override
    public IPartModel getStaticModels() {
        if (!isPowered()) return UNPOWERED;
        if (!isActive()) return BOOTING;
        return emitting ? EMITTING : READY;
    }

    @Override
    public void animateTick(Level level, BlockPos pos, RandomSource random) {
        if (!emitting) return;
        var side = getSide();
        level.addParticle(PULSE_DUST,
                pos.getX() + 0.5 + side.getStepX() * 0.45 + (random.nextFloat() - 0.5) * 0.2,
                pos.getY() + 0.5 + side.getStepY() * 0.45 + (random.nextFloat() - 0.5) * 0.2,
                pos.getZ() + 0.5 + side.getStepZ() * 0.45 + (random.nextFloat() - 0.5) * 0.2,
                0, 0, 0);
    }

    @Override
    public void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(emitting);
    }

    @Override
    public boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        boolean old = emitting;
        emitting = data.readBoolean();
        return changed || old != emitting;
    }

    private record Saved(TimeEmitterConfig config, Progress progress) {

        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TimeEmitterConfig.CODEC.fieldOf("config").forGetter(Saved::config),
                Progress.CODEC.fieldOf("progress").forGetter(Saved::progress)).apply(instance, Saved::new));
    }

    @Override
    public void writeToNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.writeToNBT(data, registries);
        if (configured) {
            var saved = new Saved(config, schedule.save(running ? getLevel().getGameTime() - lastTick : 0));
            data.put("timer", Saved.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow());
        }
    }

    @Override
    public void readFromNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.readFromNBT(data, registries);
        configured = false;
        running = false;
        config = TimeEmitterConfig.INITIAL;
        var timer = data.get("timer");
        if (timer == null) return;
        try {
            var saved = Saved.CODEC.parse(NbtOps.INSTANCE, timer).getOrThrow(IllegalArgumentException::new);
            var restored = new TimeEmitterSchedule(saved.config.mode(), saved.config.selected());
            restored.restore(saved.progress);
            config = saved.config;
            schedule = restored;
            configured = true;
        } catch (IllegalArgumentException invalid) {
            Data_Energistics.LOGGER.warn("Disabled invalid ME time emitter at {} on {}", getBlockEntity().getBlockPos(), getSide(), invalid);
        }
    }
}
