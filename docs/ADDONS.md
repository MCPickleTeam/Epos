# Configs and addons

To start an addon, take [Epos: Addon template](https://github.com/MCPickleTeam/Epos-Addon-Template).

## Configs

Each world keeps its own `gameplay.yml`, `timing.yml` and `ores.yml` in `<world>/serverconfig/epos/`, copied from
`config/epos/` when the world is made. Modpacks put their defaults there. In `gameplay.yml`
`vanilla_changes`, `terrumbra`, `vanilla_substitutes`, `block_stack_size`, `hearth_light` and the food tints, are read only from `config/`.

`/epos config reload` and `/epos interaction reload` read the world's files again.
`/epos settlements locate` finds the nearest settlement, `reveal` puts every settlement and road of the seed on your map, `conceal` takes them off.

`/epos ores locate` finds the nearest ore deposit, `reveal` puts the ones within 6000 blocks on your map, `conceal` takes them off.
`/epos ores strip` removes everything but ore and bedrock from the 3×3 chunks around you. There is no undo.

## Data

Metals, tool parts, anvil forms, bench work, knowledge, quests and hints are data: see `src/main/resources/data/epos/`.
A datapack can add its own the same way.

A tool part is `smithing/modules/<name>.json`, its material `smithing/tool_materials/<name>.json`, a kind of head `smithing/kinds/<name>.json`,
a place on the tool `smithing/slots/<name>.json`. A part that names something that is not there gets a line in the log with its file.
`holds` in a kind says how the head sits: `eye`, `tang` or a word of your own. A part with the same `holds` fits it, a part with `any` fits every head.
`"hammer": true` in a kind lets the tool work at the anvil and the benches. A hammer that is not assembled goes into the item tag `c:tools/hammer`.
A part looks on the tool like its own item, put where ours are: draw a head 16×16 in the corner of the tool, a blade 32×32. `"look": "<addon>:<name>"` takes the item model `assets/<addon>/items/<name>.json` instead,
and `key` of a part Epos has borrows its look.
`handle` in a kind is the length JEI shows it with: `short`, `normal`, `long` or the `length` of your own handle. Without it blades get `short`, the rest `normal`.

Lands work like that too: a landform is a density function in the tag `epos:relief_forms`, `epos/biome` gives a biome its ground and mixes
landforms, `epos/biome_template` holds ready ones to build on, `epos/land` puts biomes on the map.

You can bring a map of your own. It is a picture and a file like `data/epos/maps/terral_map.json`, say `data/<addon>/maps/<name>.json`, both also in `assets` for the map screen.
The world names it in its biome source: `"type": "epos:map_biome_source", "map": "<addon>:maps/<name>"`, without `map` it is ours. `map_size` makes it bigger.
The dimension may have any name: settlements, the map, roads and spawn go where that biome source is. There is one such land in a world, and if there are more, Terrumbra comes first.
The world size screen shows every world preset on the same map, with the name `world_size.<addon>.<preset>`.

Terrumbra can be turned off, then it is not offered for new worlds; worlds already made keep it. A modpack writes `terrumbra: false` in `config/epos/gameplay.yml`.
An addon takes it out of the list in `data/minecraft/tags/worldgen/world_preset/normal.json`: `{ "values": ["<addon>:<preset>"], "remove": ["epos:terrumbra"] }`, and loads after Epos (`ordering="AFTER"`).
In a world without a mapped land everything else works, and the map and settlements are off.
A land says which map it is on with `"map": "<addon>:maps/<name>"`; the lands of Terrumbra stay off yours, so colors may repeat.

People are data too. `npc/<id>.json` is a person: clothes, colours, weapons, height, health, `attributes`, `faction`, `outlaw`, `behavior`.
With `parent` a file takes another one and changes only what it names: `outfit` slot by slot, `palettes` and `attributes` key by key, `null` removes.
`epos/behavior` lists the `acts` of a group, also with `parent`: an act of the same name replaces the inherited one, `epos:nothing` removes it.
`epos/household` settles people in buildings, `epos/reputation_rank` holds the ranks. New kinds of acts are registered from code in the registry `epos:act`.

Ore deposits are features of the type `epos:deposit` (`worldgen/configured_feature/deposit/`). `shape` is `lode`, `seam`, `stock` or `pipe`,
`hosts` the rocks it may lie in, `spacing` the size in chunks of the square that holds at most one, `chance` how often it does,
`great_chance` how many of them are full size. With `lands`, a list of `biomes`, `chance` and `great_chance`, those lands have their own chance, and everywhere else `chance` gives small deposits only, in any rock.
`belt` is the size in blocks of the belts the deposits gather in, `trace` the item that lies on the ground above them.
The lands of the mod's deposits are the biome tags `epos:ore_land/<deposit>`. Add the placed feature, with an empty `placement`, to the tag `epos:deposits`, or to `epos:vanilla_deposits` to keep it out of Terrumbra;
its name on the map is `deposit.<namespace>.<file name>`, in lower case, as it comes after "Large deposit:" or "Small deposit:". Small veins of the ores in the block tag `epos:scattered_ores` follow `mode` in `ores.yml`,
ores of other mods stay as they are.

## Guidebook, info and knowledge

An addon puts these files in its own folder. A modpack puts them in a datapack (`data`) or a resource pack (`assets`); a file with the same path replaces ours.

- `data/<namespace>/guide/<quest>.json` is a quest: `steps` with an `advancement` each, `order`, `info` for the chapter it opens, `quest` to join a chain, `reward` with `skill` and `xp`, `tutorial` if it goes away with the guide.
  Its texts are `guide.<namespace>.<quest>` and `guide.<namespace>.<quest>.<step>`. The trigger `epos:action` counts what a player does in Epos.
- `data/<namespace>/hints/<hint>.json` opens a chapter at the right moment: `action`, `pickup`, `craft`, `use_block` or `break_block`, then `chapter` and `page`.
- `assets/<namespace>/epos_info/<chapter>.json` is a chapter of the info book: `order` and `pages` with `text`, `picture` or `recipe`. Texts without `text` are `info.<namespace>.<chapter>.title` and `.0`, `.1`...
- `data/<namespace>/knowledge/<id>.json` is a knowledge: `category`, `requires`, `implies`, `items` it is needed for. With `"start": true` everyone has it from the beginning, that is how to open something of ours too.
- `data/<namespace>/knowledge_sources/<id>.json` is a way to learn: `type`, `when`, `grants`.
- `assets/<namespace>/lore/<language>.json` tells about lands: `{ "<land>": "text" }`. The texts of all mods and packs are put together.

`{ "enabled": false }` in place of a quest, a hint, a chapter or a way to learn turns it off. `"needs_map": true` hides a quest or a chapter in a world without a map.
Factions with `lands` are seen only where one of those lands is on the map. The title of the chronicle is the translation key `lore.epos.title`.
The whole guide or knowledge is turned off in `features` of `gameplay.yml`: `guide: false`, `knowledge: false`.

## Main menu

The paper in the main menu shows `assets/<namespace>/epos_menu/notes.json` of every mod and resource pack, then `config/epos/menu_notes.json`, meant for servers and modpacks:

```json
{ "replace": true, "notes": [ { "title": "Our server", "text": "Read the rules first.", "link": "https://example.com" } ] }
```

`replace` drops the notes that came before; with no notes left there is no paper. `title` and `text` are text components, so `{ "translate": "..." }` works, `link` may be left out.

The big title of the main menu is `assets/epos/epos_menu/branding/logo.png`: a resource pack can put any picture four times wider than tall there. The line under it is the translation key `menu.epos.land`; an empty text removes it. Buttons, background and embers are in the same folder.

To use another main menu, put `main_menu=false` in `config/epos-client.properties`: the vanilla menu comes back, and menu mods work with it. A menu that another mod opens itself is never replaced.

## Java API

From code, use `net.picklejar.epos.api`:
- `EposCombat`: weapon and armour values
- `EposSmithing`: quality, grade, metal, alloys
- `EposKnowledge`: what a player knows, granting it, new ways to learn
- `EposGuide`: quest actions
- `EposEvents`: hits, guards, wounds, skill gains, knowledge, forged pieces

Timed interactions are in `net.picklejar.epos.timing.api.TimerBindings`. Everything else may change without notice.
