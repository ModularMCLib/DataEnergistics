package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.ints.IntList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** Per-gun server-thread selection: usable shots precede pursuit, with a short stable selection interval. */
@NullMarked
public final class GunTargetSelector {

    private final Entity source;
    public final SensorRay camera;
    private final Predicate<LivingEntity> canPursue;
    private final GunTargetOrder order = new GunTargetOrder();
    private @Nullable LivingEntity current;
    private boolean hadShot;
    private boolean guarding;
    private long selectAt;

    public GunTargetSelector(Entity source, Predicate<LivingEntity> canPursue) {
        this.source = source;
        this.canPursue = canPursue;
        camera = new SensorRay(source);
    }

    /** An unreachable lock or immediate threat still keeps the drone on station between retries. */
    public boolean guarding() {
        return guarding;
    }

    public @Nullable GunTarget select(GunTargetScan scan, GunForm form, GunConfiguration settings, long now) {
        boolean medical = form == GunForm.MEDICAL;
        // Wake idle weapons together on confirmation without interrupting a current engagement.
        boolean tracking = now < selectAt && (current != null || medical || !scan.isNewContact());
        if (tracking && current == null) return null;
        Vec3 origin = source.getBoundingBox().getCenter();
        GunTarget blocked = null;
        LivingEntity held = null;
        double heldPriority = -1;
        if (tracking) {
            held = current;
            if (scan.inRange(held)) {
                heldPriority = scan.priority(held, settings, medical);
                if (!scan.identified(camera, held, heldPriority, medical)) heldPriority = -1;
            }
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
        guarding = false;
        for (int index = 0; index < candidates.size(); index++) {
            var candidate = candidates.get(index);
            double priority = candidate == held ? heldPriority : scan.priority(candidate, settings, medical);
            if (priority < 0) continue;
            if (!medical && priority < GunTargetScan.AttackPriority.AUTOMATIC.ordinal()) guarding = true;
            double distance = origin.distanceToSqr(candidate.getBoundingBox().getCenter());
            order.add(index, priority, distance * (candidate == current ? .8 : 1));
        }
        GunTarget selected = firstReachable(scan, order.rank(medical), form, origin, blocked);
        current = selected == null ? null : selected.entity();
        hadShot = selected != null && selected.clear();
        selectAt = now + 4 + (source.getId() & 1);
        return selected;
    }

    private @Nullable GunTarget firstReachable(GunTargetScan scan, IntList selected, GunForm form, Vec3 origin,
                                               @Nullable GunTarget blocked) {
        var candidates = scan.candidates();
        boolean medical = form == GunForm.MEDICAL;
        GunTarget pursuit = null;
        int budget = GunTargetOrder.TRACE_BUDGET - (blocked == null ? 0 : 1);
        for (int index = 0; index < selected.size(); index++) {
            int id = selected.getInt(index);
            var candidate = candidates.get(id);
            GunTarget target;
            if (blocked != null && candidate == blocked.entity()) target = blocked;
            else {
                if (budget-- == 0) break;
                if (!scan.identified(camera, candidate, order.priority(id), medical)) continue;
                target = GunTarget.trace(source, origin, form, candidate);
            }
            if (target.clear()) return target;
            if (pursuit == null && canPursue.test(candidate)) pursuit = target;
        }
        return pursuit;
    }

    public void clear() {
        current = null;
        guarding = false;
        selectAt = 0;
        order.resetRotation();
    }
}
