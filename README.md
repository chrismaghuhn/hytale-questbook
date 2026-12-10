# Questwright – a quest book mod for Hytale

*(formerly "QuestBook")*

A quest system in the spirit of FTB Quests: chapters, quest trees with dependencies, many task and reward types,
a pinned-quest HUD, teams and an in-game editor. Available in **English and German** (each player can switch).

Built and tested against Hytale server **0.8.0** (Java 25).

[Deutsche Anleitung](README.de.md)

## Features

* **Quest book** (`/quests`): chapters on the left, a zoomable quest tree with connection lines in the middle, quest details on the right
* **Quest chains**: quests unlock other quests; chapters can be locked behind quests or stages
* **Tasks**: items (detected or handed in), break blocks, craft, defeat NPCs, reach places (zone/region/biome/coordinates), look at blocks/NPCs, stages, checkmarks
* **Rewards**: items, commands, random loot tables, choice rewards, stages – paid out exactly once, safe against full inventories
* **HUD**: pin up to 3 quests to the screen and watch their progress live
* **Search** across all quests, by name, description or item/NPC id
* **Teams** (`/team`): shared progress, optional team rewards
* **In-game editor** (`/questadmin edit`): create chapters and quests, move and connect nodes, edit tasks and rewards with forms and searchable id lists
* **Data-driven**: everything is stored in `quests.json`; new task/reward types can be added from code

## Install

Download `Questwright-<version>.jar` from the [Releases](../../releases) and put it into
`%APPDATA%\Hytale\UserData\Mods` (single player) or into the `mods` folder of your server.

On the first start the mod writes example quests (27 quests in 5 chapters) into its data folder:
`mods/Questwright_Questwright/quests.json` on a server, `Saves/<world>/mods/Questwright_Questwright/quests.json` in single player.
Edit them there or in game with `/questadmin edit`; after editing the file by hand run `/questadmin reload`.

Coming from QuestBook (1.6.0 or older)? Remove the old `QuestBook-*.jar` from the Mods folder. On the first start
Questwright copies your quests and progress from `QuestBook_QuestBook` to `Questwright_Questwright`. In single player
you may have to enable the mod again in the world settings, because its id changed.

Next to `quests.json` there is always a `quests.example.json` with the newest examples. If you never changed
`quests.json`, an update replaces it with the new examples automatically (old file → `quests.json.bak`).

### Build from source

You need JDK 25 and an installed Hytale (the build uses its `HytaleServer.jar`, which is not part of this repository).

```powershell
.\build.ps1            # -> build/Questwright-<version>.jar
.\build.ps1 -Install   # also copies the jar into Hytale's Mods folder
```

## Language

Hytale itself has no German, so Questwright brings English and German texts itself.

* Every player switches with the **DE/EN** button in the quest book (saved per player).
* `config.json` in the data folder sets the default: `{ "language": "en" }` or `"de"`.
  New servers start with English; servers that already had Questwright before 1.6 keep German.
* The example quests are written in the default language. Quest texts in `quests.json` are in one language (the one you write them in).
* Translations live in `src/main/resources/lang/en.properties` and `de.properties`.

## Commands

| Command | Who | What |
|---|---|---|
| `/quests` (also `/qb`, `/questbook`) | everyone | Open the quest book |
| `/team …` | everyone | Teams, see below |
| `/questadmin reload` | admin | Reload `quests.json`, problems are shown in chat |
| `/questadmin reset <player>` | admin | Delete a player's progress |
| `/questadmin complete <player> <quest-id>` | admin | Complete a quest right away |
| `/questadmin open <player> [chapter-id]` | admin | Open the quest book for a player |
| `/questadmin stage <player> <stage> [on\|off]` | admin | Set or remove a stage (progress flag) |
| `/questadmin where` | admin | Shows zone, region, biome, world and position (for location quests) |
| `/questadmin edit` | admin | Open the quest book in editor mode |

## The quest book

* **Left:** chapters, sorted into groups. `3/8` = done/total, `!` = a reward is waiting.
* **Middle:** the quest tree. Mouse: drag the **Zoom**, **Sideways** and **Height** sliders below the tree;
  double-click a quest to zoom in, right-click to center it; `+`/`-` zoom step by step, **Fit** shows the whole chapter.
  (Hytale does not send mouse dragging on free space or the mouse wheel to the server for mod menus.)
  **Size** switches the window size (Small to Huge, saved per player – the server cannot know your screen size).
  Frame colors: grey = locked, blue = available, turquoise = in progress, gold = done (reward waiting), green = completed.
* **Right:** details with progress bars, rewards and the buttons **Pin to screen**, **Hand in**/**Check off** and **Claim reward**.
* **Search** (top right): all open chapters by title, description and item/NPC ids. Click a result to jump there.
  Results in locked chapters are only counted, not shown.
* **Pin:** up to 3 quests are shown at the right edge of the screen with their tasks and progress, also when the book is closed.

## Teams (`/team`)

Hytale has no party system, so Questwright has its own (up to 8 players, stored in `teams.json`).

| Command | German alias | What |
|---|---|---|
| `/team` | | Your team, its members and open invitations |
| `/team create <name>` | `erstellen` | New team, you are the owner |
| `/team invite <player>` | `einladen` | Send an invitation (owner only) |
| `/team accept` | `annehmen` | Accept an invitation |
| `/team leave` | `verlassen` | Leave the team, you keep your progress |
| `/team kick <player>` | `entfernen` | Remove a member (owner only) |

* **Shared:** what one member breaks, crafts, defeats, hands in or reaches counts for everyone. Stages are shared too.
* Joining merges: everybody gets the best progress of all members.
* **Rewards** are claimed by every member for themselves – except quests with `"teamReward": true`, where one claims for all.

## In-game editor (`/questadmin edit`)

The editor is the quest book with editing tools. Every change is **saved right away** (`quests.json`,
the previous version is kept as `quests.json.bak`) and applies to all players at once.

* **Left:** `+ New chapter`, `+ New quest`, `Exit editor`. Locked chapters can be opened in the editor.
* **Chapter:** select a chapter with no quest selected → title, icon, description; empty chapters can be deleted.
* **Quest:** click a quest → title, description, icon, size, X/Y, "one task is enough", "team reward" → `Apply quest`.
* **Move:** click `Move`, then one of the blue spots in the tree.
* **Connect:** click `Set/remove connections`, then click the quests that must be done first. Loops are prevented.
* **Tasks and rewards:** `+ Task`/`+ Reward` → choose the type → fill in the fields → `Apply`.
* **Search instead of typing:** fields for items, icons, blocks, NPCs, targets, loot tables and stages have a `Search`
  button with a list of all ids, their icons and translated names.
* **Delete** quests and chapters with two clicks.

Not in the editor yet: loot tables (`lootTables`), chapter groups and quest ids – edit those in `quests.json`.

## quests.json

```jsonc
{
  "title": "Quest Book",
  "lootTables": { … },                          // random reward tables, see below
  "groups": [                                   // chapter groups
    { "id": "main", "title": "Main line",
      "chapters": [
        { "id": "mining", "title": "Mining", "icon": "Ore_Copper",
          "description": "…",
          "requires": ["chapter1_goal"],        // chapter opens after these quests
          "requiresStages": ["hunter"],         // … and only with these stages
          "quests": [                           // quest = node in the tree
            { "id": "iron", "title": "Dig Deeper", "description": "…",
              "icon": "Ore_Iron",
              "x": 6, "y": 1,                   // position in the tree (grid cells)
              "size": 1.0,                      // 1.5 = big node
              "requires": ["copper_tools"],     // dependencies = lines in the tree
              "mode": "all",                    // "any" = one task is enough
              "teamReward": false,              // true = in a team one claims for all
              "tasks":   [ { "type": "break", "target": "Ore_Iron*", "amount": 16 } ],
              "rewards": [ { "type": "item", "item": "Furniture_Crude_Torch", "amount": 16 } ] } ] } ] } ]
}
```

### Tasks

| type | fields | behavior |
|---|---|---|
| `item` | `item`, `amount`, `consume` | `consume: false`: detected in the inventory. `consume: true`: handed in with the button (also in parts). |
| `break` | `target`, `amount` | Break blocks. `*` is a wildcard: `Wood_*_Trunk`, `Ore_Copper*` |
| `craft` | `target`, `amount` | Craft items |
| `checkmark` | – | One click on "Check off" (story/tutorial quests) |
| `kill` | `target`, `amount`, `name` | Defeat NPCs (also with arrows). `target` = NPC type, e.g. `Wolf_Black,Wolf_White`, `Spider*` |
| `location` | `zone`, `region`, `biome`, `world`, `x`/`y`/`z` + `radius`, `name` | Reach a place; all fields that are set must match (e.g. zone `Howling_Sands`, biome `Cavern`) |
| `stage` | `stage` | Done when the player has the stage |
| `observe` | `block` or `npc`, `distance`, `seconds`, `name` | Look directly at a block or NPC, optionally for some seconds |

All tasks also have `title` (own text) and `icon` (item id). In `target`, `zone`, `region`, `biome`, `world`,
`block` and `npc`, `*` is a wildcard and `,` separates alternatives.
Item, location, stage and observe tasks are checked every second, so they complete without opening the book.

### Rewards

| type | fields | behavior |
|---|---|---|
| `item` | `item`, `amount` | Give an item. With a full inventory nothing is paid out and the player gets a hint. |
| `command` | `command`, `as`, `title`, `icon` | Run a command, `{player}` = player name. `as`: `console` (default) or `player` |
| `loot_table` | `table`, `rolls` | Random items from `lootTables`. The book shows all possible items with their chance. |
| `choice` | `options` (each `item`, `amount`, `title`) | The player picks one option in the book |
| `stage` | `stage`, `remove` | Set (or remove) a stage. Opens chapters with `requiresStages` and completes `stage` tasks. |

Random rewards are rolled on the first claim attempt and stored, so a full inventory does not allow re-rolling.

### Loot tables

```jsonc
"lootTables": {
  "treasure": { "title": "Treasure chest", "icon": "Rock_Gem_Ruby", "rolls": 1,
    "entries": [
      { "item": "Ingredient_Bar_Copper", "min": 3, "max": 6, "weight": 6 },   // amount 3 to 6
      { "item": "Rock_Gem_Diamond", "amount": 1, "weight": 1 }                // chance = weight / sum of weights
    ] }
}
```

## For developers

```
de.questbook
├── QuestBookPlugin        entry point: loads data, registers commands and listeners
├── QuestManager           rules: status, unlocking, counting, hand-in, rewards, team sync
├── api/                   extension points: QuestTask, QuestReward, TaskTypes, RewardTypes, QuestEvent, TaskContext
├── tasks/, rewards/       the built-in types
├── model/                 QuestBookData → ChapterGroup → Chapter → Quest, LootTable
├── data/                  QuestRegistry (quests.json), ProgressStore, TeamStore, Config
├── listeners/             ECS systems for blocks, crafting and kills; PlayerScanner (every second)
├── commands/              /quests, /questadmin, /team
├── i18n/                  Lang (English/German)
└── ui/                    QuestBookPage, QuestEditor, IdPicker, QuestHud, HudService
```

New task type: extend `QuestTask`, call `TaskTypes.register("my_type", MyTask.class)`, and have a listener
create a `QuestEvent` and call `QuestManager.onEvent(...)`. Other plugins can set stages with
`QuestBookPlugin.get().manager().setStage(...)`.

## Known limits

* Hytale has no XP system, so there is no XP reward.
* Node shapes are square; big nodes via `size`.
* No real full screen: the server does not know the screen size, hence the size button.

## License

[MIT](LICENSE)
