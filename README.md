# StackFlow

StackFlow is a client-side Forge mod for Minecraft 1.20.1 focused on faster chest and shulker inventory management through search, practical grouped sorting, quick-moving tools, and lightweight in-container controls.

Current release: `1.0.0-beta.3+mc1.20.1`

- CurseForge: [StackFlow on CurseForge](https://www.curseforge.com/minecraft/mc-mods/stackflow)
- GitHub: [StackFlow source repository](https://github.com/SeanCedric/StackFlow)

## Attribution

- StackFlow is developed by Blue Lobster / SeanCedric.
- Official CurseForge page: [https://www.curseforge.com/minecraft/mc-mods/stackflow](https://www.curseforge.com/minecraft/mc-mods/stackflow)
- Official source repository: [https://github.com/SeanCedric/StackFlow](https://github.com/SeanCedric/StackFlow)
- The project is licensed under the MIT License.
- Forks, ports, redistributions, and modified versions are allowed under the MIT License, but they must keep the original copyright notice and MIT license text.
- Forks or redistributions should clearly state what changed compared to the original project.

## Branding and assets

The StackFlow name, logo, CurseForge page text, screenshots, and Blue Lobster / SeanCedric branding are not automatically granted for reuse unless they are explicitly included in this repository under the MIT License.

## Highlights

- Search bar for chests, large chests, and shulker boxes
- `GROUP` mode based on the StackFlow classification database
- `A/Z` mode for simple alphabetical sorting
- quick-moving matching items to your inventory
- configurable chest-only hotkeys for sorting, mode cycling, moving search matches, and moving matching items
- lightweight in-container controls for sorting and quick chest cleanup
- inventory slot locking to protect items from dump actions
- grouped sorting tuned around practical material families such as wood, stone, deepslate, bamboo, copper, quartz, sandstone, and nether building blocks
- stronger enchanted variants sort above weaker or non-enchanted versions

## Controls

- `F`, `Ctrl+F`, or `Cmd+F` to focus search instantly
- `Esc` to leave the search bar without closing the container
- `Enter` to quick-move matching items to your inventory
- `*` in search to catch all chest items at once
- `S` to sort
- `C` to cycle sort mode
- `D` to dump matching items from your main inventory into the chest
- `Shift+D` to dump matching items including the hotbar
- `Ctrl+click` or `Cmd+click` on a slot to move all of the same hovered item
- `Dump` button to move matching items from your main inventory into the chest with a hover preview first
- `Alt+click` on a chest or player inventory slot to toggle slot locking

## Sorting Notes

- StackFlow uses `vanilla-items-classified.json` as the canonical item database for grouped sorting.
- Grouped sorting is built around survival-logical material families instead of simple global shape buckets.
- Some wearable utility items are treated more like gear, including elytra, carved pumpkins, and mob heads.

## Sorting Model

Primary grouped sorting order:
- `tab`
- `family`
- `sortPriority`
- `name`

Fallback:
- `sortKey`

Classification principles:
- Keep the number of tabs low
- Prefer nuance through `family` and `tags`
- Preserve existing classifications unless there is a clear functional reason to change them
- Classify new vanilla or modded items in the same style as the existing database

## Runtime Files

After starting the client, StackFlow uses these files in `config/stackflow/`:

- `vanilla-items.generated.json`
- `item-sort-rules.json`
- `vanilla-items-classified.json`

Important:
- `vanilla-items-classified.json` is the current source of truth for grouped sorting
- a default bundled version is included in the mod resources
- if the file does not exist in `config/stackflow/`, StackFlow creates it on first launch
- when the bundled classification changes, StackFlow now syncs the updated version into the local config copy

## Beta Notes

- Client-side only
- Current supported target: Minecraft Forge for `1.20.1`
- This beta is focused on grouped sorting quality, chest-side move behavior, inventory protection, and search polish

## Tester Checklist

Useful things to test:
- search in single chests, large chests, and shulker boxes
- `F` to focus search
- `Ctrl+F` / `Cmd+F`
- `Esc` behavior while the search bar is focused
- `Enter` quick-move for search results
- `*` catch-all search behavior
- `S`, `C`, `D`, and `Shift+D` hotkeys while a chest is open
- `Ctrl+click` / `Cmd+click` move-all-of-same-item behavior
- difference between `GROUP` and `A/Z`
- search matching by item name, item id/mod id, and classification metadata
- search outlines and dimming in chest slots only
- `Dump` hover preview showing which main-inventory items will move into the chest
- `Shift+Dump` / `Shift+D` including the hotbar
- `Alt+click` slot locking in both the chest and player inventory
- locked slots being respected by sort and dump actions
- hover tooltips for `Sort`, `Dump`, and sort mode buttons
- whether items stay grouped logically according to `vanilla-items-classified.json`
- whether block-shaped sorting feels natural for wood, polished stone variants, quartz, sandstone, deepslate, bamboo, copper, end stone, and nether brick families
- whether wearable utility items feel sensible near armor-adjacent gear
- whether enchanted variants feel correctly prioritized over weaker or non-enchanted versions

## Next Steps

Current likely follow-up work:
- public beta feedback and bugfixes
- CurseForge page polish such as logo, screenshots, and release copy
- a later `1.20.2-1.20.4` compatibility pass after the `1.20.1` beta settles

## Beta Status

StackFlow is currently in beta. The core workflow is in place, and the current test updates are mainly focused on refining grouped sorting quality, in-container polish, inventory protection, and practical survival storage expectations.

## Development

Requirements:
- Java 17
- Minecraft Forge 1.20.1

Useful commands:
- `./gradlew build`
- `./gradlew runClient`

## Team

Blue Lobster
