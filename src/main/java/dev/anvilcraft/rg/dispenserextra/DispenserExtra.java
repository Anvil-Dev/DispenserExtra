package dev.anvilcraft.rg.dispenserextra;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.rg.dispenserextra.chunkloader.ChunkLoaderManager;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

@Mod(DispenserExtra.MODID)
public class DispenserExtra {
    public static final String MODID = "dispenser_extra";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DispenserExtra(@NotNull IEventBus modEventBus, @SuppressWarnings("unused") @NotNull ModContainer modContainer) {
        modEventBus.addListener(ChunkLoaderManager::onRegisterTicketControllers);
        ChunkLoaderManager.registerEvents(NeoForge.EVENT_BUS);
    }

    public static @NotNull Identifier id(@NotNull String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
