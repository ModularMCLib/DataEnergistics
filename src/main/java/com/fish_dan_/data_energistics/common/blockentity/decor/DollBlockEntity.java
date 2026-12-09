package com.fish_dan_.data_energistics.common.blockentity.decor;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.block.decor.DollBlock;
import com.fish_dan_.data_energistics.common.data.DEBlockEntities;
import com.fish_dan_.data_energistics.common.doll.skin.DollSkinServer;
import com.fish_dan_.data_energistics.common.doll.skin.LegacyDollSkins;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost;
import com.fish_dan_.data_energistics.common.entity.doll.DollInventory;
import com.fish_dan_.data_energistics.common.item.decor.DollPlacement;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

public class DollBlockEntity extends BlockEntity implements Nameable, DollHost {

    private static final String CUSTOM_NAME_TAG = "CustomName";
    private static final String SAVE_KEY = "Doll";
    private final DollInventory inventory = new DollInventory();
    private @Nullable DollAppearance appearance;
    private boolean locked;

    @Nullable
    private Component customName;

    public DollBlockEntity(BlockPos pos, BlockState state) {
        super(DEBlockEntities.FISH_DAN_BLOCK_ENTITY.get(), pos, state);
        inventory.addListener(container -> setChanged());
    }

    @Override
    public Component getName() {
        return customName == null ? getBlockState().getBlock().getName() : customName;
    }

    @Override
    public @Nullable Component getCustomName() {
        return customName;
    }

    public void setCustomName(@Nullable Component customName) {
        this.customName = customName;
        setChanged();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(CUSTOM_NAME_TAG, Tag.TAG_STRING)) {
            customName = Component.Serializer.fromJson(tag.getString(CUSTOM_NAME_TAG), registries);
        }
        if (tag.contains(SAVE_KEY, Tag.TAG_COMPOUND)) {
            LegacyContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound(SAVE_KEY))
                    .resultOrPartial(error -> Data_Energistics.LOGGER.error("Invalid legacy doll at {}: {}", worldPosition, error))
                    .ifPresent(state -> {
                        appearance = state.contents().appearance();
                        inventory.restore(state.contents().slots());
                        locked = state.locked();
                    });
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (customName != null) {
            tag.putString(CUSTOM_NAME_TAG, Component.Serializer.toJson(customName, registries));
        }
        tag.put(SAVE_KEY, LegacyContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
                new LegacyContents(contents(), locked)).getOrThrow());
    }

    public DollContents contents() {
        return inventory.snapshot(appearance(), DollContents.MAX_HEALTH);
    }

    private DollAppearance appearance() {
        if (appearance != null) return appearance;
        var state = getBlockState();
        var oldId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        int variant = state.getValue(DollBlock.VARIANT);
        return level instanceof ServerLevel serverLevel ? DollSkinServer.legacy(serverLevel, oldId, variant) : LegacyDollSkins.appearance(oldId, variant);
    }

    @Override
    public DollInventory dollInventory() {
        return inventory;
    }

    @Override
    public View dollView() {
        return new View(appearance(), DollContents.MAX_HEALTH, false, locked, Work.IDLE, 0);
    }

    @Override
    public void applyAppearance(DollAppearance appearance) {
        this.appearance = appearance;
        setChanged();
    }

    @Override
    public boolean mayEdit(Player player) {
        return level == player.level() && !isRemoved() && player.level().getBlockEntity(worldPosition) == this && player.distanceToSqr(worldPosition.getCenter()) <= 64 && player.mayInteract(player.level(), worldPosition);
    }

    @Override
    public @Nullable String toggleActivation(ServerPlayer player) {
        if (!DollInventory.canActivate(inventory.getItem(DollInventory.CARRIER))) return "doll.data_energistics.carrier_required";
        var state = getBlockState();
        var doll = DollPlacement.spawn(player, worldPosition, state.getValue(DollBlock.FACING), contents(), true);
        if (doll == null) return "doll.data_energistics.blocked_placement";

        if (player.serverLevel().getBlockEntity(worldPosition) != this || !player.serverLevel().removeBlock(worldPosition, false)) {
            doll.discard();
            return "doll.data_energistics.blocked_placement";
        }
        doll.toggleActivation(player);
        DollMenu.open(player, doll);
        return null;
    }

    @Override
    public @Nullable String toggleLock() {
        locked = !locked;
        setChanged();
        return null;
    }

    private record LegacyContents(DollContents contents, boolean locked) {

        private static final Codec<LegacyContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                DollContents.CODEC.fieldOf("contents").forGetter(LegacyContents::contents),
                Codec.BOOL.optionalFieldOf("locked", false).forGetter(LegacyContents::locked))
                .apply(instance, LegacyContents::new));
    }
}
