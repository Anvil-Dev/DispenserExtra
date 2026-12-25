package dev.anvilcraft.rg.dispenserextra;

import dev.anvilcraft.rg.RollingGateCategories;
import dev.anvilcraft.rg.api.RGValidator;
import dev.anvilcraft.rg.api.Rule;
import dev.anvilcraft.rg.api.server.RGServerRules;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

@RGServerRules(value = DispenserExtra.MODID, languages = {"zh_cn", "en_us"})
public class DispenserExtraServerRules {
    public static class ChunkLoaderTimeValidator extends RGValidator.IntegerValidator {
        @Override
        public @NotNull Map.Entry<Integer, Integer> getRange() {
            return Map.entry(1, 72000);
        }
    }

    public static class ChunkLoaderRadiusValidator extends RGValidator.IntegerValidator {
        @Override
        public @NotNull Map.Entry<Integer, Integer> getRange() {
            return Map.entry(0, 4);
        }
    }

    // ==================== Dispenser & Dropper Rules ====================

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.CREATIVE},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispenserPlacesBlocks = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersTillSoil = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersFeedAnimals = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersMilkAnimals = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersCarvePumpkins = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersStripBlocks = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersUseCauldrons = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersPotPlants = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersFillMinecarts = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersToggleThings = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersPlaceBoatsOnIce = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean fallingBlockDispensers = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispensersFireDragonBreath = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean autoCraftingDropper = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.CREATIVE},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dispenserNoItemCost = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.CREATIVE},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean dropperNoItemCost = false;

    // ==================== AMS Block Chunkloader Rules ====================

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean noteBlockChunkLoader = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean pistonHeadChunkLoader = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean bellBlockChunkLoader = false;

    @Rule(
        allowed = {"true", "false"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = RGValidator.BooleanValidator.class
    )
    public static boolean flowerPotChunkLoading = false;

    @Rule(
        allowed = {"100", "200", "300", "600", "1200"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = ChunkLoaderTimeValidator.class
    )
    public static int chunkLoaderTime = 300;

    @Rule(
        allowed = {"0", "1", "2", "3"},
        categories = {DispenserExtra.MODID, RollingGateCategories.SURVIVAL},
        validator = ChunkLoaderRadiusValidator.class
    )
    public static int chunkLoaderRadius = 1;
}
