package dev.anvilcraft.rg.dispenserextra.chunkloader;

import dev.anvilcraft.rg.dispenserextra.DispenserExtra;
import dev.anvilcraft.rg.dispenserextra.DispenserExtraServerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.NoteBlockEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure-NeoForge implementation of AMS block chunkloaders (NoteBlock, Piston, Bell)
 * and Carpet Extra Flower Pot chunk loading using {@link TicketController}.
 */
public final class ChunkLoaderManager {
    private record TimedEntry(int radius, long expireTick) {
    }

    private static final Map<ResourceKey<Level>, Map<BlockPos, TimedEntry>> TIMED_LOADERS = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> PERSISTENT_POTS = new ConcurrentHashMap<>();

    public static final TicketController TICKET_CONTROLLER = new TicketController(
        DispenserExtra.id("block_chunkloader"),
        (level, ticketHelper) -> {
            // Validate strictly by block state rather than the rule flag, since world rules may not
            // have loaded yet when chunks/tickets are validated during world startup.
            for (BlockPos pos : ticketHelper.getBlockTickets().keySet()) {
                if (!level.getBlockState(pos).is(Blocks.POTTED_WITHER_ROSE)) {
                    ticketHelper.removeAllTickets(pos);
                } else {
                    PERSISTENT_POTS
                        .computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>())
                        .put(pos.immutable(), DispenserExtraServerRules.chunkLoaderRadius);
                }
            }
        }
    );

    private ChunkLoaderManager() {
    }

    public static void onRegisterTicketControllers(@NotNull RegisterTicketControllersEvent event) {
        event.register(TICKET_CONTROLLER);
    }

    public static void registerEvents(@NotNull IEventBus eventBus) {
        eventBus.addListener(ChunkLoaderManager::onNoteBlockPlay);
        eventBus.addListener(ChunkLoaderManager::onPistonPost);
        eventBus.addListener(ChunkLoaderManager::onRightClickBlock);
        eventBus.addListener(ChunkLoaderManager::onProjectileImpact);
        eventBus.addListener(ChunkLoaderManager::onNeighborNotify);
        eventBus.addListener(ChunkLoaderManager::onBlockPlace);
        eventBus.addListener(ChunkLoaderManager::onBlockBreak);
        eventBus.addListener(ChunkLoaderManager::onServerTickPost);
        eventBus.addListener(ChunkLoaderManager::onServerStopped);
    }

    // ==================== Chunkloader Triggers ====================

    private static void onNoteBlockPlay(@NotNull NoteBlockEvent.Play event) {
        if (!DispenserExtraServerRules.noteBlockChunkLoader) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState above = level.getBlockState(pos.above());
        BlockState below = level.getBlockState(pos.below());
        if (isNoteBlockTriggerBlock(above) || isNoteBlockTriggerBlock(below)) {
            activateTimedLoader(level, pos);
        }
    }

    private static boolean isNoteBlockTriggerBlock(BlockState state) {
        return state.is(Blocks.BONE_BLOCK)
            || state.is(Blocks.WITHER_SKELETON_SKULL)
            || state.is(Blocks.WITHER_SKELETON_WALL_SKULL);
    }

    private static void onPistonPost(@NotNull PistonEvent.Post event) {
        if (!DispenserExtraServerRules.pistonHeadChunkLoader) {
            return;
        }
        if (event.getPistonMoveType() != PistonEvent.PistonMoveType.EXTEND) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        activateTimedLoader(level, event.getFaceOffsetPos());
    }

    private static void onRightClickBlock(@NotNull PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled()) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);

        if (DispenserExtraServerRules.bellBlockChunkLoader && state.getBlock() instanceof BellBlock && !event.getEntity().isShiftKeyDown()) {
            activateTimedLoader(level, pos);
        }
        if (DispenserExtraServerRules.flowerPotChunkLoading && !event.getEntity().isShiftKeyDown()) {
            if (state.is(Blocks.FLOWER_POT) && event.getItemStack().is(Blocks.WITHER_ROSE.asItem())) {
                activatePersistentPot(level, pos);
            }
            // Do not prematurely deactivate a potted Wither Rose here: right-clicking while sneaking,
            // holding another item, or with a canceled interaction does not remove the flower.
            // Removal is handled cleanly by onBlockBreak and the per-tick block-state check in onServerTickPost.
        }
    }

    private static void onProjectileImpact(@NotNull ProjectileImpactEvent event) {
        if (!DispenserExtraServerRules.bellBlockChunkLoader) {
            return;
        }
        if (!(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        if (event.getRayTraceResult().getType() == HitResult.Type.BLOCK) {
            BlockPos pos = ((BlockHitResult) event.getRayTraceResult()).getBlockPos();
            if (level.getBlockState(pos).getBlock() instanceof BellBlock) {
                activateTimedLoader(level, pos);
            }
        }
    }

    private static void onNeighborNotify(@NotNull BlockEvent.NeighborNotifyEvent event) {
        if (!DispenserExtraServerRules.bellBlockChunkLoader) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos origin = event.getPos();
        for (var dir : event.getNotifiedSides()) {
            BlockPos neighborPos = origin.relative(dir);
            BlockState neighborState = level.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof BellBlock && level.hasNeighborSignal(neighborPos)) {
                activateTimedLoader(level, neighborPos);
            }
        }
    }

    private static void onBlockPlace(@NotNull BlockEvent.EntityPlaceEvent event) {
        if (!DispenserExtraServerRules.flowerPotChunkLoading) {
            return;
        }
        if (event.getLevel() instanceof ServerLevel level && event.getPlacedBlock().is(Blocks.POTTED_WITHER_ROSE)) {
            activatePersistentPot(level, event.getPos());
        }
    }

    private static void onBlockBreak(@NotNull BreakBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getState().is(Blocks.POTTED_WITHER_ROSE)) {
            deactivatePersistentPot(level, event.getPos());
        }
    }

    // ==================== Ticket Lifecycle ====================

    public static void activateTimedLoader(@NotNull ServerLevel level, @NotNull BlockPos pos) {
        BlockPos anchor = pos.immutable();
        int radius = DispenserExtraServerRules.chunkLoaderRadius;
        long expireTick = level.getGameTime() + DispenserExtraServerRules.chunkLoaderTime;
        Map<BlockPos, TimedEntry> dimMap = TIMED_LOADERS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        TimedEntry prev = dimMap.put(anchor, new TimedEntry(radius, expireTick));
        if (prev != null && prev.radius() != radius) {
            setChunksForced(level, anchor, prev.radius(), false);
        }
        if (prev == null || prev.radius() != radius) {
            setChunksForced(level, anchor, radius, true);
        }
    }

    public static void activatePersistentPot(@NotNull ServerLevel level, @NotNull BlockPos pos) {
        BlockPos anchor = pos.immutable();
        int radius = DispenserExtraServerRules.chunkLoaderRadius;
        Map<BlockPos, Integer> dimMap = PERSISTENT_POTS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        Integer prev = dimMap.put(anchor, radius);
        if (prev != null && prev != radius) {
            setChunksForced(level, anchor, prev, false);
        }
        if (prev == null || prev != radius) {
            setChunksForced(level, anchor, radius, true);
        }
    }

    private static void deactivatePersistentPot(@NotNull ServerLevel level, @NotNull BlockPos pos) {
        Map<BlockPos, Integer> dimMap = PERSISTENT_POTS.get(level.dimension());
        if (dimMap == null) {
            return;
        }
        Integer prev = dimMap.remove(pos.immutable());
        if (prev != null) {
            setChunksForced(level, pos, prev, false);
        }
    }

    private static void onServerTickPost(@NotNull ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();

        for (Map.Entry<ResourceKey<Level>, Map<BlockPos, TimedEntry>> dimEntry : TIMED_LOADERS.entrySet()) {
            ServerLevel level = server.getLevel(dimEntry.getKey());
            if (level == null) {
                continue;
            }
            long now = level.getGameTime();
            Iterator<Map.Entry<BlockPos, TimedEntry>> it = dimEntry.getValue().entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<BlockPos, TimedEntry> entry = it.next();
                if (now >= entry.getValue().expireTick()) {
                    setChunksForced(level, entry.getKey(), entry.getValue().radius(), false);
                    it.remove();
                }
            }
        }

        if (!PERSISTENT_POTS.isEmpty()) {
            for (Map.Entry<ResourceKey<Level>, Map<BlockPos, Integer>> dimEntry : PERSISTENT_POTS.entrySet()) {
                ServerLevel level = server.getLevel(dimEntry.getKey());
                if (level == null) {
                    continue;
                }
                Iterator<Map.Entry<BlockPos, Integer>> it = dimEntry.getValue().entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<BlockPos, Integer> entry = it.next();
                    BlockPos anchor = entry.getKey();
                    if (!DispenserExtraServerRules.flowerPotChunkLoading
                        || !level.getBlockState(anchor).is(Blocks.POTTED_WITHER_ROSE)) {
                        setChunksForced(level, anchor, entry.getValue(), false);
                        it.remove();
                    }
                }
            }
        }
    }

    private static void onServerStopped(@NotNull ServerStoppedEvent event) {
        TIMED_LOADERS.clear();
        PERSISTENT_POTS.clear();
    }

    private static void setChunksForced(ServerLevel level, BlockPos anchor, int radius, boolean add) {
        int centerX = anchor.getX() >> 4;
        int centerZ = anchor.getZ() >> 4;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                TICKET_CONTROLLER.forceChunk(level, anchor, centerX + dx, centerZ + dz, add, true);
            }
        }
    }
}
