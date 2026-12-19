package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import com.fish_dan_.data_energistics.common.weapon.platform.flight.FloatingGunFlight;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/** Per-gun server-thread selection: usable shots precede pursuit, with a short stable selection interval. */
@NullMarked
public final class GunTargetSelector {

    private static final Comparator<Candidate> ORDER = Comparator.comparingDouble(Candidate::priority).thenComparingDouble(Candidate::distance);
    private final ObjectArrayList<Candidate> ranked = new ObjectArrayList<>();
    private final int[] groupSizes = new int[3];
    private final int[] scanOffsets = new int[groupSizes.length];
    private @Nullable LivingEntity current;
    private long selectAt;

    public @Nullable LivingEntity select(GunTargetScan scan, GunForm form, GunConfiguration settings, FloatingGunFlight flight, long now) {
        boolean medical = form == GunForm.MEDICAL;
        if (now < selectAt && current != null && scan.inRange(current) && flight.canPursue(current) && scan.priority(current, settings, medical) >= 0) return current;
        Vec3 origin = flight.getBoundingBox().getCenter();
        for (LivingEntity candidate : scan.candidates()) {
            double priority = scan.priority(candidate, settings, medical);
            if (priority < 0 || !flight.canPursue(candidate)) continue;
            double distance = origin.distanceToSqr(candidate.getBoundingBox().getCenter());
            ranked.add(new Candidate(candidate, priority, distance * (candidate == current ? .8 : 1)));
            groupSizes[medical ? 0 : (int) priority]++;
        }
        ranked.sort(ORDER);
        current = firstReachable(flight, form, origin, medical ? 12 : 4);
        ranked.clear();
        for (int group = 0; group < groupSizes.length; group++) groupSizes[group] = 0;
        selectAt = now + 4 + (flight.getId() & 1);
        return current;
    }

    /** At most 24 traces. Always try the nearest half and rotate the other half within each priority group. */
    private @Nullable LivingEntity firstReachable(FloatingGunFlight flight, GunForm form, Vec3 origin, int head) {
        int start = 0;
        for (int group = 0; group < groupSizes.length; group++) {
            int size = groupSizes[group];
            int tail = size - head;
            int offset = scanOffsets[group];
            scanOffsets[group] = tail > head ? (offset + head) % tail : 0;
            for (int index = 0; index < Math.min(size, head * 2); index++) {
                int ordinal = index < head || tail <= head ? index : head + (offset + index - head) % tail;
                LivingEntity candidate = ranked.get(start + ordinal).entity();
                if (GunFiringSolution.aimed(form, origin, candidate).clear(flight.level(), flight)) return candidate;
            }
            start += size;
        }
        return ranked.isEmpty() ? null : ranked.getFirst().entity();
    }

    public void clear() {
        current = null;
        selectAt = 0;
        for (int group = 0; group < scanOffsets.length; group++) scanOffsets[group] = 0;
    }

    private record Candidate(LivingEntity entity, double priority, double distance) {}
}
