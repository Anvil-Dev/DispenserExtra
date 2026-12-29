package dev.anvilcraft.rg.dispenserextra.dispenser;

import com.mojang.serialization.MapCodec;
import dev.anvilcraft.rg.dispenserextra.DispenserExtraServerRules;
import dev.anvilcraft.rg.dispenserextra.chunkloader.ChunkLoaderManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DropItemDispenseBehavior;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Modular dispenser behaviors for DispenserExtra, plugged into Minecraft 26.4.1's
 * {@link DispenseBehavior} chain so vanilla behaviors are preserved whenever rules
 * are disabled or do not apply to the target in front of the dispenser.
 */
public final class ExtraDispenseBehaviors {
    private ExtraDispenseBehaviors() {
    }

    private static final DispenseBehavior TILL_SOIL = simple(ExtraDispenseBehaviors::tryTillSoil);
    private static final DispenseBehavior FEED_ANIMALS = simple(ExtraDispenseBehaviors::tryFeedAnimals);
    private static final DispenseBehavior MILK_ANIMALS = simple(ExtraDispenseBehaviors::tryMilkAnimals);
    private static final DispenseBehavior CARVE_PUMPKINS = simple(ExtraDispenseBehaviors::tryCarvePumpkin);
    private static final DispenseBehavior STRIP_BLOCKS = simple(ExtraDispenseBehaviors::tryStripBlock);
    private static final DispenseBehavior USE_CAULDRONS = simple(ExtraDispenseBehaviors::tryUseCauldron);
    private static final DispenseBehavior POT_PLANTS = simple(ExtraDispenseBehaviors::tryPotPlant);
    private static final DispenseBehavior FILL_MINECARTS = simple(ExtraDispenseBehaviors::tryFillMinecart);
    private static final DispenseBehavior TOGGLE_THINGS = simple(ExtraDispenseBehaviors::tryToggleThing);
    private static final DispenseBehavior PLACE_BOAT_ON_ICE = simple(ExtraDispenseBehaviors::tryPlaceBoatOnIce);
    private static final DispenseBehavior FALLING_BLOCK = simple(ExtraDispenseBehaviors::tryDispenseFallingBlock);
    private static final DispenseBehavior FIRE_DRAGON_BREATH = simple(ExtraDispenseBehaviors::tryFireDragonBreath);
    private static final DispenseBehavior PLACE_BLOCKS = simple(ExtraDispenseBehaviors::tryPlaceBlock);

    /**
     * Augments the vanilla dispenser behavior list with currently enabled extra behaviors.
     * Returns the original list untouched when no extra rules apply to {@code stack}.
     */
    public static @NotNull List<DispenseBehavior> augment(
        @NotNull ServerLevel level,
        @NotNull ItemStack stack,
        @NotNull List<DispenseBehavior> vanilla
    ) {
        if (stack.isEmpty()) {
            return vanilla;
        }
        List<DispenseBehavior> prefix = null;
        List<DispenseBehavior> beforeDrop = null;

        if (DispenserExtraServerRules.dispensersTillSoil && stack.is(ItemTags.HOES)) {
            prefix = append(prefix, TILL_SOIL);
        }
        if (DispenserExtraServerRules.dispensersStripBlocks && stack.is(ItemTags.AXES)) {
            prefix = append(prefix, STRIP_BLOCKS);
        }
        if (DispenserExtraServerRules.dispensersCarvePumpkins && (stack.is(Items.SHEARS) || stack.is(Tags.Items.TOOLS_SHEAR))) {
            prefix = append(prefix, CARVE_PUMPKINS);
        }
        if (DispenserExtraServerRules.dispensersMilkAnimals && stack.is(Items.BUCKET)) {
            prefix = append(prefix, MILK_ANIMALS);
        }
        if (DispenserExtraServerRules.dispensersUseCauldrons) {
            prefix = append(prefix, USE_CAULDRONS);
        }
        if (DispenserExtraServerRules.dispensersPotPlants && stack.getItem() instanceof BlockItem) {
            prefix = append(prefix, POT_PLANTS);
        }
        if (DispenserExtraServerRules.dispensersFillMinecarts && getMinecartUpgradeType(stack.getItem()) != null) {
            prefix = append(prefix, FILL_MINECARTS);
        }
        if (DispenserExtraServerRules.dispensersToggleThings && stack.is(Items.STICK)) {
            prefix = append(prefix, TOGGLE_THINGS);
        }
        if (DispenserExtraServerRules.dispensersPlaceBoatsOnIce && stack.getItem() instanceof BoatItem) {
            prefix = append(prefix, PLACE_BOAT_ON_ICE);
        }
        if (DispenserExtraServerRules.fallingBlockDispensers
            && stack.getItem() instanceof BlockItem blockItem
            && blockItem.getBlock() instanceof FallingBlock) {
            prefix = append(prefix, FALLING_BLOCK);
        }
        if (DispenserExtraServerRules.dispensersFireDragonBreath && stack.is(Items.DRAGON_BREATH)) {
            prefix = append(prefix, FIRE_DRAGON_BREATH);
        }
        if (DispenserExtraServerRules.dispensersFeedAnimals) {
            beforeDrop = append(beforeDrop, FEED_ANIMALS);
        }
        if (DispenserExtraServerRules.dispenserPlacesBlocks && stack.getItem() instanceof BlockItem) {
            beforeDrop = append(beforeDrop, PLACE_BLOCKS);
        }

        if (prefix == null && beforeDrop == null) {
            return vanilla;
        }

        List<DispenseBehavior> combined = new ArrayList<>(
            vanilla.size() + (prefix != null ? prefix.size() : 0) + (beforeDrop != null ? beforeDrop.size() : 0)
        );
        if (prefix != null) {
            combined.addAll(prefix);
        }
        boolean insertedBeforeDrop = false;
        for (DispenseBehavior behavior : vanilla) {
            if (!insertedBeforeDrop && beforeDrop != null && behavior instanceof DropItemDispenseBehavior) {
                combined.addAll(beforeDrop);
                insertedBeforeDrop = true;
            }
            combined.add(behavior);
        }
        if (!insertedBeforeDrop && beforeDrop != null) {
            combined.addAll(beforeDrop);
        }
        return combined;
    }

    private static List<DispenseBehavior> append(List<DispenseBehavior> list, DispenseBehavior behavior) {
        if (list == null) {
            list = new ArrayList<>(2);
        }
        list.add(behavior);
        return list;
    }

    // ==================== Individual Behavior Implementations ====================

    private static DispenseBehavior.DispenseResult tryPlaceBlock(BlockSource source, ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return DispenseBehavior.DispenseResult.failure();
        }
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        DirectionalPlaceContext context = new DirectionalPlaceContext(
            source.level(), targetPos, facing, stack, facing.getOpposite()
        );
        InteractionResult result = blockItem.place(context);
        return result.consumesAction()
            ? DispenseBehavior.DispenseResult.success(stack)
            : DispenseBehavior.DispenseResult.failure();
    }

    private static DispenseBehavior.DispenseResult tryTillSoil(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos frontPos = source.pos().relative(facing);
        BlockPos[] candidates = new BlockPos[]{frontPos, frontPos.below()};
        for (BlockPos pos : candidates) {
            if (tryUseToolOnBlock(level, pos, Direction.UP, stack)) {
                return DispenseBehavior.DispenseResult.success(stack);
            }
        }
        return DispenseBehavior.DispenseResult.failure();
    }

    private static DispenseBehavior.DispenseResult tryStripBlock(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        if (tryUseToolOnBlock(level, targetPos, facing.getOpposite(), stack)) {
            return DispenseBehavior.DispenseResult.success(stack);
        }
        return DispenseBehavior.DispenseResult.failure();
    }

    private static boolean tryUseToolOnBlock(ServerLevel level, BlockPos targetPos, Direction clickFace, ItemStack stack) {
        if (level.getBlockState(targetPos).isAir()) {
            return false;
        }
        FakePlayer fakePlayer = FakePlayerFactory.getMinecraft(level);
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(targetPos), clickFace, targetPos, false);
        InteractionResult result = stack.useOn(new UseOnContext(level, fakePlayer, InteractionHand.MAIN_HAND, stack, hit));
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return result.consumesAction();
    }

    private static DispenseBehavior.DispenseResult tryFeedAnimals(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        List<Animal> animals = level.getEntitiesOfClass(
            Animal.class,
            new AABB(targetPos),
            animal -> animal.isAlive() && animal.getAge() == 0 && animal.canFallInLove() && animal.isFood(stack)
        );
        if (animals.isEmpty()) {
            return DispenseBehavior.DispenseResult.failure();
        }
        Animal animal = animals.getFirst();
        animal.setInLove(null);
        stack.shrink(1);
        return DispenseBehavior.DispenseResult.success(stack);
    }

    private static DispenseBehavior.DispenseResult tryMilkAnimals(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        AABB box = new AABB(targetPos);

        List<AbstractCow> cows = level.getEntitiesOfClass(AbstractCow.class, box, c -> c.isAlive() && !c.isBaby());
        if (!cows.isEmpty()) {
            level.playSound(null, targetPos, SoundEvents.COW_MILK, SoundSource.NEUTRAL, 1.0F, 1.0F);
            return DispenseBehavior.consumeWithRemainder(source, stack, new ItemStack(Items.MILK_BUCKET));
        }

        List<Goat> goats = level.getEntitiesOfClass(Goat.class, box, g -> g.isAlive() && !g.isBaby());
        if (!goats.isEmpty()) {
            level.playSound(null, targetPos, SoundEvents.GOAT_MILK, SoundSource.NEUTRAL, 1.0F, 1.0F);
            return DispenseBehavior.consumeWithRemainder(source, stack, new ItemStack(Items.MILK_BUCKET));
        }
        return DispenseBehavior.DispenseResult.failure();
    }

    private static DispenseBehavior.DispenseResult tryCarvePumpkin(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        BlockState state = level.getBlockState(targetPos);
        if (!state.is(Blocks.PUMPKIN)) {
            return DispenseBehavior.DispenseResult.failure();
        }
        Direction carveFace = facing.getAxis().isHorizontal() ? facing.getOpposite() : Direction.NORTH;
        FakePlayer fakePlayer = FakePlayerFactory.getMinecraft(level);
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(targetPos), carveFace, targetPos, false);
        InteractionResult result = state.useItemOn(stack, level, fakePlayer, InteractionHand.MAIN_HAND, hit);
        ItemStack remaining = fakePlayer.getItemInHand(InteractionHand.MAIN_HAND);
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (result.consumesAction()) {
            if (DispenserExtraServerRules.flowerPotChunkLoading
                && level.getBlockState(targetPos).is(Blocks.POTTED_WITHER_ROSE)) {
                ChunkLoaderManager.activatePersistentPot(level, targetPos);
            }
            return DispenseBehavior.DispenseResult.success(remaining);
        }
        return DispenseBehavior.DispenseResult.failure();
    }

    private static DispenseBehavior.DispenseResult tryUseCauldron(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        BlockState state = level.getBlockState(targetPos);
        if (!(state.getBlock() instanceof AbstractCauldronBlock)) {
            return DispenseBehavior.DispenseResult.failure();
        }
        // Pass a single-item copy to the FakePlayer so cauldron interactions returning a different item
        // (e.g. water bucket -> empty bucket, glass bottle -> water bottle) integrate cleanly via consumeWithRemainder.
        ItemStack single = stack.copyWithCount(1);
        FakePlayer fakePlayer = FakePlayerFactory.getMinecraft(level);
        fakePlayer.getInventory().clearContent();
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, single);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(targetPos), facing.getOpposite(), targetPos, false);
        InteractionResult result = state.useItemOn(single, level, fakePlayer, InteractionHand.MAIN_HAND, hit);
        if (!result.consumesAction()) {
            fakePlayer.getInventory().clearContent();
            return DispenseBehavior.DispenseResult.failure();
        }
        ItemStack inHand = fakePlayer.getItemInHand(InteractionHand.MAIN_HAND).copy();
        ItemStack extra = ItemStack.EMPTY;
        for (int i = 0; i < fakePlayer.getInventory().getContainerSize(); i++) {
            ItemStack invStack = fakePlayer.getInventory().getItem(i);
            if (!invStack.isEmpty() && invStack != fakePlayer.getItemInHand(InteractionHand.MAIN_HAND)) {
                extra = invStack.copy();
                break;
            }
        }
        fakePlayer.getInventory().clearContent();
        ItemStack remainder = !inHand.isEmpty() ? inHand : extra;
        return remainder.isEmpty()
            ? DispenseBehavior.DispenseResult.success(shrinkCopy(stack))
            : DispenseBehavior.consumeWithRemainder(source, stack, remainder);
    }

    private static DispenseBehavior.DispenseResult tryPotPlant(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        BlockState state = level.getBlockState(targetPos);
        if (!(state.getBlock() instanceof FlowerPotBlock pot) || pot.getPotted() != Blocks.AIR) {
            return DispenseBehavior.DispenseResult.failure();
        }
        FakePlayer fakePlayer = FakePlayerFactory.getMinecraft(level);
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(targetPos), facing.getOpposite(), targetPos, false);
        InteractionResult result = state.useItemOn(stack, level, fakePlayer, InteractionHand.MAIN_HAND, hit);
        ItemStack remaining = fakePlayer.getItemInHand(InteractionHand.MAIN_HAND);
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (result.consumesAction()) {
            if (DispenserExtraServerRules.flowerPotChunkLoading
                && level.getBlockState(targetPos).is(Blocks.POTTED_WITHER_ROSE)) {
                ChunkLoaderManager.activatePersistentPot(level, targetPos);
            }
            return DispenseBehavior.DispenseResult.success(remaining);
        }
        return DispenseBehavior.DispenseResult.failure();
    }

    private static DispenseBehavior.DispenseResult tryFillMinecart(BlockSource source, ItemStack stack) {
        EntityType<? extends AbstractMinecart> upgradeType = getMinecartUpgradeType(stack.getItem());
        if (upgradeType == null) {
            return DispenseBehavior.DispenseResult.failure();
        }
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        List<Minecart> carts = level.getEntitiesOfClass(
            Minecart.class,
            new AABB(targetPos),
            cart -> cart.isAlive() && cart.getPassengers().isEmpty()
        );
        if (carts.isEmpty()) {
            return DispenseBehavior.DispenseResult.failure();
        }
        Minecart oldCart = carts.getFirst();
        AbstractMinecart newCart = upgradeType.create(level, EntitySpawnReason.DISPENSER);
        if (newCart == null) {
            return DispenseBehavior.DispenseResult.failure();
        }
        newCart.setInitialPos(oldCart.getX(), oldCart.getY(), oldCart.getZ());
        newCart.setDeltaMovement(oldCart.getDeltaMovement());
        newCart.setYRot(oldCart.getYRot());
        newCart.setXRot(oldCart.getXRot());
        if (oldCart.hasCustomName()) {
            newCart.setCustomName(oldCart.getCustomName());
        }
        oldCart.discard();
        level.addFreshEntity(newCart);
        stack.shrink(1);
        return DispenseBehavior.DispenseResult.success(stack);
    }

    private static EntityType<? extends AbstractMinecart> getMinecartUpgradeType(Item item) {
        if (item == Items.CHEST) return EntityTypes.CHEST_MINECART;
        if (item == Items.FURNACE) return EntityTypes.FURNACE_MINECART;
        if (item == Items.HOPPER) return EntityTypes.HOPPER_MINECART;
        if (item == Items.TNT) return EntityTypes.TNT_MINECART;
        return null;
    }

    private static DispenseBehavior.DispenseResult tryToggleThing(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        BlockState state = level.getBlockState(targetPos);
        if (!isToggleableBlock(state.getBlock())) {
            return DispenseBehavior.DispenseResult.failure();
        }
        FakePlayer fakePlayer = FakePlayerFactory.getMinecraft(level);
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(targetPos), facing.getOpposite(), targetPos, false);
        InteractionResult result = state.useWithoutItem(level, fakePlayer, hit);
        return result.consumesAction()
            ? DispenseBehavior.DispenseResult.success(stack)
            : DispenseBehavior.DispenseResult.failure();
    }

    private static boolean isToggleableBlock(Block block) {
        return block instanceof LeverBlock
            || block instanceof ButtonBlock
            || block instanceof DoorBlock
            || block instanceof TrapDoorBlock
            || block instanceof FenceGateBlock
            || block instanceof RepeaterBlock
            || block instanceof ComparatorBlock
            || block instanceof NoteBlock
            || block instanceof DaylightDetectorBlock;
    }

    private static DispenseBehavior.DispenseResult tryPlaceBoatOnIce(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        BlockState targetState = level.getBlockState(targetPos);
        BlockState belowState = level.getBlockState(targetPos.below());
        if (!targetState.isAir() || !belowState.is(BlockTags.ICE)) {
            return DispenseBehavior.DispenseResult.failure();
        }
        EntityType<?> entityType = TypedEntityData.getType(stack);
        if (entityType == null) {
            return DispenseBehavior.DispenseResult.failure();
        }
        if (!(entityType.create(level, EntitySpawnReason.DISPENSER) instanceof AbstractBoat boat)) {
            return DispenseBehavior.DispenseResult.failure();
        }
        double x = targetPos.getX() + 0.5;
        double y = targetPos.getY() + 0.0625;
        double z = targetPos.getZ() + 0.5;
        boat.setInitialPos(x, y, z);
        boat.setYRot(facing.toYRot());
        level.addFreshEntity(boat);
        stack.shrink(1);
        return DispenseBehavior.DispenseResult.success(stack);
    }

    private static DispenseBehavior.DispenseResult tryDispenseFallingBlock(BlockSource source, ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof FallingBlock block)) {
            return DispenseBehavior.DispenseResult.failure();
        }
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        if (!level.getBlockState(targetPos).canBeReplaced()) {
            return DispenseBehavior.DispenseResult.failure();
        }
        FallingBlockEntity falling = FallingBlockEntity.fall(level, targetPos, block.defaultBlockState());
        falling.setDeltaMovement(facing.getStepX() * 0.25, 0.1, facing.getStepZ() * 0.25);
        stack.shrink(1);
        return DispenseBehavior.DispenseResult.success(stack);
    }

    private static DispenseBehavior.DispenseResult tryFireDragonBreath(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        AreaEffectCloud cloud = new AreaEffectCloud(
            level,
            targetPos.getX() + 0.5,
            targetPos.getY() + 0.25,
            targetPos.getZ() + 0.5
        );
        cloud.setCustomParticle(PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F));
        cloud.setRadius(3.0F);
        cloud.setDuration(200);
        cloud.setRadiusPerTick((7.0F - cloud.getRadius()) / cloud.getDuration());
        cloud.addEffect(new MobEffectInstance(MobEffects.INSTANT_DAMAGE, 1, 1));
        level.addFreshEntity(cloud);
        level.levelEvent(2006, targetPos, -1);
        return DispenseBehavior.consumeWithRemainder(source, stack, new ItemStack(Items.GLASS_BOTTLE));
    }

    private static ItemStack shrinkCopy(ItemStack stack) {
        stack.shrink(1);
        return stack;
    }

    @FunctionalInterface
    private interface SimpleAction {
        DispenseBehavior.DispenseResult execute(BlockSource source, ItemStack stack);
    }

    private static DispenseBehavior simple(SimpleAction action) {
        return new DispenseBehavior() {
            @Override
            public @NotNull DispenseResult execute(@NotNull BlockSource source, @NotNull ItemStack stack) {
                return action.execute(source, stack);
            }

            @Override
            public @NotNull MapCodec<? extends DispenseBehavior> codec() {
                return DropItemDispenseBehavior.MAP_CODEC;
            }
        };
    }
}
