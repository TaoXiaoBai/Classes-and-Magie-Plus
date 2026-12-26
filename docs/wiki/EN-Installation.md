# Installation

[🇫🇷 Français](Installation.md) · 🇬🇧 English

## Requirements

- **Paper 26.3 only**. The fork's build workflow uses a **Java 25** toolchain and runs `./gradlew build --no-daemon "-PpaperVersion=26.3.build.+"`. Pass the Paper version explicitly when building locally; the Gradle fallback targets an older API.
- No required dependency. SQLite is downloaded automatically by Paper if that storage is chosen.

## Optional plugins

| Plugin | Use |
|---|---|
| PlaceholderAPI | `%cykclasses_*%` placeholders (scoreboard, tab, chat) |
| Jobs Reborn | Required for quality rolls when `crafter-source: jobs-plugin` is selected in [Forge](EN-Forge.md) |
| MythicMobs | Mob names/levels in the HUD, XP per mob, `MYTHIC` skills, `mythic:` items |
| CraftEngine, ExecutableItems, ItemsAdder, Oraxen, Nexo, MMOItems | Custom items in kits and restrictions (through UniItem) |

## Steps

1. Use the shaded `Classes_and_Magie-<version>.jar` from this fork's build, not the `-plain.jar` or an upstream release.
2. Put it in `plugins/` and start the server.
3. Edit the files in `plugins/Classes_and_Magie/`, then run `/class admin reload`.

## Configuration files

Files are organised by theme in `plugins/Classes_and_Magie/`:

| Folder / file | Role |
|---|---|
| `config.yml` | Language, modules, storage (`YAML`, `JSON`, `SQLITE`), XP curve, XP per monster, mana, skill mode, chat, parties, quests |
| `classes/classes.yml` | Classes, subclasses, stats, weaknesses, conditions, skills |
| `classes/skilltree.yml` · `classes/attributes.yml` | Skill tree and attributes |
| `character/races.yml` · `character/traits.yml` | Races and traits |
| `character/weaknesses.yml` | Imposed and random weaknesses |
| `character/titles.yml` | [Titles](EN-Titles.md): rarities, conditions, effects, display |
| `jobs/jobs.yml` | Jobs, job XP, specializations, reserved actions |
| `jobs/forge.yml` | Forged item rarities, random stats, unique items |
| `jobs/gems.yml` | Raw gems, cutting (jewelcrafting), rarities and purity |
| `items/kits.yml` · `items/items.yml` | Starter kits, item restrictions |
| `display/hud.yml` | Floating damage, target health, sidebar (party and quests), XP bars |
| `display/messages.yml` | Every text ([MiniMessage](https://docs.advntr.dev/minimessage/format.html)) |
| `quests/` | [Quests](EN-Quests.md): every `.yml` file in the folder is read |
| `data/` | Player data (`players/` or `data.db`), unique items, traits and titles, backups. Do not edit by hand. |

Every message can be changed in `messages.yml`, and every name (classes, races, jobs, items…) can be changed in its YAML file.

## Language

```yaml
# config.yml
language: en   # en (English), fr (French), zh (Simplified Chinese)
```

- The language decides the **files created by the plugin** (texts, classes, races, quests, titles…) and the default value of any key missing from them.
- A **new server** starts in English. A server installed with a version before 1.12 gets `language: fr` automatically and stays in French.
- In French, the folders are named `personnage/`, `metiers/`, `objets/`, `affichage/`, `quetes/` and `donnees/` (instead of `character/`, `jobs/`, `items/`, `display/`, `quests/` and `data/`). A folder that already exists **always keeps its name**.
- Existing files are **never replaced**. To switch an existing server to the other language: set `language`, delete or rename the files to regenerate (for example `display/messages.yml`), then restart. Customised files can be kept: only missing keys use the new language.
- `zh` uses English folder and file names on a new installation. It also ships different module and party defaults. Changing only `language` does not replace existing settings with the Chinese preset.
- Use internal IDs, not translated names, in scripts. Command aliases work independently of language; see [Commands](EN-Commands.md) or [简体中文命令](ZH-Commands.md).

## Modules

The English preset enables these modules in `config.yml`. The Chinese preset enables only `skill-tree`, `attributes`, `parties` and `forge` from this list. It selects Jobs Reborn for forging, not for jewelcrafting.

```yaml
modules:
  races: true
  traits: true
  weaknesses: true
  jobs: true
  skill-tree: true
  attributes: true
  parties: true
  forge: true
  gems: true
  kits: true
  item-restrictions: true
  quests: true
  titles: true
```

A disabled module disappears from the game: its creation step is skipped, its button is removed from the `/class` menu, its command and menu answer "feature disabled" and it no longer affects stats. Weaknesses written directly in a class or a race stay active, since they are part of the class or race. Player data is kept: enabling the module again brings it back. Only exception: an already forged item keeps its stats even if the forge is disabled.

## Updating

- Back up configuration and player data first. Compare existing `classes/classes.yml` and `classes/skilltree.yml` with the same release's templates. Normal advancement requires exactly two requirements: `LEVEL` with amount 20 and `COUNTER` targeting `town_trial_<base-id>` with amount 1. An old list of kill or spell targets will not unlock the subclass. See [trial administration](EN-Commands.md).
- Profiles without a saved loadout migrate unlocked legacy skills into their original slots where possible. Check `/class bar` after upgrading. A saved empty bar is intentional, not a missing profile.

- New keys of `gems.yml` and `forge.yml` take their **default value** when they are missing from the server's file.
- If the server's `jobs.yml` predates job levels or jewelcrafting, it is **backed up** as `data/sauvegardes/jobs-ancien-<date>.yml` and replaced by the new version. Personal changes must be copied back from the backup.
- Player data (class, levels, jobs…) is kept.
- Since version 1.9, files are organised in folders (`classes/`, `character/`, `jobs/`, `items/`, `display/`, `data/`). The files of an older installation, all at the root, are **moved automatically** on first start, without loss: configuration, player data (`playerdata/` becomes `data/joueurs/`), SQLite database and backups.
- Since version 1.5, the configuration folder is named `plugins/Classes_and_Magie/`. The old `plugins/CykClasses/` folder is renamed automatically on first start, with all configuration and data.
