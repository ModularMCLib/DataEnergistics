package com.fish_dan_.data_energistics.integration.viewer.jei.transfer;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.terminal.TerminalOverlayClient;
import com.fish_dan_.data_energistics.client.terminal.encoding.TerminalViewerRecipeTransfer;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedRecipeCatalog;
import com.fish_dan_.data_energistics.core.mixins.normal.mezz.jei.library.transfer.BasicRecipeTransferHandlerAccessor;

import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AEProcessingPattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.common.transfer.RecipeTransferContext;
import mezz.jei.common.transfer.RecipeTransferErrorInternal;
import mezz.jei.common.transfer.RecipeTransferLifecycleManager;
import mezz.jei.library.transfer.RecipeTransferErrorMissingSlots;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** The original JEI handler owns every machine slot. Only its explicit missing-items result permits ME supply. */
@NullMarked
public final class TerminalJeiHandlerSupply {

    private static final ReferenceOpenHashSet<Class<?>> REPORTED_PREVIEWS = new ReferenceOpenHashSet<>();

    private TerminalJeiHandlerSupply() {}

    public static boolean supports(AbstractContainerMenu menu, Object recipe, IRecipeTransferHandler<?, ?> handler) {
        if (handler instanceof BasicRecipeTransferHandlerAccessor<?, ?> || !(recipe instanceof RecipeHolder<?> holder) ||
                TerminalOverlayClient.recipeMachinePosition(menu) == null)
            return false;
        var type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType());
        return type != null && PackagedRecipeCatalog.supportsType(type);
    }

    /** Preserve the handler's refusal. Only an explicit shortage can request a deferred transfer. */
    public static <C extends AbstractContainerMenu, R> Optional<IRecipeTransferError> transfer(
                                                                                               AbstractContainerScreen<C> screen, R recipe, IRecipeSlotsView slots, IRecipeTransferHandler<C, R> handler,
                                                                                               RecipeTransferLifecycleManager lifecycle, boolean maxTransfer, boolean submit) {
        var player = Minecraft.getInstance().player;
        var context = new RecipeTransferContext<>(lifecycle.getNextTransferId(), recipe, handler.getRecipeType(), screen, slots, player, maxTransfer, lifecycle);
        var preview = invoke(handler, context, lifecycle, false);
        if (preview == null || preview.getType().allowsTransfer)
            return Optional.ofNullable(submit ? invoke(handler, context, lifecycle, true) : preview);
        if (!(preview instanceof RecipeTransferErrorMissingSlots)) return Optional.of(preview);
        var inputs = inputs(screen.getMenu(), slots);
        if (inputs == null) return Optional.of(preview);
        if (submit) {
            var entries = new ListTag();
            for (var input : inputs) entries.add(GenericStack.writeTag(player.registryAccess(), input));
            var data = new CompoundTag();
            data.putString("recipe", ((RecipeHolder<?>) recipe).id().toString());
            data.put("handler_inputs", entries);
            TerminalOverlayClient.supplyRecipe(screen.getMenu(), data, () -> {
                var result = invoke(handler, context, lifecycle, true);
                if (result != null && !result.getType().allowsTransfer)
                    player.displayClientMessage(Component.translatable("gui.data_energistics.player_terminal.message.handler_rejected"), true);
            });
        }
        return Optional.empty();
    }

    private static <C extends AbstractContainerMenu, R> @Nullable IRecipeTransferError invoke(
                                                                                              IRecipeTransferHandler<C, R> handler, RecipeTransferContext<R, C> context, RecipeTransferLifecycleManager lifecycle, boolean submit) {
        try {
            if (submit) lifecycle.beforeRecipeTransfer(context);
            return handler.transferRecipe(context, submit);
        } catch (RuntimeException failure) {
            // The viewer asks for a preview every frame. Repeated failures of the same handler must not flood the log.
            if (submit || REPORTED_PREVIEWS.add(handler.getClass()))
                Data_Energistics.LOGGER.error("Viewer handler {} failed for {} in menu {}", handler.getClass(), context.getRecipeType(), context.getContainer().containerId, failure);
            return RecipeTransferErrorInternal.INSTANCE;
        }
    }

    private static @Nullable ObjectList<GenericStack> inputs(AbstractContainerMenu menu, IRecipeSlotsView slots) {
        var entries = new ObjectArrayList<GenericStack>();
        for (var slot : slots.getSlotViews(RecipeIngredientRole.INPUT)) {
            if (slot.isEmpty()) continue;
            var alternatives = new ObjectArrayList<GenericStack>();
            for (var ingredient : slot.getAllIngredients().toList()) {
                if (!(ingredient.getIngredient() instanceof ItemStack stack)) return null;
                var input = GenericStack.fromItemStack(stack);
                if (input != null) alternatives.add(input);
            }
            var selected = TerminalViewerRecipeTransfer.choose(menu, alternatives, -1);
            if (selected == null) return null;
            entries.add(selected);
        }
        return entries.isEmpty() || entries.size() > AEProcessingPattern.MAX_INPUT_SLOTS ? null : entries;
    }
}
