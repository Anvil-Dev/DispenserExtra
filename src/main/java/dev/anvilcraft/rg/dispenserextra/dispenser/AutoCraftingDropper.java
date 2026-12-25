package dev.anvilcraft.rg.dispenserextra.dispenser;

import dev.anvilcraft.rg.dispenserextra.DispenserExtraServerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.dispenser.DropItemDispenseBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Carpet Extra auto-crafting dropper: when a Dropper faces a Crafting Table and
 * {@code autoCraftingDropper} is enabled, its 9 slots act as a 3x3 crafting grid.
 */
public final class AutoCraftingDropper {
    private AutoCraftingDropper() {
    }

    /**
     * Attempts to auto-craft from the dropper at {@code pos}.
     *
     * @return {@code true} if the dropper faced a crafting table and handled the dispense event.
     */
    public static boolean tryAutoCraft(
        @NotNull ServerLevel level,
        @NotNull BlockState state,
        @NotNull BlockPos pos
    ) {
        Direction facing = state.getValue(DispenserBlock.FACING);
        BlockPos tablePos = pos.relative(facing);
        if (!level.getBlockState(tablePos).is(Blocks.CRAFTING_TABLE)) {
            return false;
        }
        Optional<DropperBlockEntity> optEntity = level.getBlockEntity(pos, BlockEntityTypes.DROPPER);
        if (optEntity.isEmpty()) {
            return false;
        }
        DropperBlockEntity dropper = optEntity.get();

        List<ItemStack> grid = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            grid.add(dropper.getItem(i));
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        Optional<RecipeHolder<CraftingRecipe>> match = level.recipeAccess()
            .getRecipeFor(RecipeType.CRAFTING, input, level);
        if (match.isEmpty()) {
            level.levelEvent(1001, pos, 0);
            return true;
        }

        CraftingRecipe recipe = match.get().value();
        ItemStack result = recipe.assemble(input);
        if (result.isEmpty()) {
            level.levelEvent(1001, pos, 0);
            return true;
        }

        NonNullList<ItemStack> remainders = recipe.getRemainingItems(input);
        if (!DispenserExtraServerRules.dropperNoItemCost) {
            for (int i = 0; i < 9; i++) {
                ItemStack slotStack = dropper.getItem(i);
                ItemStack rem = i < remainders.size() ? remainders.get(i) : ItemStack.EMPTY;
                if (!slotStack.isEmpty()) {
                    slotStack.shrink(1);
                    if (slotStack.isEmpty()) {
                        dropper.setItem(i, rem.copy());
                    } else if (!rem.isEmpty()) {
                        if (!dropper.insertItem(rem.copy()).isEmpty()) {
                            outputItem(level, tablePos, facing, rem.copy());
                        }
                    }
                }
            }
            dropper.setChanged();
        }

        outputItem(level, tablePos, facing, result);
        level.levelEvent(1000, pos, 0);
        level.levelEvent(2000, tablePos, facing.get3DDataValue());
        return true;
    }

    private static void outputItem(ServerLevel level, BlockPos tablePos, Direction facing, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        BlockPos outPos = tablePos.relative(facing);
        Container targetContainer = HopperBlockEntity.getContainerAt(level, outPos);
        ItemStack remaining = stack;
        if (targetContainer != null) {
            remaining = HopperBlockEntity.addItem(null, targetContainer, stack, facing.getOpposite());
        }
        if (!remaining.isEmpty()) {
            Vec3 spawnPos = Vec3.atCenterOf(tablePos).add(
                facing.getStepX() * 0.7,
                facing.getStepY() * 0.7,
                facing.getStepZ() * 0.7
            );
            DropItemDispenseBehavior.spawnItem(level, remaining, 6, facing, spawnPos);
        }
    }
}
