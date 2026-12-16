package com.fish_dan_.data_energistics.integration.ae.ae2.crank.work;

import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;

import net.minecraft.core.UUIDUtil;
import net.minecraft.util.Mth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.UUID;

public record CrankWorkState(float angle, ObjectList<Worker> workers) {

    public static final CrankWorkState EMPTY = new CrankWorkState(0, ObjectImmutableList.of());
    public static final Codec<CrankWorkState> CODEC = RecordCodecBuilder.<CrankWorkState>create(instance -> instance.group(
            Codec.floatRange(0, Mth.TWO_PI).fieldOf("angle").forGetter(CrankWorkState::angle),
            Worker.CODEC.listOf(0, CrankRodGeometry.ARM_COUNT)
                    .<ObjectList<Worker>>xmap(ObjectImmutableList::new, workers -> workers)
                    .optionalFieldOf("workers", ObjectImmutableList.of()).forGetter(CrankWorkState::workers))
            .apply(instance, CrankWorkState::new)).validate(CrankWorkState::validate);

    private DataResult<CrankWorkState> validate() {
        if (!Float.isFinite(angle) || angle >= Mth.TWO_PI) return DataResult.error(() -> "Invalid crank work angle");
        int slots = 0;
        var dolls = new ObjectOpenHashSet<UUID>(workers.size());
        for (Worker worker : workers) {
            int bit = 1 << worker.slot();
            if ((slots & bit) != 0 || !dolls.add(worker.doll())) {
                return DataResult.error(() -> "Duplicate crank worker assignment");
            }
            slots |= bit;
        }
        return DataResult.success(this);
    }

    public record Worker(int slot, UUID doll) {

        private static final Codec<Worker> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, CrankRodGeometry.ARM_COUNT - 1).fieldOf("slot").forGetter(Worker::slot),
                UUIDUtil.CODEC.fieldOf("doll").forGetter(Worker::doll))
                .apply(instance, Worker::new));
    }
}
