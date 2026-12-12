package com.fish_dan_.data_energistics.common.blockentity.decor;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.block.decor.DollBlock;
import com.fish_dan_.data_energistics.common.data.DEBlockEntities;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.doll.skin.DollSkinServer;
import com.fish_dan_.data_energistics.common.doll.skin.LegacyDollSkins;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost;
import com.fish_dan_.data_energistics.common.entity.doll.DollInventory;
import com.fish_dan_.data_energistics.common.item.decor.DollPlacement;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public class DollBlockEntity extends BlockEntity implements Nameable, DollHost {

    private static final String CUSTOM_NAME_TAG = "CustomName";
    private static final String SAVE_KEY = "Doll";
    private static final String DISPLAY_APPEARANCE = "Appearance";
    private final DollInventory inventory = new DollInventory();
    private @Nullable DollAppearance appearance;
    private float health = DollContents.MAX_HEALTH;
    private Optional<UUID> owner = Optional.empty();
    private boolean locked;
    private Behavior behavior = Behavior.CRANK;

    @Nullable
    private Component customName;

    public DollBlockEntity(BlockPos pos, BlockState state) {
        super(DEBlockEntities.FISH_DAN_BLOCK_ENTITY.get(), pos, state);
        inventory.addListener(container -> updateDisplay());
    }

    @Override
    public Component getName() {
        return customName == null ? getBlockState().getBlock().getName() : customName;
    }

    @Override
    public @Nullable Component getCustomName() {
        return customName;
    }

    public void setPlacement(@Nullable LivingEntity placer, @Nullable Component customName) {
        if (placer instanceof Player player) owner = Optional.of(player.getUUID());
        this.customName = customName;
        updateDisplay();
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        var contents = components.get(DEDataComponents.DOLL_CONTENTS);
        if (contents != null) restore(contents);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(CUSTOM_NAME_TAG, Tag.TAG_STRING)) {
            customName = Component.Serializer.fromJson(tag.getString(CUSTOM_NAME_TAG), registries);
        }
        if (tag.contains(SAVE_KEY, Tag.TAG_COMPOUND)) {
            SavedDoll.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound(SAVE_KEY))
                    .resultOrPartial(error -> Data_Energistics.LOGGER.error("Invalid doll block at {}: {}", worldPosition, error))
                    .ifPresent(state -> {
                        restore(state.contents());
                        locked = state.locked();
                        owner = state.owner();
                    });
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (customName != null) {
            tag.putString(CUSTOM_NAME_TAG, Component.Serializer.toJson(customName, registries));
        }
        tag.put(SAVE_KEY, SavedDoll.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
                new SavedDoll(contents(), locked, owner)).getOrThrow());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!getBlockState().is(DEBlocks.DOLL.get())) return tag;

        tag.put(DISPLAY_APPEARANCE, DollAppearance.CODEC.encodeStart(NbtOps.INSTANCE, appearance()).getOrThrow());
        NonNullList<ItemStack> equipment = NonNullList.withSize(DollInventory.CARRIER, ItemStack.EMPTY);
        for (int slot = 0; slot < equipment.size(); slot++) equipment.set(slot, inventory.getItem(slot));
        return ContainerHelper.saveAllItems(tag, equipment, registries);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(DISPLAY_APPEARANCE)) return;

        appearance = DollAppearance.CODEC.parse(NbtOps.INSTANCE, tag.get(DISPLAY_APPEARANCE))
                .resultOrPartial(error -> Data_Energistics.LOGGER.error("Invalid doll appearance at {}: {}", worldPosition, error))
                .orElse(DollAppearance.DEFAULT);
        NonNullList<ItemStack> equipment = NonNullList.withSize(DollInventory.CARRIER, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, equipment, registries);
        for (int slot = 0; slot < equipment.size(); slot++) inventory.setItem(slot, equipment.get(slot));
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }

    private void restore(DollContents contents) {
        appearance = contents.appearance();
        health = contents.health();
        behavior = contents.behavior();
        inventory.restore(contents.slots());
    }

    public void restoreFromEntity(ServerPlayer owner, DollEntity doll) {
        restore(doll.contents());
        locked = doll.dollView().locked();
        setPlacement(owner, doll.getCustomName());
    }

    private void updateDisplay() {
        if (level instanceof ServerLevel serverLevel && getBlockState().is(DEBlocks.DOLL.get())) {
            serverLevel.getChunkSource().blockChanged(worldPosition);
        }
        if (level == null || !level.isClientSide()) setChanged();
    }

    public DollContents contents() {
        return inventory.snapshot(appearance(), health, behavior);
    }

    public DollAppearance appearance() {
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
        return new View(appearance(), health, false, locked, Work.IDLE, 0, 0, behavior);
    }

    @Override
    public void setBehavior(Behavior behavior) {
        if (this.behavior == behavior) return;
        this.behavior = behavior;
        setChanged();
    }

    @Override
    public void applyAppearance(DollAppearance appearance) {
        this.appearance = appearance;
        updateDisplay();
    }

    @Override
    public boolean mayEdit(Player player) {
        return level == player.level() && !isRemoved() && player.level().getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64 && player.mayInteract(player.level(), worldPosition)
                && (owner.isEmpty() || owner.filter(player.getUUID()::equals).isPresent());
    }

    @Override
    public @Nullable String toggleActivation(ServerPlayer player) {
        if (!DollInventory.canActivate(inventory.getItem(DollInventory.CARRIER))) return "doll.data_energistics.carrier_required";
        var state = getBlockState();
        var doll = DollPlacement.activate(player, worldPosition, state.getValue(DollBlock.FACING), contents());
        if (doll == null) return "doll.data_energistics.blocked_placement";

        if (player.serverLevel().getBlockEntity(worldPosition) != this || !player.serverLevel().removeBlock(worldPosition, false)) {
            doll.discard();
            return "doll.data_energistics.blocked_placement";
        }
        doll.setCustomName(customName);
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

    private record SavedDoll(DollContents contents, boolean locked, Optional<UUID> owner) {

        private static final Codec<SavedDoll> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                DollContents.CODEC.fieldOf("contents").forGetter(SavedDoll::contents),
                Codec.BOOL.optionalFieldOf("locked", false).forGetter(SavedDoll::locked),
                UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(SavedDoll::owner))
                .apply(instance, SavedDoll::new));
    }
}
