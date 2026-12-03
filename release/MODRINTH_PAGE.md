# Bonsai Orchards

Grow trees, minerals and vanilla wood in a tiny bonsai pot. Inspired by the Bonsai Trees and Sky Orchards ideas from SkyFactory 4, rebuilt for Fabric on Minecraft 26.3.

## How it works
- Craft a **Bonsai Pot** (5 bricks + 1 dirt).
- Right-click it with a soil, then a sapling. Empty hand takes the sapling out first, then the soil.
- The pot is an endless generator: nothing is consumed. Every growth cycle it rolls its drop table.
- Output goes into the container below (chests, double chests, barrels, hoppers). If it is full, the pot pauses until there is room. With no container below, items pop out above the pot.

## 16 mineral tiers
Oak, dirt, gravel, sand, clay, coal, iron, gold, redstone, lapis, diamond, emerald, netherrack, glowstone, quartz, obsidian.
Each tier has a sapling, an acorn and a resin. Craft each tier's resource from its resin and acorns, and climb the chain by crafting the next tier's sapling from the previous one.

## Vanilla trees too
Spruce, birch, jungle, acacia, dark oak, pale oak, cherry, mangrove, azalea, flowering azalea, crimson and warped fungus, and poplar all grow in the pot.

## Soils
Dirt, grass, podzol, mud, sand, gravel, clay, terracotta, nylium, soul soil and more. Rich soils speed up growth, mud boosts drop chances, and some trees only grow on certain soils.

## For pack makers
Everything is data driven. Trees, drop tables, cycle times and soils live in JSON files in `config/bonsai_orchards/`, so you can tweak or add your own. Recipes and tags are plain data files too.

## Compatibility
- Fabric Loader 0.20.1 or newer, Fabric API, Minecraft 26.3, Java 25.
- JEI is optional and adds a "Bonsai Pot" category with every tree, its soils and its drop chances.

## Credits
Designed and tested by Sallinger. Code and pixel art were created with AI assistance (Claude by Anthropic).

License: MIT
