package com.fish_dan_.data_energistics.client.weapon.platform;

import com.fish_dan_.data_energistics.client.hud.weapon_platform.TacticalHudLayer;
import com.fish_dan_.data_energistics.client.weapon.platform.vision.PlatformVisionRenderer;
import com.fish_dan_.data_energistics.client.weapon.platform.vision.VisionSectionCache;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarDelta;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarSweep;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.ShieldVisualSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.TargetSnapshot;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import it.unimi.dsi.fastutil.objects.ObjectCollections;

/** Client-thread snapshot shared by menu-independent HUD controls. Cleared on disconnect and equipment loss. */
public final class PlatformClientState {

    public static PlatformSnapshot snapshot = PlatformSnapshot.EMPTY;
    public static RadarSweep echoes = RadarSweep.EMPTY;
    private static final Int2ObjectLinkedOpenHashMap<TargetSnapshot> RADAR = new Int2ObjectLinkedOpenHashMap<>();
    public static final ObjectCollection<TargetSnapshot> targets = ObjectCollections.unmodifiable(RADAR.values());
    public static final Int2ObjectLinkedOpenHashMap<ShieldVisualSnapshot> shields = new Int2ObjectLinkedOpenHashMap<>();

    private PlatformClientState() {}

    public static void accept(PlatformSnapshot value) {
        snapshot = value;
        if (!value.hudEnabled() || value.failed() || !value.systems().hud().tracksTargets(value.unlocks())) clearRadar();
        if (!value.present()) {
            PlatformVisionRenderer.clear();
            VisionSectionCache.clear();
        }
    }

    public static void clear() {
        accept(PlatformSnapshot.EMPTY);
        shields.clear();
        TacticalHudLayer.clear();
    }

    private static void clearRadar() {
        RADAR.clear();
        echoes = RadarSweep.EMPTY;
    }

    public static void radar(RadarDelta delta) {
        if (delta.reset()) clearRadar();
        for (var it = delta.removed().iterator(); it.hasNext();) RADAR.remove(it.nextInt());
        // Frames draw newest contacts first. Refreshes retain the original insertion order.
        for (var target : delta.changed()) {
            if (RADAR.replace(target.entity(), target) == null) RADAR.putAndMoveToFirst(target.entity(), target);
        }
    }
}
