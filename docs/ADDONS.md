# Configs and addons

To start an addon, take [Epos: Addon template](https://github.com/MCPickleTeam/Epos-Addon-Template).

## Configs

Each world keeps its own `gameplay.yml`, `timing.yml` and `ores.yml` in `<world>/serverconfig/epos/`, copied from
`config/epos/` when the world is made. Modpacks put their defaults there. The play style a player picks in the main menu writes over some of them. In `gameplay.yml`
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

Wild wheat, rye and oats grow by climate, so they come to your biomes by themselves if those are in `minecraft:is_overworld` or `epos:terrumbra_biomes`. To change where they grow or how many there are, replace
`data/epos/worldgen/placed_feature/wild_wheat.json`, `wild_rye.json` or `wild_oats.json`; to keep them out, replace `data/epos/neoforge/biome_modifier/wild_grains.json`.
The placement `epos:climate` works for your own plants too: `{ "type": "epos:climate", "climates": [ { "temperature": { "min": 0.5, "max": 1.1 }, "downfall": { "max": 0.47 } } ] }` lets the feature stand only in biomes with such a climate.
What the fields of a settlement grow is the list `crops` in `data/<ns>/epos/settlement/<id>.json`: any block of any mod, with its `weight`; `"grain": true` marks the ones for grain fields.

Ore deposits are features of the type `epos:deposit` (`worldgen/configured_feature/deposit/`). `shape` is `lode`, `seam`, `stock` or `pipe`,
`hosts` the rocks it may lie in, `spacing` the size in chunks of the square that holds at most one, `chance` how often it does,
`great_chance` how many of them are full size. With `lands`, a list of `biomes`, `chance` and `great_chance`, those lands have their own chance, and everywhere else `chance` gives small deposits only, in any rock.
`belt` is the size in blocks of the belts the deposits gather in, `trace` the item that lies on the ground above them.
The lands of the mod's deposits are the biome tags `epos:ore_land/<deposit>`. Add the placed feature, with an empty `placement`, to the tag `epos:deposits`, or to `epos:vanilla_deposits` to keep it out of Terrumbra;
its name on the map is `deposit.<namespace>.<file name>`, in lower case, as it comes after "Large deposit:" or "Small deposit:". Small veins of the ores in the block tag `epos:scattered_ores` follow `mode` in `ores.yml`,
ores of other mods stay as they are.

## Blocks and items

A block or an item is one line: its id and what it is. DataCraft, which comes inside the Epos jar, makes the rest: models, loot, tags, recipes, an English name and the creative tab.

```java
new Catalog("myaddon")
        .block("frost_log", LOG)
        .block("glow_log", LOG, log -> log.factory("myaddon:glowing").without(DOOR, TRAPDOOR))
        .item("frost_resin");
```

| Word | What it does |
|---|---|
| `LOG`, `PLANKS`, `NATURAL_STONE`, `ORE`, `PLANT`... | what the block is (`BlockType`). The id can be anything |
| `only(...)`, `without(...)` | what to make from it: `STRIPPED`, `PLANKS`, `SLAB`, `STAIRS`, `FENCE`, `DOOR`... `only()` makes nothing |
| `woodName("frost")` | the name for the planks and the stripped log, if the id does not suit |
| `factory("myaddon:glowing")` | your own class, registered in `BlockFactories` or `ItemFactories` |
| `notOn("minecraft:deepslate")`, `noVanillaStones()` | an ore with `dropItem` gets a variant on every stone, of other mods too. This turns some of them off |
| `hidden()` | not in the creative tabs |

A log gives a stripped log, planks and everything made of planks. Textures: `<id>_side`, `<id>_top`, `stripped_<id>_side`, `stripped_<id>_top`, `<name>_planks`, `<name>_planks_door_top` and so on; `packGen` lists the missing ones.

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

## Animals and monsters

The moose, the rearer, the bison and the red deer are files. A datapack changes them or adds a new one, a resource pack gives it its body. No code is needed.

| File | What it holds |
| --- | --- |
| `data/<ns>/epos/creature/<id>.json` | health, damage, size, moves, voice, behaviour |
| `data/<ns>/epos/creature_variant/<any>.json` | one coat or build of a creature and where it lives |
| `assets/<ns>/mob_looks/<id>.json` | which model, texture and steps |
| `assets/<ns>/mob_models/<name>.bbmodel` | the Blockbench file as it is, Box UV only |
| `assets/<ns>/mob_animations/<name>.json` | animations exported from Blockbench: `<id>_idle`, `<id>_walk`, `<id>_run` and one for every move |
| `assets/<ns>/textures/<name>.png` | textures, written without `textures/` and `.png`: `myaddon:entity/wolf` |

A new creature that borrows everything from the bison but hunts players:

```json
{
  "parent": "epos:bison",
  "size": { "width": 0.8, "height": 1.1 },
  "attributes": { "minecraft:max_health": 14, "minecraft:attack_damage": 3 },
  "acts": {
    "warn": { "type": "epos:nothing" },
    "hunt": { "type": "epos:hunt", "who": ["minecraft:player"], "within": 20 }
  }
}
```

Its spawn egg appears in the creatures tab by itself; its name is `entity.<ns>.<id>`, its loot `<ns>:entities/<id>`, and the command is `/summon epos:creature ~ ~ ~ {creature:"<ns>:<id>"}`.
Without its own look it takes the look of its `parent`. `template: true` marks a file that is only a parent. To change an animal of the mod, put a file with the same path in your pack: it replaces the whole file.
Creature files are read when the world opens, looks and models with F3+T.

`moves`: `animation`, `ticks`, `hits_at` (the tick of the blow, 0 for none), `reach`, `rest`, `direction` (`top`, `left`, `right`, `thrust`), `sound`.
`sounds`: `ambient`, `hurt`, `death`, `step`. `calls_every` is in ticks. `egg_model` gives the egg another item model.

`acts` have a `priority`, 0 first. An act of the same name replaces the inherited one, `epos:nothing` removes it:

| Type | What it does | Settings |
| --- | --- | --- |
| `epos:swim`, `epos:look_around` | | |
| `epos:look_at_players` | | `within` |
| `epos:stroll` | walks about | `speed` |
| `epos:graze` | plays a move on the right ground | `move`, `chance`, `on` |
| `epos:herd` | keeps near its own kind | `within`, `apart`, `speed` |
| `epos:wary` | someone came close: warns, then answers | `who`, `within`, `sneaking_within`, `move`, `sound`, `then` (`flee`, `attack`, `nothing`), `for`, `every`, `herd_within` |
| `epos:flee` | runs when hurt or frightened, may kick | `for`, `speed`, `herd_within`, `kick`, `kick_within` |
| `epos:fight_back` | gets angry when hurt | `for`, `herd_within` |
| `epos:hunt` | looks for prey | `who`, `within`, `every`, `for` |
| `epos:attack` | runs at whoever it is angry with and hits | `moves`, `speed`, `starts_within` |

`fight_back`, `hunt` and `wary` with `attack` only make it angry: they need `epos:attack` too, and `wary` with `flee` needs `epos:flee`.

A variant names its `creature` and may set `texture`, `glow`, `model`, `sounds`, `attributes` (`minecraft:scale` for size), `hides` (bones, such as antlers), `biomes`, `climates`, `priority` and `weight`.
Of the variants that suit the place the highest `priority` wins, equal ones are drawn by `weight`. A new variant needs no change to the creature itself.

From code: a new kind of act is a `CreatureAct` in the registry `epos:creature_act`. An entity type of your own can be made from `Creature::new` with `Creature.createAttributes()` and `CreatureRenderer::new`;
it takes the creature file with its own id.

Where creatures live is a biome modifier, `data/<ns>/neoforge/biome_modifier/<any>.json`, the same for the mod's animals and for yours:

```json
{
  "type": "epos:add_creatures",
  "biomes": "#epos:lives/bison",
  "creatures": [ { "creature": "myaddon:wolfling", "weight": 4, "min": 2, "max": 3 } ]
}
```

`weight` is counted against the other animals of the biome: sheep, pigs, chickens and cows have about 40 together. The herds of the mod live in the biome tags `epos:lives/deer`, `moose`, `bison` and `rearer`: add a biome to a tag to settle them there,
or replace `data/epos/neoforge/biome_modifier/creatures_<id>.json` to change how many there are. They stand on grass and soil, in daylight. Loot is an ordinary loot table.
`minecraft:leather` in it becomes a raw hide for the entity types in the tag `epos:has_hide`.

## Java API

From code, use `net.picklejar.epos.api`:
- `EposCombat`: weapon and armour values
- `EposSmithing`: quality, grade, metal, alloys
- `EposKnowledge`: what a player knows, granting it, new ways to learn
- `EposGuide`: quest actions
- `EposEvents`: hits, guards, wounds, skill gains, knowledge, forged pieces

Timed interactions are in `net.picklejar.epos.timing.api.TimerBindings`. Everything else may change without notice.

## Simple crafts for casual play

A recipe of the type `epos:simple_craft` works only while `simple_crafts` is on, which the casual play style does. Use it for a short way around your own station:

```json
{ "type": "epos:simple_craft", "ingredients": ["epos:raw_hide", "#epos:bark", "#epos:bark"], "result": { "id": "minecraft:leather", "count": 1 } }
```

It is shapeless, 1 to 9 ingredients. Addon metals get nails, wire and rings this way by themselves.
