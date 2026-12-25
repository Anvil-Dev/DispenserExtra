# DispenserExtra

Carpet Extra & Carpet TIS Addition dispenser/dropper automation and Carpet AMS Addition block chunkloaders for **Minecraft 26.4.1 / NeoForge** via **RollingGate**.

为 **RollingGate (MC 26.4.1 / NeoForge)** 移植的 Carpet Extra / TIS 发射器与投掷器自动化规则，以及 AMS 方块区块加载器。

## Features / 功能特性

All rules are managed via `/rg` (`@RGServerRules("dispenser_extra")`) and default to `false` (vanilla behavior preserved).

### Dispenser & Dropper Automation (16 Rules)
- `dispenserPlacesBlocks` — Place block items in front of dispensers.
- `dispensersTillSoil` — Hoes till dirt, grass, and coarse dirt.
- `dispensersFeedAnimals` — Feed breeding items to adult animals in front.
- `dispensersMilkAnimals` — Buckets milk cows, mooshrooms, and goats.
- `dispensersCarvePumpkins` — Shears carve pumpkins.
- `dispensersStripBlocks` — Axes strip logs/wood/bamboo and scrape/unwax copper.
- `dispensersUseCauldrons` — Fill and empty cauldrons with buckets and bottles.
- `dispensersPotPlants` — Plant flowers and saplings into empty flower pots.
- `dispensersFillMinecarts` — Upgrade empty minecarts with chests, furnaces, hoppers, or TNT.
- `dispensersToggleThings` — Sticks toggle levers, buttons, doors, trapdoors, fence gates, repeaters, comparators, note blocks, and daylight detectors.
- `dispensersPlaceBoatsOnIce` — Place boats directly onto ice blocks.
- `fallingBlockDispensers` — Dispense gravity blocks as `FallingBlockEntity`.
- `dispensersFireDragonBreath` — Create dragon breath area effect clouds from Dragon's Breath.
- `autoCraftingDropper` — Dropper facing a crafting table crafts 3x3 recipes from its 9 slots.
- `dispenserNoItemCost` / `dropperNoItemCost` — Creative-friendly zero-cost dispensing/dropping.

### Block Chunkloaders (6 Rules, 0 Mixins via NeoForge `TicketController`)
- `noteBlockChunkLoader` — Note block with bone block or wither skeleton skull above/below.
- `pistonHeadChunkLoader` — Extending piston head.
- `bellBlockChunkLoader` — Ringing bell (player, projectile, or redstone).
- `flowerPotChunkLoading` — Persistent chunk loading via potted wither rose.
- `chunkLoaderTime` — Duration in ticks (`1–72000`, default `300`).
- `chunkLoaderRadius` — Chunk radius (`0–4`, default `1` = 3x3 chunks).

## Architecture
- **Only 1 Mixin** (`DispenserBlockMixin`) — hooks into Minecraft 26.4.1's `DispenseBehavior` chain (`getDispenseMethods` / `dispenseFrom`) while preserving all vanilla behaviors.
- **0 Mixins** for all 4 block chunkloaders (built purely on NeoForge `TicketController`, `NoteBlockEvent.Play`, `PistonEvent.Post`, `PlayerInteractEvent`, `ProjectileImpactEvent`, `BlockEvent`, and `ServerTickEvent`).
