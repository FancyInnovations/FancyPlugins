### Changes

- Added support for Minecraft 26.4.1
- Dropped support for Minecraft 1.21.6 (minimum version is now 1.21.7)
- Added permissions to bypass interaction cooldowns globally (`fancynpcs.bypass.cooldown`) and per NPC (`fancynpcs.bypass.cooldown.<npcName>`)
- Added configurable NPC spawn delay on player join (`spawn_delay_on_join`, defaults to 40 ticks, set to 0 to disable)
- Added an experimental Lamp-based command system, enabled via the `use-lamp-commands` feature flag in `featureFlags.yml`
- Added the `type` attribute to Mooshroom NPCs to select their red or brown variant
- Added the `pose` attribute to Camel Husk NPCs

### Bug fixes

- Fixed `IllegalArgumentException` in `execute_random_action` when there are no following actions to choose from
- Fixed legacy formatting in NPC scoreboard team names and player profile creation
- Fixed camel NPCs displaying their previous pose after changing it
- Fixed the horse pose attribute incorrectly triggering the rearing animation
- Fixed cached skin data overwriting NPC skin placeholder identifiers
- Fixed commands and attributes behaving incorrectly on servers using certain locales
- Fixed NPC animation packets on Minecraft 26.3 and 26.4.1
- Fixed version checking via FancySpaces
- Fixed file handle leaks when reading skin and UUID caches

### Performance improvements

- Reduced memory allocations by caching plugin references
- Optimized packet sending and bundling
- Optimized NPC lookup by ID
- Optimized NPC data loading and saving

### API and internal changes

- Added `FancyNpcsConfig#getSpawnDelayOnJoin()`
- Added `Npc#hasInteractionCooldownBypass(Player)`
