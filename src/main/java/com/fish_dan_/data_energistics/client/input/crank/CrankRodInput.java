package com.fish_dan_.data_energistics.client.input.crank;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.blockentity.machine.WoodenCrankBlockEntity;
import com.fish_dan_.data_energistics.common.network.packets.crank.CrankRodInteractPayload;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodInteraction;

import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID, value = Dist.CLIENT)
public final class CrankRodInput {

    private CrankRodInput() {}

    @SubscribeEvent
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) return;
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || player.isSpectator() || minecraft.screen != null) return;

        boolean attach = CrankRodInteraction.holdingRod(player, event.getHand());
        if (!attach && (event.getHand() != InteractionHand.MAIN_HAND || !CrankRodInteraction.removingRod(player))) return;

        var ray = CrankRodInteraction.ray(player);
        double distance = minecraft.hitResult instanceof EntityHitResult hit ? ray.eye().distanceToSqr(hit.getLocation()) : Double.POSITIVE_INFINITY;
        WoodenCrankBlockEntity closest = null;
        var chunks = player.level().getChunkSource();
        int radius = CrankRodGeometry.MAX_BLOCK_EXTENSION;
        int minX = SectionPos.blockToSectionCoord(Mth.floor(Math.min(ray.eye().x, ray.limit().x) - radius));
        int maxX = SectionPos.blockToSectionCoord(Mth.floor(Math.max(ray.eye().x, ray.limit().x) + radius));
        int minZ = SectionPos.blockToSectionCoord(Mth.floor(Math.min(ray.eye().z, ray.limit().z) - radius));
        int maxZ = SectionPos.blockToSectionCoord(Mth.floor(Math.max(ray.eye().z, ray.limit().z) + radius));

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!(chunks.getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
                for (var candidate : chunk.getBlockEntities().values()) {
                    if (!(candidate instanceof WoodenCrankBlockEntity crank)) continue;
                    var hit = ray.hit(crank, attach);
                    if (hit != null && hit.distance() < distance) {
                        closest = crank;
                        distance = hit.distance();
                    }
                }
            }
        }
        if (closest == null) return;
        PacketDistributor.sendToServer(new CrankRodInteractPayload(closest.getBlockPos(), event.getHand() == InteractionHand.OFF_HAND));
        event.setCanceled(true);
        event.setSwingHand(true);
    }
}
