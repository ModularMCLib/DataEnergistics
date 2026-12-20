package com.fish_dan_.data_energistics.common.trinity.host;

import com.fish_dan_.data_energistics.common.crafting.trinity.status.TrinityCpuListStatus;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternMaintenanceSnapshot;

import com.lowdragmc.lowdraglib2.syncdata.AccessorRegistries;
import com.lowdragmc.lowdraglib2.syncdata.accessor.direct.CustomDirectAccessor;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import com.mojang.serialization.Codec;

/** Immutable Trinity snapshots registered during common mod construction. */
public enum TrinityDataCoreSyncAccessors {

    STORAGE_STATUS(TrinityDataCoreStorageStatus.class, TrinityDataCoreStorageStatus.CODEC, TrinityDataCoreStorageStatus.STREAM_CODEC),
    STORAGE_VIEW(TrinityDataCoreStorageView.class, TrinityDataCoreStorageView.CODEC, TrinityDataCoreStorageView.STREAM_CODEC),
    PATTERN_CATALOG(TrinityPatternCatalogView.class, TrinityPatternCatalogView.CODEC, TrinityPatternCatalogView.STREAM_CODEC),
    CPU_LIST(TrinityCpuListStatus.class, TrinityCpuListStatus.CODEC, TrinityCpuListStatus.STREAM_CODEC),
    HOST_STATUS(TrinityDataCoreHostStatus.class, TrinityDataCoreHostStatus.CODEC, TrinityDataCoreHostStatus.STREAM_CODEC),
    PATTERN_MAINTENANCE(TrinityPatternMaintenanceSnapshot.class, TrinityPatternMaintenanceSnapshot.CODEC, TrinityPatternMaintenanceSnapshot.STREAM_CODEC);

    private final CustomDirectAccessor<?> accessor;

    <T> TrinityDataCoreSyncAccessors(Class<T> type, Codec<T> codec, StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
        this.accessor = CustomDirectAccessor.builder(type).codec(codec).streamCodec(streamCodec).build();
    }

    /** Called once by the common proxy before menus are constructed. LDLib2 serializes registry writes. */
    public static void init() {
        for (var snapshot : values()) {
            AccessorRegistries.registerAccessor(snapshot.accessor, 100);
        }
    }
}
