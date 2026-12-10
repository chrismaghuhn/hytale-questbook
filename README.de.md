# Questwright – Questbuch-Mod für Hytale

*(früher „QuestBook“)*

Ein Questsystem wie FTB Quests: Kapitel, Quest-Bäume mit Abhängigkeiten, viele Aufgaben- und Belohnungstypen,
angepinnte Quests im HUD, Teams und ein Editor im Spiel. Auf **Deutsch und Englisch** (jeder Spieler kann umschalten).

Gebaut und getestet gegen Hytale-Server **0.8.0** (Java 25).

[English README](README.md)

## Installieren

Lade `Questwright-<version>.jar` unter [Releases](../../releases) herunter und lege die Datei nach
`%APPDATA%\Hytale\UserData\Mods` (Einzelspieler) oder in den `mods`-Ordner deines Servers.

Beim ersten Start schreibt die Mod Beispiel-Quests (27 Quests in 5 Kapiteln) in ihren Datenordner:
auf einem Server `mods/Questwright_Questwright/quests.json`, im Einzelspieler `Saves/<Welt>/mods/Questwright_Questwright/quests.json`.
Bearbeite sie dort oder im Spiel mit `/questadmin edit`. Nach Änderungen an der Datei reicht `/questadmin reload`.

Kommst du von QuestBook (1.6.0 oder älter)? Entferne die alte `QuestBook-*.jar` aus dem Mods-Ordner. Beim ersten Start
kopiert Questwright deine Quests und deinen Fortschritt von `QuestBook_QuestBook` nach `Questwright_Questwright`. Im
Einzelspieler musst du die Mod eventuell in den Welt-Einstellungen neu aktivieren, weil sich ihre ID geändert hat.

Neben `quests.json` liegt immer `quests.example.json` mit den neuesten Beispielen. Hast du `quests.json` nie bearbeitet,
ersetzt ein Update sie automatisch durch die neuen Beispiele (alte Datei → `quests.json.bak`).

### Selbst bauen

Du brauchst JDK 25 und ein installiertes Hytale (der Build nutzt dessen `HytaleServer.jar`, die nicht im Repository liegt).

```powershell
.\build.ps1            # -> build/Questwright-<version>.jar
.\build.ps1 -Install   # kopiert die jar zusätzlich in Hytales Mods-Ordner
```

## Sprache

Hytale selbst hat kein Deutsch, darum bringt Questwright deutsche und englische Texte selbst mit.

* Jeder Spieler schaltet mit dem Button **EN/DE** im Questbuch um (wird pro Spieler gespeichert).
* `config.json` im Datenordner legt den Standard fest: `{ "language": "en" }` oder `"de"`.
  Neue Server starten auf Englisch; Server, die Questwright schon vor 1.6 hatten, bleiben auf Deutsch.
* Die Beispiel-Quests werden in der Standardsprache angelegt. Quest-Texte in `quests.json` sind in einer Sprache (der, in der du sie schreibst).
* Die Übersetzungen stehen in `src/main/resources/lang/de.properties` und `en.properties`.

## Befehle

| Befehl | Wer | Was |
|---|---|---|
| `/quests` (auch `/qb`, `/questbook`) | alle | Questbuch öffnen |
| `/team …` | alle | Teams, siehe unten |
| `/questadmin reload` | Admin | `quests.json` neu laden, Fehler werden im Chat angezeigt |
| `/questadmin reset <spieler>` | Admin | Fortschritt eines Spielers löschen |
| `/questadmin complete <spieler> <quest-id>` | Admin | Quest sofort abschließen |
| `/questadmin open <spieler> [kapitel-id]` | Admin | Questbuch bei einem Spieler öffnen |
| `/questadmin stage <spieler> <stage> [on\|off]` | Admin | Stage (Fortschritts-Flag) setzen oder entfernen |
| `/questadmin where` | Admin | Zeigt Zone, Region, Biom, Welt und Position (für Orts-Quests) |
| `/questadmin edit` | Admin | Öffnet das Questbuch im Editor-Modus |

## Das Questbuch

* **Links:** Kapitel, nach Gruppen sortiert. `3/8` = erledigt/gesamt, `!` = Belohnung wartet.
* **Mitte:** der Quest-Baum. Maus: Regler **Zoom**, **Seitlich** und **Höhe** unter dem Baum ziehen;
  Doppelklick auf eine Quest zoomt heran, Rechtsklick holt sie in die Mitte; `+`/`-` zoomen schrittweise, **Mitte** zeigt das ganze Kapitel.
  (Ziehen auf der freien Fläche und das Mausrad meldet Hytale bei Mod-Menüs nicht an den Server.)
  **Größe** schaltet die Fenstergröße um (Klein bis Riesig, pro Spieler gespeichert – der Server kennt die Bildschirmgröße nicht).
  Rahmenfarben: grau = gesperrt, blau = verfügbar, türkis = in Arbeit, gold = fertig (Belohnung wartet), grün = abgeschlossen.
* **Rechts:** Details mit Fortschrittsbalken, Belohnungen und den Buttons **Auf Bildschirm anpinnen**, **Abgeben**/**Abhaken** und **Belohnung abholen**.
* **Suche** (oben rechts): alle offenen Kapitel nach Titel, Beschreibung und Item-/NPC-IDs. Ein Klick springt zur Quest.
  Treffer in gesperrten Kapiteln werden nur gezählt, nicht gezeigt.
* **Anpinnen:** bis zu 3 Quests erscheinen am rechten Bildschirmrand mit Aufgaben und Fortschritt, auch bei geschlossenem Buch.

## Teams (`/team`)

Hytale hat kein Gruppen-System, darum bringt Questwright ein eigenes mit (bis 8 Spieler, gespeichert in `teams.json`).

| Befehl | deutscher Name | Was |
|---|---|---|
| `/team` | | Dein Team, die Mitglieder und offene Einladungen |
| `/team create <name>` | `erstellen` | Neues Team, du bist die Teamleitung |
| `/team invite <spieler>` | `einladen` | Einladung schicken (nur Teamleitung) |
| `/team accept` | `annehmen` | Einladung annehmen |
| `/team leave` | `verlassen` | Team verlassen, dein Fortschritt bleibt dir |
| `/team kick <spieler>` | `entfernen` | Mitglied entfernen (nur Teamleitung) |

* **Geteilt** wird der Quest-Fortschritt: Was ein Mitglied abbaut, herstellt, besiegt, abgibt oder erreicht, zählt für alle. Auch Stages.
* Beim Beitreten wird zusammengelegt: Jeder bekommt den besten Stand aller Mitglieder.
* **Belohnungen** holt jedes Mitglied selbst ab – außer bei Quests mit `"teamReward": true`, dort holt einer für alle ab.

## Editor im Spiel (`/questadmin edit`)

Der Editor ist das Questbuch mit Bearbeitungs-Werkzeugen. Jede Änderung wird **sofort gespeichert**
(`quests.json`, die vorige Version liegt als `quests.json.bak` daneben) und gilt direkt für alle Spieler.

* **Links:** „+ Neues Kapitel“, „+ Neue Quest“, „Editor beenden“. Im Editor sind auch gesperrte Kapitel anklickbar.
* **Kapitel:** Kapitel wählen, keine Quest ausgewählt → Titel, Icon, Beschreibung; leere Kapitel kann man löschen.
* **Quest:** Quest anklicken → Titel, Beschreibung, Icon, Größe, X/Y, „Eine Aufgabe reicht“, „Team-Belohnung“ → „Quest übernehmen“.
* **Verschieben:** „Verschieben“ klicken, dann eines der blauen Felder im Baum.
* **Verbinden:** „Verbindungen setzen/lösen“ klicken, dann die Quests anklicken, die vorher erledigt sein müssen. Schleifen werden verhindert.
* **Aufgaben und Belohnungen:** „+ Aufgabe“/„+ Belohnung“ → Art wählen → Felder ausfüllen → „Übernehmen“.
* **Suchen statt Abtippen:** Felder für Items, Icons, Blöcke, NPCs, Ziele, Zufallstabellen und Stages haben einen Button „Suchen“
  mit einer Liste aller IDs, ihren Bildern und übersetzten Namen.
* **Löschen** von Quests und Kapiteln mit zwei Klicks.

Noch nicht im Editor: Zufallstabellen (`lootTables`), Kapitelgruppen und Quest-IDs – die bearbeitest du in `quests.json`.

## quests.json

Aufbau, alle Aufgaben- und Belohnungstypen und Zufallstabellen sind in der [englischen README](README.md#questsjson) beschrieben.
Kurz:

| Aufgabe | Felder |
|---|---|
| `item` | `item`, `amount`, `consume` |
| `break` / `craft` | `target`, `amount` (`*` und `,` erlaubt) |
| `kill` | `target` (NPC-Typ), `amount`, `name` |
| `location` | `zone`, `region`, `biome`, `world`, `x`/`y`/`z` + `radius` |
| `observe` | `block` oder `npc`, `distance`, `seconds` |
| `stage` | `stage` |
| `checkmark` | – |

| Belohnung | Felder |
|---|---|
| `item` | `item`, `amount` |
| `command` | `command` (`{player}`), `as` |
| `loot_table` | `table`, `rolls` |
| `choice` | `options` |
| `stage` | `stage`, `remove` |

## Bekannte Grenzen

* Hytale hat kein XP-System, darum gibt es keine XP-Belohnung.
* Knoten sind eckig; große Knoten über `size`.
* Kein echtes Vollbild: Der Server kennt die Bildschirmgröße nicht, darum der Größe-Button.

## Lizenz

[MIT](LICENSE)
