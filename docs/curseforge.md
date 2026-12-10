# CurseForge texts for Questwright

Copy the parts below into the CurseForge project form. Everything between the `---- copy ----` lines is meant to be pasted as is.

## Project name

Questwright

(If the name should be taken: "Questwright – Quest Trees & Editor")

## Summary (short description)

---- copy ----
Quest book with quest trees, tasks, rewards, a pinned-quest HUD, teams and an in-game editor. English & German.
---- copy ----

## Categories / tags (suggestion)

Class: Mods. Categories that fit (pick what CurseForge offers): Quests, Utility, Server, Multiplayer, Adventure.

## Links

* Source: https://github.com/chrismaghuhn/hytale-questbook
* Issues: https://github.com/chrismaghuhn/hytale-questbook/issues
* License: MIT

## Description

---- copy ----
# Questwright

**A quest book for Hytale, inspired by FTB Quests.** Build quest lines with chapters and dependencies, give your players goals and rewards, and edit everything right in the game.

Works on servers and in single player. Players joining a server with Questwright don't need to install anything.

## Features

### 📖 The quest book
* Open it with `/quests`
* Chapters on the left, a **quest tree** with connection lines in the middle, quest details on the right
* Colored frames show the state of every quest: locked, available, in progress, done, completed
* Zoom and move the tree with sliders, double-click a quest to zoom in, right-click to center it
* Window size from *Small* to *Huge*, saved per player
* **Search** across all quests by name, description or item/NPC id

### ✅ Tasks
* **Items**: detected in the inventory, or handed in with a button
* **Break blocks** and **craft items** (wildcards like `Ore_Copper*`)
* **Defeat NPCs**: wolves, spiders, bears … (arrows count too)
* **Reach a place**: zone, region, biome, world or coordinates
* **Look at** a block or NPC, optionally for a few seconds
* **Stages** (progress flags) and simple **checkmarks** for story quests
* Quests can need *all* tasks or *any one* of them

### 🎁 Rewards
* **Items**, **commands** (run as console or player)
* **Random loot tables** with weights – the book shows every possible drop and its chance
* **Choice rewards**: the player picks one of several options
* **Stages** that unlock chapters or tasks
* Paid out exactly once, and never lost to a full inventory (random rolls are stored, no re-rolling)

### 📌 Pinned quests (HUD)
Pin up to 3 quests to the edge of the screen and watch their tasks update live – also while the book is closed.

### 👥 Teams
Hytale has no party system, so Questwright brings its own:
`/team create`, `/team invite`, `/team accept`, `/team leave`, `/team kick`.
Team members **share quest progress**. Rewards are claimed by everyone for themselves, or once for the whole team (per quest).

### 🛠️ In-game editor
`/questadmin edit` opens the book with editing tools:
* Create chapters and quests, move nodes by clicking a spot in the tree, connect quests with a click
* Edit tasks and rewards with forms
* **Searchable lists** for items, blocks and NPCs with icons and names – no more typing ids
* Every change is saved right away (with a backup of the previous file)

### 🌍 Languages
English and German. Every player switches with the **EN/DE** button in the book; the server default is set in `config.json`.

## Getting started

1. Put the `.jar` into `%APPDATA%\Hytale\UserData\Mods` (single player) or into your server's `mods` folder.
2. Start the world or server. Questwright creates **27 example quests in 5 chapters** so you can try everything right away.
3. Type `/quests` to open the book, `/questadmin edit` to change the quests.

Quests are stored in `mods/Questwright_Questwright/quests.json` (server) or `Saves/<world>/mods/Questwright_Questwright/quests.json` (single player). You can also edit this file by hand and run `/questadmin reload`.

## Commands

| Command | Who | What |
|---|---|---|
| `/quests` | everyone | Open the quest book |
| `/team …` | everyone | Create and manage a team |
| `/questadmin edit` | admin | Open the in-game editor |
| `/questadmin reload` | admin | Reload `quests.json` |
| `/questadmin reset <player>` | admin | Reset a player's progress |
| `/questadmin complete <player> <quest>` | admin | Complete a quest |
| `/questadmin stage <player> <stage> [on/off]` | admin | Set or remove a stage |
| `/questadmin where` | admin | Show zone, biome and position (for location quests) |

## For developers

Questwright is open source (MIT). New task and reward types can be added from code, and other plugins can set stages. See the [GitHub repository](https://github.com/chrismaghuhn/hytale-questbook) for the full documentation of `quests.json` and the API.

## Notes

* Made for Hytale server **0.8.0** (Early Access). Future Hytale updates may need a new version of the mod.
* Hytale does not send mouse dragging or the mouse wheel to mod menus, so the tree is moved with sliders.
* Bugs and ideas: please open an issue on GitHub.
---- copy ----

## File upload (version 1.6.1)

* File: `Questwright-1.6.1.jar` (from https://github.com/chrismaghuhn/hytale-questbook/releases/tag/v1.6.1)
* Display name: `Questwright 1.6.1`
* Release type: **Release** (or **Beta** if you want to be careful with Early Access)
* Game version: the Hytale version CurseForge offers for server 0.8.0

### Changelog

---- copy ----
First release on CurseForge.

* Quest book with chapters, quest trees, search and adjustable window size
* Tasks: items, break blocks, craft, defeat NPCs, reach places, look at things, stages, checkmarks
* Rewards: items, commands, loot tables, choice rewards, stages
* Pinned-quest HUD with live progress
* Teams with shared progress and optional team rewards
* In-game editor with searchable item/block/NPC lists
* English and German (EN/DE button per player)
* 27 example quests in 5 chapters
---- copy ----

## Screenshots (suggestion)

1. The quest book with the tree of "First Steps" (size *Large*)
2. A quest with tasks, progress bars and a choice reward
3. The pinned-quest HUD while playing
4. The editor with the search list for items open
