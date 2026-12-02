package com.fish_dan_.data_energistics.integration.magic.goety.digitalsupply;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.Polarice3.Goety.api.blocks.entities.ISoulCandle;
import com.Polarice3.Goety.common.blocks.entities.CursedCageBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.SoulCandlestickBlockEntity;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Locates native candle sources without loading chunks and measures the actual native debit. */
@NullMarked
public final class GoetyCandleSouls {

    private static final int RADIUS = 8;
    private static final Comparator<BlockEntity> NATIVE_ORDER = Comparator.comparingInt((BlockEntity candle) -> candle.getBlockPos().getX())
            .thenComparingInt(candle -> candle.getBlockPos().getY())
            .thenComparingInt(candle -> candle.getBlockPos().getZ());

    private GoetyCandleSouls() {}

    public static void findPoweredCandles(ServerLevel level, BlockPos center, List<BlockEntity> candles) {
        candles.clear();
        GoetyMachineRange.visit(level, center, RADIUS, entity -> {
            if (entity instanceof ISoulCandle candle && candle.getSouls() > 0) candles.add(entity);
        });
        candles.sort(NATIVE_ORDER);
    }

    static ObjectList<CursedCageBlockEntity> cages(ServerLevel level, BlockPos center) {
        var result = new ObjectArrayList<CursedCageBlockEntity>();
        GoetyMachineRange.visit(level, center, RADIUS, entity -> {
            if (entity instanceof SoulCandlestickBlockEntity) {
                var cage = cage(entity);
                if (cage != null) result.add(cage);
            }
        });
        result.sort(NATIVE_ORDER);
        return result;
    }

    public static boolean waitingForSupply(ServerLevel level, BlockPos center) {
        return GoetyMachineRange.hasActiveSupply(level, center) &&
                GoetyMachineRange.anyMatch(level, center, RADIUS, entity -> entity instanceof SoulCandlestickBlockEntity && cage(entity) != null);
    }

    private static @Nullable CursedCageBlockEntity cage(BlockEntity candle) {
        var level = candle.getLevel();
        return level != null && GoetyMachineRange.loadedEntity(level, candle.getBlockPos().below()) instanceof CursedCageBlockEntity cage &&
                !cage.getItem().isEmpty() ? cage : null;
    }

    public static boolean pay(ISoulCandle candle, BlockPos machine) {
        int before = candle.getSouls();
        if (before <= 0) return false;
        candle.drainSouls(1, machine);
        return candle.getSouls() == before - 1;
    }
}
