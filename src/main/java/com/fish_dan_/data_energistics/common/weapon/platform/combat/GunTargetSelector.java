package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** Per-gun server-thread selection: usable shots precede pursuit, with a short stable selection interval. */
@NullMarked
@RequiredArgsConstructor
public final class GunTargetSelector {

    private final Entity source;
    private final Predicate<LivingEntity> canPursue;
    private final GunTargetOrder order = new GunTargetOrder();
    private @Nullable LivingEntity current;
    private boolean hadShot;
    private long selectAt;

    public @Nullable GunTarget select(GunTargetScan scan, GunForm form, GunConfiguration settings, long now) {
        boolean tracking = now < selectAt;
        if (tracking && current == null) return null;
        boolean medical = form == GunForm.MEDICAL;
        Vec3 origin = source.getBoundingBox().getCenter();
        GunTarget blocked = null;
        LivingEntity held = null;
        double heldPriority = -1;
        if (tracking) {
            held = current;
            if (scan.inRange(held)) heldPriority = scan.priority(held, settings, medical);
            if (heldPriority >= 0) {
                var tracked = GunTarget.trace(source, origin, form, held);
                // A newly blocked shot must yield immediately to a visible alternative.
                if (tracked.clear() || !hadShot && canPursue.test(held)) {
                    hadShot = tracked.clear();
                    return tracked;
                }
                blocked = tracked;
            }
        }
        var candidates = scan.candidates();
        order.begin(candidates.size());
        for (int index = 0; index < candidates.size(); index++) {
            var candidate = candidates.get(index);
            double priority = candidate == held ? heldPriority : scan.priority(candidate, settings, medical);
            if (priority < 0) continue;
            double distance = origin.distanceToSqr(candidate.getBoundingBox().getCenter());
            order.add(index, priority, distance * (candidate == current ? .8 : 1));
        }
        GunTarget selected = firstReachable(candidates, order.rank(medical), form, origin, blocked);
        current = selected == null ? null : selected.entity();
        hadShot = selected != null && selected.clear();
        selectAt = now + 4 + (source.getId() & 1);
        return selected;
    }

    private @Nullable GunTarget firstReachable(ObjectList<LivingEntity> candidates, IntList selected, GunForm form, Vec3 origin, @Nullable GunTarget blocked) {
        GunTarget pursuit = null;
        int budget = GunTargetOrder.TRACE_BUDGET - (blocked == null ? 0 : 1);
        for (int index = 0; index < selected.size(); index++) {
            var candidate = candidates.get(selected.getInt(index));
            GunTarget target;
            if (blocked != null && candidate == blocked.entity()) target = blocked;
            else {
                if (budget-- == 0) break;
                target = GunTarget.trace(source, origin, form, candidate);
            }
            if (target.clear()) return target;
            if (pursuit == null && canPursue.test(candidate)) pursuit = target;
        }
        return pursuit;
    }

    public void clear() {
        current = null;
        selectAt = 0;
        order.resetRotation();
    }
}
