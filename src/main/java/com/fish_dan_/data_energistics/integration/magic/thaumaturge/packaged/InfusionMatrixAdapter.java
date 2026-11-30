package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.matching.ProcessingMatchMode;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedPatternEncoding;
import com.fish_dan_.data_energistics.common.crafting.pattern.matching.EncodedPatternMatching;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;
import com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.infusion.InfusionMatrixAccess;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeEssentiaKeys;

import appeng.api.crafting.IPatternDetails;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionInput;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionJobRecipe;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRunicAugmentRecipe;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Stages a real infusion layout and leaves the job, instability, and native output on the placed matrix. */
@NullMarked
public final class InfusionMatrixAdapter extends ThaumaturgeRecipeAuthorization implements PackagedMachineAdapter {

    private static final ObjectSet<ResourceLocation> TYPES = ObjectSet.of(Data_Energistics.id("thaumaturge:infusion"),
            Data_Energistics.id("thaumaturge:infusion_enchantment"), Data_Energistics.id("thaumaturge:runic_augment"));
    private static final String POSITIONS = "infusion_positions";
    private static final String ESSENTIA = "infusion_essentia";

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("thaumaturge_infusion_matrix");
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return TYPES;
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return ObjectSet.of(Data_Energistics.id("thaumaturge:infusion_matrix"));
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof BlockEntityInfusionMatrix;
    }

    @Override
    public @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation recipeId, ItemStack pattern) {
        var holder = level.getRecipeManager().byKey(recipeId).orElse(null);
        var processing = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (holder == null || !(holder.value() instanceof InfusionJobRecipe recipe) || processing == null) return null;
        var ingredients = ThaumaturgePackagedStacks.split(level, PackagedPatternEncoding.suppliedInputs(processing), null);
        if (ingredients == null) return null;
        var input = match(level, recipe, ingredients.items(), null);
        if (input == null) return null;
        var withEssentia = ThaumaturgePackagedStacks.withEssentia(pattern, recipe.jobEssentia(input));
        if (withEssentia == null) return null;
        return PackagedPatternEncoding.withReturns(withEssentia, withEssentia.get(AEComponents.ENCODED_PROCESSING_PATTERN),
                result(level, recipe, input).getCount(), returns(input));
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] inputs) {
        if (!areaLoaded(level, position) || !(level.getBlockEntity(position) instanceof BlockEntityInfusionMatrix matrix) || matrix.isCrafting() || !MatrixEnvironment.validLocation(level, position)) return null;
        var holder = level.getRecipeManager().byKey(recipeId).orElse(null);
        if (holder == null || !(holder.value() instanceof InfusionJobRecipe recipe)) return null;
        var ingredients = ThaumaturgePackagedStacks.split(level, inputs, null);
        if (ingredients == null) return null;
        var input = match(level, recipe, ingredients.items(), pattern);
        if (input == null || !affordableInputs(level, recipe, input, ingredients.essentia())) return null;

        var environment = MatrixEnvironment.survey(level, position);
        if (environment.pedestals().size() < input.components().size()) return null;
        var central = position.below(2);
        if (!emptyPedestal(level, central)) return null;
        var positions = new LongArrayList(environment.pedestals().size() + 6);
        positions.add(position.asLong());
        positions.add(central.asLong());
        for (var pedestal : environment.pedestals()) {
            if (!emptyPedestal(level, pedestal)) return null;
            positions.add(pedestal.asLong());
        }
        for (int x : new int[] { -1, 1 }) for (int z : new int[] { -1, 1 }) {
            positions.add(position.offset(x, -2, z).asLong());
        }
        var items = new ObjectArrayList<ItemStack>(input.size());
        items.add(input.catalyst());
        items.addAll(input.components());
        var progress = ThaumaturgePackagedStacks.save(level, items, ingredients.essentia(), result(level, recipe, input));
        progress.putLongArray(POSITIONS, positions.toLongArray());
        return progress;
    }

    @Override
    public LongList occupiedPositions(ServerLevel level, BlockPos position, CompoundTag preparation) {
        return LongArrayList.wrap(preparation.getLongArray(POSITIONS));
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var level = operation.level();
        if (!(level.getBlockEntity(operation.position()) instanceof BlockEntityInfusionMatrix matrix)) return false;
        if (!operation.progress().getBoolean("started")) return start(operation, matrix);
        if (matrix.isCrafting()) return false;
        var evidence = PackagedRecoveryJournal.get(level).read(operation.id());
        if (!NativePackagedJob.finished(evidence) || !PackagedOutputMatching.matches(operation,
                ThaumaturgePackagedStacks.expected(operation), NativePackagedJob.product(operation, evidence))) {
            PackagedMachineClaims.get(level).retireOperation(operation.id());
            return true;
        }
        collect(operation, matrix, evidence);
        operation.complete();
        return true;
    }

    private static boolean start(PackagedMachineOperation operation, BlockEntityInfusionMatrix matrix) {
        var level = operation.level();
        var pos = operation.position();
        if (matrix.isCrafting() || !areaLoaded(level, pos) || !MatrixEnvironment.validLocation(level, pos)) return false;
        var holder = level.getRecipeManager().byKey(operation.recipeId()).orElse(null);
        if (holder == null || !(holder.value() instanceof InfusionJobRecipe)) {
            PackagedMachineClaims.get(level).retireOperation(operation.id());
            return true;
        }
        var player = actor(operation, holder);
        if (player == null) return false;

        var items = ThaumaturgePackagedStacks.items(operation);
        var positions = operation.progress().getLongArray(POSITIONS);
        if (items.isEmpty() || items.size() >= positions.length) throw new IllegalArgumentException("Invalid packaged infusion layout");
        var positionsInUse = new LongOpenHashSet(positions);
        for (var pedestal : MatrixEnvironment.survey(level, pos).pedestals()) {
            if (!positionsInUse.contains(pedestal.asLong()) || !emptyPedestal(level, pedestal)) return false;
        }
        var pedestals = new ObjectArrayList<BlockEntityPedestal>(items.size());
        for (int index = 0; index < items.size(); index++) {
            if (!(level.getBlockEntity(BlockPos.of(positions[index + 1])) instanceof BlockEntityPedestal pedestal) || !pedestal.getItem().isEmpty()) return false;
            pedestals.add(pedestal);
        }
        for (int index = 0; index < items.size(); index++) pedestals.get(index).setItem(items.get(index).copy());
        if (!matrix.isActive()) matrix.onRightClick(level, player);
        if (!NativeRecipeSelection.run(holder, player, () -> matrix.tryStartCraft(level, player))) {
            for (var pedestal : pedestals) pedestal.clearContent();
            return false;
        }
        for (int index = 0; index < items.size(); index++) {
            var stack = items.get(index);
            operation.delivered(AEItemKey.of(stack), stack.getCount());
            NativePackagedJob.claim(pedestals.get(index), operation.id());
        }
        NativePackagedJob.claim(matrix, operation.id());
        var balance = new CompoundTag();
        ThaumaturgePackagedStacks.fundEssentia(operation, balance);
        var evidence = new CompoundTag();
        evidence.put(ESSENTIA, balance);
        PackagedRecoveryJournal.get(level).write(operation.id(), evidence);
        operation.progress().putBoolean("started", true);
        operation.changed();
        return true;
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        if (!operation.progress().getBoolean("started")) return true;
        var level = operation.level();
        var evidence = PackagedRecoveryJournal.get(level).read(operation.id());
        var matrix = level.getBlockEntity(operation.position()) instanceof BlockEntityInfusionMatrix existing ? existing : null;
        if (matrix != null && NativePackagedJob.owns(matrix, operation.id()) && matrix.isCrafting()) {
            ((InfusionMatrixAccess) (Object) matrix).dataEnergistics$failCraft(level);
        }
        collect(operation, matrix, evidence);
        return true;
    }

    private static void collect(PackagedMachineOperation operation, @Nullable BlockEntityInfusionMatrix matrix, CompoundTag evidence) {
        var level = operation.level();
        var items = ThaumaturgePackagedStacks.items(operation);
        var positions = operation.progress().getLongArray(POSITIONS);
        var catalystReturn = NativePackagedJob.finished(evidence) ? NativePackagedJob.product(operation, evidence) : items.getFirst();
        for (int index = 0; index < items.size(); index++) {
            if (!(level.getBlockEntity(BlockPos.of(positions[index + 1])) instanceof BlockEntityPedestal pedestal) || !NativePackagedJob.owns(pedestal, operation.id())) continue;
            var original = items.get(index);
            var expected = index == 0 ? catalystReturn : original.getCraftingRemainingItem();
            var actual = pedestal.getItem();
            if (ItemStack.matches(actual, expected) || index > 0 && ItemStack.matches(actual, original)) {
                pedestal.clearContent();
                ThaumaturgePackagedStacks.returned(operation, actual);
            }
            NativePackagedJob.release(pedestal);
        }
        NativePackagedJob.collectDrops(operation);
        ThaumaturgePackagedStacks.returnEssentia(operation, evidence.getCompound(ESSENTIA));
        if (matrix != null && NativePackagedJob.owns(matrix, operation.id())) NativePackagedJob.release(matrix);
    }

    public static boolean areaLoaded(ServerLevel level, BlockPos pos) {
        int lastX = SectionPos.blockToSectionCoord(pos.getX() + 8);
        int lastZ = SectionPos.blockToSectionCoord(pos.getZ() + 8);
        for (int x = SectionPos.blockToSectionCoord(pos.getX() - 8); x <= lastX; x++) {
            for (int z = SectionPos.blockToSectionCoord(pos.getZ() - 8); z <= lastZ; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    public static boolean drainPackagedEssentia(ServerLevel level, UUID operation, Holder<IAspect> aspect) {
        var journal = PackagedRecoveryJournal.get(level);
        var evidence = journal.read(operation);
        var balance = evidence.getCompound(ESSENTIA);
        var id = aspect.unwrapKey().orElseThrow().location().toString();
        int available = balance.getInt(id);
        if (available <= 0) return false;
        if (available == 1) balance.remove(id);
        else balance.putInt(id, available - 1);
        journal.write(operation, evidence);
        return true;
    }

    private static boolean emptyPedestal(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BlockEntityPedestal pedestal && pedestal.getItem().isEmpty();
    }

    private static @Nullable InfusionInput match(ServerLevel level, InfusionJobRecipe recipe, KeyCounter items,
                                                 @Nullable IPatternDetails pattern) {
        long total = 0;
        for (var entry : items) total += entry.getLongValue();
        if (total < 2) return null;
        for (var selected : items) {
            var catalyst = ((AEItemKey) selected.getKey()).toStack();
            var roles = recipe instanceof InfusionRunicAugmentRecipe runic ? runic.scaledComponents(catalyst) : recipe.components();
            if (roles.size() != total - 1) continue;
            var components = new ObjectArrayList<ItemStack>(roles.size());
            for (var entry : items) {
                int count = (int) (entry.getLongValue() - (selected.getKey().equals(entry.getKey()) ? 1 : 0));
                var component = ((AEItemKey) entry.getKey()).toStack();
                for (int i = 0; i < count; i++) components.add(component);
            }
            var input = new InfusionInput(catalyst, components);
            if (recipe.matches(input, level) && (pattern == null || matchesResult(level, recipe, input, pattern))) return input;
        }
        return null;
    }

    private static boolean affordableInputs(ServerLevel level, InfusionJobRecipe recipe, InfusionInput input, KeyCounter essentia) {
        var cost = recipe.jobEssentia(input);
        for (var entry : essentia) {
            var aspect = Aspects.resolve(level, ThaumaturgeEssentiaKeys.aspectOf(entry.getKey()));
            if (aspect == null || entry.getLongValue() > cost.amountOf(aspect)) return false;
        }
        return true;
    }

    private static boolean matchesResult(ServerLevel level, InfusionJobRecipe recipe, InfusionInput input, IPatternDetails pattern) {
        if (!recipe.exactResult()) {
            var processing = pattern.getDefinition().get(AEComponents.ENCODED_PROCESSING_PATTERN);
            if (processing == null) return false;
            int first = 0;
            while (first < processing.sparseOutputs().size() && processing.sparseOutputs().get(first) == null) first++;
            if (first == processing.sparseOutputs().size() || EncodedPatternMatching.outputMode(pattern.getDefinition(), first) == ProcessingMatchMode.EXACT) return false;
        }
        var product = result(level, recipe, input);
        return PackagedOutputMatching.matchesWithAdditionalReturns(pattern, product, product.getCount(), returns(input));
    }

    private static ItemStack result(ServerLevel level, InfusionJobRecipe recipe, InfusionInput input) {
        var product = recipe.assemble(input, level.registryAccess());
        var catalyst = input.catalyst();
        if (catalyst.isDamageableItem() && catalyst.getDamageValue() > 0 && product.isDamageableItem() && product.getDamageValue() == 0) {
            float wear = (float) catalyst.getDamageValue() / catalyst.getMaxDamage();
            product.setDamageValue((int) (product.getMaxDamage() * wear));
        }
        return product;
    }

    private static KeyCounter returns(InfusionInput input) {
        return PackagedPatternEncoding.returnedItems(input.components().stream().map(ItemStack::getCraftingRemainingItem).toList(), 1);
    }
}
