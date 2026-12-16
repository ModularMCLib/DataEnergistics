package com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.progress;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgress;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressMeasure;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressPhase;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Bounded latest-state confirmation-menu planning progress sent only from the server menu thread. */
public record TrinityCraftConfirmPlanningProgressPayload(int containerId,
                                                         long planRevision,
                                                         long sequence,
                                                         TrinityPlanningProgress progress)
        implements CustomPacketPayload {

    public static final Type<TrinityCraftConfirmPlanningProgressPayload> TYPE = new Type<>(
            Data_Energistics.id("trinity_craft_confirm_planning_progress"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TrinityCraftConfirmPlanningProgressPayload> STREAM_CODEC = CustomPacketPayload.codec(TrinityCraftConfirmPlanningProgressPayload::write,
            TrinityCraftConfirmPlanningProgressPayload::new);

    private TrinityCraftConfirmPlanningProgressPayload(RegistryFriendlyByteBuf buffer) {
        this(
                buffer.readVarInt(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                new TrinityPlanningProgress(
                        TrinityPlanningProgressPhase.STREAM_CODEC.decode(buffer),
                        TrinityPlanningProgressMeasure.STREAM_CODEC.decode(buffer),
                        buffer.readVarInt(),
                        buffer.readVarInt(),
                        buffer.readVarInt(),
                        buffer.readVarInt(),
                        buffer.readVarInt(),
                        buffer.readVarInt(),
                        buffer.readVarInt(),
                        buffer.readVarLong()));
    }

    @Override
    public Type<TrinityCraftConfirmPlanningProgressPayload> type() {
        return TYPE;
    }

    /** Delivers the envelope only after moving onto the client game thread. */
    public static void handle(TrinityCraftConfirmPlanningProgressPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TrinityCraftConfirmPlanningProgressClientHandler.receive(payload, context.player()));
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.containerId);
        buffer.writeVarLong(this.planRevision);
        buffer.writeVarLong(this.sequence);
        TrinityPlanningProgressPhase.STREAM_CODEC.encode(buffer, this.progress.phase());
        TrinityPlanningProgressMeasure.STREAM_CODEC.encode(buffer, this.progress.measure());
        buffer.writeVarInt(this.progress.completedUnits());
        buffer.writeVarInt(this.progress.totalUnits());
        buffer.writeVarInt(this.progress.routeStates());
        buffer.writeVarInt(this.progress.routeStateLimit());
        buffer.writeVarInt(this.progress.solverPasses());
        buffer.writeVarInt(this.progress.solverModels());
        buffer.writeVarInt(this.progress.jointStates());
        buffer.writeVarLong(this.progress.solverNanos());
    }
}
