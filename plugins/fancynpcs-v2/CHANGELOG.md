### Changes

- Added 29 new NPC action types (see the list below)
- Added optional volume, pitch and category to the `play_sound` action: `play_sound <sound> [volume] [pitch] [category]`
- Added the `carried` attribute to Enderman NPCs to make them carry a block (`none` to remove it)
- Added the `pumpkin` attribute to Snow Golem NPCs to show or hide their pumpkin
- Added support for `@hand` as value for block attributes (`carried` for Enderman and `block` for Block Display NPCs)
- Values of most action types are now validated when adding or changing an action with a command
- If an action fails (e.g. because of an invalid value or an unknown console command), the remaining actions are no longer executed
- Running actions are now cancelled when the player quits or the NPC is removed

Changes to the experimental Lamp-based commands (`use-lamp-commands` feature flag):

- Commands for editing an NPC have moved to `/npc edit <npc> ...` (e.g. `/npc edit <npc> skin <skin>`). The previous syntax no longer works with these commands
- Added `/npc select <npc>` (permission: `fancynpcs.command.npc.select`). Newly created NPCs are selected automatically
- Added `.selected` and `.nearest`, which can be used in place of an NPC name
- Added `/npc edit <npc> rotation yaw <angle>` and `/npc edit <npc> rotation pitch <angle>`
- Added `/fancynpcs config reload`, `/fancynpcs storage save` and `/fancynpcs convert citizens`. The previous commands still work
- `/npc nearby` now takes the range as an argument (`/npc nearby [range]`) instead of the `--radius` flag

### New action types

- `action_bar <message>`
- `title <title> | [subtitle] | [<fade-in> <stay> <fade-out>]` (times in seconds)
- `spawn_particle <particle> [count] [npc/player] [spread] [speed]`
- `play_firework [npc/player] [color] [shape] [power]`
- `stop_sound [sound/all] [category]`
- `animate <animation> [player/all]`
- `look_at_player [player/all]`
- `set_npc_equipment <slot> <material-or-air>`
- `move_npc <world> <x> <y> <z> [yaw pitch]`
- `give_item <material> [amount]`
- `take_item <material> [amount]`
- `clear_inventory [all/storage/armor/offhand]`
- `give_experience <amount> [points/levels]`
- `heal [amount]`
- `feed [amount]`
- `damage <amount>`
- `apply_effect <effect> <seconds> [level]`
- `set_gamemode <mode>`
- `teleport_player <world> <x> <y> <z> [yaw pitch]`
- `need_placeholder <placeholder> <operator> <expected>`
- `need_experience <amount> [points/levels]`
- `need_distance <blocks>`
- `need_item_in_hand <material> [amount] [mainhand/offhand]`
- `need_sneaking [true/false]`
- `chance <percent>`
- `stop`
- `need_money <amount>` (requires Vault and an economy plugin)
- `give_money <amount>` (requires Vault and an economy plugin)
- `take_money <amount>` (requires Vault and an economy plugin)

### Bug fixes

- Fixed recessive genes having no effect on panda NPCs
- Fixed NPC position and rotation updates by using the correct entity position synchronization packets, including on Minecraft 26.4.1
- Fixed painting NPCs spawning with an invalid facing direction by using their configured yaw
- Fixed mirror-skin NPCs for players with missing or empty skin textures. They now fall back to the NPC's own skin
- Fixed Adventure version compatibility when validating clickable `run_command` actions in NPC display names
- Fixed the `need_item` and `need_permission` actions sending a wrong message when an inverted check (`!`) fails
- Fixed placeholders not being replaced in the `play_sound` action
- Fixed the `player_command` action treating every command starting with `server` (e.g. `/serverinfo`) as a server switch
- Fixed the Citizens converter aborting when a single NPC fails to convert. Failed NPCs are now reported and skipped
- Fixed skin and UUID cache files possibly being corrupted if the server crashes while saving them

### API and internal changes

- **Breaking:** Removed the built-in action classes (`de.oliver.fancynpcs.api.actions.types`) from the API. Use `ActionManager#getActionByName(String)` to get a built-in action
- Added `NpcAction#validateValue(String)` and `NpcAction#blocksUntilDone()`
- Added `ActionExecutionContext#await(CompletableFuture)`, `ActionExecutionContext#fail()` and `ActionExecutionContext#hasFailed()`
- Updated the bundled packet library to use Minecraft's packet codecs for animation, head rotation, and passenger packets
