package com.fish_dan_.data_energistics.integration.magic.thaumaturge.key;

import com.fish_dan_.data_energistics.Data_Energistics;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** AE storage counts centivis, with separate identities for chunk aura and each primal. */
@NullMarked
public final class ThaumaturgeVisKey extends AEKey {

    public static final int CENTIVIS_PER_VIS = 100;
    public static final ThaumaturgeVisKey AURA = new ThaumaturgeVisKey(Data_Energistics.id("aura_vis"), null);
    private static final Reference2ObjectOpenHashMap<ResourceKey<IAspect>, ThaumaturgeVisKey> BY_PRIMAL = new Reference2ObjectOpenHashMap<>();
    private static final Object2ObjectOpenHashMap<ResourceLocation, ThaumaturgeVisKey> BY_ID = new Object2ObjectOpenHashMap<>();
    public static final ObjectList<ThaumaturgeVisKey> PRIMALS = new ObjectImmutableList<>(TTAspects.PRIMALS.stream()
            .map(primal -> new ThaumaturgeVisKey(Data_Energistics.id("vis/" + primal.location().getPath()), primal)).toList());

    static {
        BY_ID.put(AURA.id, AURA);
        for (ThaumaturgeVisKey key : PRIMALS) {
            BY_ID.put(key.id, key);
            BY_PRIMAL.put(key.primal, key);
        }
    }

    private static final MapCodec<ThaumaturgeVisKey> CODEC = ResourceLocation.CODEC.fieldOf("id").flatXmap(
            id -> {
                var key = BY_ID.get(id);
                return key == null ? DataResult.error(() -> "Unknown Vis key " + id) : DataResult.success(key);
            },
            key -> DataResult.success(key.id));
    public static final AEKeyType TYPE = new AEKeyType(Data_Energistics.id("thaumaturge_vis"), ThaumaturgeVisKey.class,
            Component.translatable("key_type.data_energistics.thaumaturge_vis")) {

        @Override
        public MapCodec<ThaumaturgeVisKey> codec() {
            return ThaumaturgeVisKey.CODEC;
        }

        @Override
        public @Nullable AEKey readFromPacket(RegistryFriendlyByteBuf buffer) {
            return BY_ID.get(buffer.readResourceLocation());
        }

        @Override
        public int getAmountPerUnit() {
            return CENTIVIS_PER_VIS;
        }

        @Override
        public int getAmountPerByte() {
            return 8 * CENTIVIS_PER_VIS;
        }

        @Override
        public String getUnitSymbol() {
            return "Vis";
        }
    };

    private final ResourceLocation id;
    private final @Nullable ResourceKey<IAspect> primal;

    private ThaumaturgeVisKey(ResourceLocation id, @Nullable ResourceKey<IAspect> primal) {
        this.id = id;
        this.primal = primal;
    }

    public static @Nullable ThaumaturgeVisKey forPrimal(ResourceKey<IAspect> primal) {
        return BY_PRIMAL.get(primal);
    }

    public @Nullable ResourceKey<IAspect> primal() {
        return this.primal;
    }

    @Override
    public AEKeyType getType() {
        return TYPE;
    }

    @Override
    public AEKey dropSecondary() {
        return this;
    }

    @Override
    public CompoundTag toTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", this.id.toString());
        return tag;
    }

    @Override
    public Object getPrimaryKey() {
        return this.id;
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public void writeToPacket(RegistryFriendlyByteBuf buffer) {
        buffer.writeResourceLocation(this.id);
    }

    @Override
    protected Component computeDisplayName() {
        return this.primal == null ? Component.translatable("key.data_energistics.aura_vis") :
                Component.translatable("key.data_energistics.primal_vis", Component.translatable("aspect.thaumaturge." + this.primal.location().getPath()));
    }

    @Override
    public boolean hasComponents() {
        return false;
    }

    @Override
    public ItemStack wrapForDisplayOrFilter() {
        return GenericStack.wrapInItemStack(this, 1);
    }

    @Override
    public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {
        drops.add(GenericStack.wrapInItemStack(this, amount));
    }
}
