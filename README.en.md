<p align="center"><img src="docs/images/icon.png" width="160" alt="Classes and Magie"></p>

# Classes and Magie+ · Zhonggu Town

[简体中文](README.md) · English · [Français](README.md#français) · [Wiki sources](docs/wiki/EN-Home.md) · [Changes](CHANGELOG.md)

This **Paper 26.3 only** fork provides combat classes for the Zhonggu Town survival server. The v28 candidate `1.12.0-plus6-cam1` corresponds to [f6bd44c](https://github.com/TaoXiaoBai/Classes-and-Magie-Plus/tree/f6bd44c), based on [Cykalos’ Classes and Magie v1.12.0](https://github.com/Cykalos/Classes_and_Magie/tree/698171b) (`698171b`). Original credit and history retained under [GPL-3.0-only](LICENSE). This is a plugin, not a server distribution.

## What changes for players?

- Two sets of ten base skills and 29 route skills extend the original 36. Save an eight-slot loadout separately from the skill library. Some follow-ups require their opener on the same bar. Spend points through `/class tree` or `/class stats`.
- **Level alone no longer unlocks a subclass.** A one-use pass belongs to the current base class. The jar exposes the [trial interface](docs/wiki/EN-Commands.md); the town’s external trial scripts and maps are not bundled. Plan a grant mechanism before upgrading.
- Parties can lock rules and allow reconnects. Mob tags can scale XP before party distribution. Temporary effects respect encounter boundaries; death restores the real hotbar using the final inventory policy.
- Forging can use Jobs Reborn and preserve MythicMobs item names and lore. The fork leaves `/job`, `/jobs`, `/tree`, `/stats` and `/skill` to other plugins such as CMI and AuraSkills. Mana display can be limited to casting mode.

No hard plugin dependencies. See [plugin.yml](src/main/resources/plugin.yml) for optional PlaceholderAPI, Vault, MythicMobs and item hooks. Jobs Reborn is needed for `crafter-source: jobs-plugin`. [Build with Gradle](#building) · [Install and configure](docs/wiki/EN-Installation.md).

Fresh installs start in English. The `zh` preset uses English folder names, reserves sneak + F, lowers health growth and disables the extra character creation steps, built-in jobs, gems, kits, item restrictions, quests and titles. Some new skill labels remain Chinese even in English resources. The reference below includes **optional** features, not a list of enabled town modules.

## Features

- **5 playable classes**, each with its own stats, weaknesses and 7 base skills:
  Warrior (Guerrier), Mage, Archer, Assassin, Cleric (Clerc).
- **10 subclasses** available at level 20 with a matching trial pass:

  | Class | Subclasses |
  |---|---|
  | Warrior | Berserker · Paladin |
  | Mage | Pyromancer · Cryomancer |
  | Archer | Hunter · Ranger |
  | Assassin | Shadow · Duelist |
  | Cleric | Priest · Druid |

- **85 different skills** (charge, fireball, meteor shower, frost nova, shadow step, parry, hunter's mark, roots…). See the [skill catalogue](docs/wiki/EN-Skills.md) for base values and prerequisites.
- **Mana** with per-class regeneration, reduced in combat.
- **Stats**: health, mana, regeneration, damage multipliers (melee / ranged / magic), damage taken, speed, armor, attack speed, critical hits — with per-level growth.
- **Weaknesses**: vulnerabilities (fire, fall, magic…), forbidden armor/shields, penalised weapons, weakness in water or sunlight, faster hunger, reduced healing, no mana in the dark.
- **Levels and XP** earned by killing monsters (configurable XP per creature).
- **Menus**: class choice, subclasses with condition progress, skill list.
- **Storage** of your choice: `YAML`, `JSON` or `SQLITE`.
- **Parties** with XP and friendly-fire rules, damage and health **HUD**, **MythicMobs** integration.
- **Titles** unlocked by the player's actions, from Common to Unique and Secret, shown above the head and in chat, with or without effects.
- Optional **quests**: tutorial, main story, class quests, side and secret quests, journal and quest tracker.
- **PlaceholderAPI** (optional) and a **Java API** for other plugins.

## Casting a skill

1. Press **F** (swap hands): the hotbar shows the **skill icons** (slots 1 to 8) and the weapon stays in hand (slot 9).
2. Press **1 to 8** to cast the matching skill. The icon shows the cooldown (animation + remaining seconds), and turns blue when mana is missing. Unassigned slots stay empty.
3. Press **F** again, click in the inventory or wait 15 s of inactivity to get the normal hotbar back. (Minecraft does not tell the server when players open their own inventory: the first click leaves the mode.)

Hotbar items are saved while in skill mode (even after a crash or a death). The mouse wheel also casts skills in this mode.

Icons can be customised per skill in `classes.yml`: `icon`, `icon-model` (resource pack model) or `custom-model-data`.

Use `/class skills` for the library, `/class bar` to edit the loadout and `/cast <equipped-id|slot>` to cast.

## Parties

`/party` opens the creation menu, where the **party rules** are set (they cannot be changed afterwards):

- **XP**: *shared* (split between nearby members, +10% per member) or *equal* (everyone gets the full XP of the kill).
- **Friendly fire**: enabled (offensive skills such as Charge and hits also affect allies) or disabled.

Heals and buffs (Heal, Blessing, War cry, Holy shield…) **only affect party members** (or the caster alone without a party). A side board shows the members' health.

`/party invite|accept|deny|leave|kick|lead|disband|info`, `/gc <message>` for party chat.

## Character creation

With the optional modules enabled: class → **race** → **traits** → **weaknesses** → **job**, each step opens automatically.

- **Races** (`races.yml`): Human, Elf, Dwarf, Orc, Tiefling, Felys. Bonuses, weaknesses, permanent effects, and **penalties when the race does not suit the class** (e.g. Dwarf mage, Orc priest).
- **Traits** (`traits.yml`): 3 randomly rolled traits, positive, negative or mixed, with rarity. **Unique traits**: a single player on the server can get each of them (1% chance). Limited rerolls (3 by default), `/traits reroll`.
- **Weaknesses** (`weaknesses.yml`): a single `/weaknesses` menu groups every weakness of the character (class, race, traits). Reusable weaknesses can be imposed on a race or a class (`weaknesses: [id]`), or rolled randomly with odds specific to each race and class. Vulnerabilities (fire, fall, undead…), penalties at night, in the rain, in some biomes or at low health, periodic damage.
- **Job** (`jobs.yml`): one per player (Miner, Blacksmith, Jeweler, Lumberjack, Farmer, Alchemist, Enchanter, Fisher, Tamer). Some actions are reserved: mining diamonds, crafting armor, using the brewing stand or the anvil, fishing…

## Progression

- **Skill tree** (`/class tree`, `skilltree.yml`): one tree per class with branches reserved to each subclass, plus a common tree. Nodes improve stats or a specific skill (power, cooldown, mana cost).
- **Attributes** (`/class stats`, `attributes.yml`): Strength, Dexterity, Intelligence, Vitality, Wisdom, Agility, Endurance. Points earned at each level.
- Reset subject to the configured cooldown (`/class tree reset`, `/class stats reset`).

## Jobs, forge and gems

- **Job levels** (`jobs.yml`): XP earned by doing the job (mining, forging, cutting gems, fishing, enchanting, brewing…), up to level 50. Recipes and actions unlock by level (e.g. diamond gear at blacksmith level 15).
- **Specializations**: at level 20, each job offers sub-jobs (Prospector/Driller, Armorsmith/Weaponsmith/Bowyer, Lapidary/Goldsmith) with bonuses in a specific field.
- **Forge** (`forge.yml`): items crafted by a blacksmith get a rarity (Common → Legendary, and Unique), random positive or negative stats, and gem sockets. The higher the job level, the better the quality. Each **unique** item exists only once on the server.
- **Gems and jewelcrafting** (`gems.yml`): found **raw** while mining, **cut** by a jeweler at the stonecutter (rarity Common → Perfect and purity depending on the jeweler's level), then socketed by clicking a forged item with the gem.

📖 **Full documentation with examples: [project wiki](docs/wiki/EN-Home.md)** (fork documentation).

## Quests

`/quests` opens the **journal**: quests in progress, available, locked and completed, by category. Every quest is **optional**.

- **Tutorial** offered at the end of character creation (accept or decline, can be started later from the journal).
- **Example main story** in 6 ranks (*The Adventurers' Guild*), **2 quests per class**, **side quests** (some repeatable) and **secret quests** discovered under specific conditions (at night, in a biome, fishing in a storm…).
- **Sidebar** tracking the objectives, shared with the party board (`/quests tracker` to hide it).
- Objectives: kill, gather, craft, fish, cast a skill, collect items, explore a biome, reach a place or a level… with conditions (at night, sword in hand, sneaking…).
- Rewards: class and job XP, skill tree and attribute points, money (Vault), items (custom items included), commands.
- `quests/` folder: every `.yml` file is read; the full format is documented at the top of `tutorial.yml` and on the [wiki](docs/wiki/EN-Quests.md).

## Titles

`/titles` opens the title collection. One title is equipped at a time: it is shown **above the head** and **in chat**, and can give **effects** (stats, potion effects, conditional bonuses) or stay honorary.

- **31 included titles**: progression, combat, one per class, jobs and exploration, story, **unique** (a single player on the server) and **secret** (hidden conditions).
- Unlocked by: level, kills, skills cast, mined blocks, damage taken, healing, Minecraft statistics (deaths, distance, fish…), advancements, playtime, completed quests… Totals also count what the player has already done.
- Quests can require or give a title. Everything is set in `character/titles.yml` ([wiki](docs/wiki/EN-Titles.md)).

## Items

- **Starter kits** (`kits.yml`) given when choosing the class or the subclass.
- **Restrictions** (`items.yml`): class, race, job, level and attributes required to hit, shoot, use or wear an item.
- Custom items supported through [UniItem](https://github.com/ProjectUnified/UniItem): **CraftEngine**, **ExecutableItems**, **MythicMobs/MythicCrucible**, ItemsAdder, Oraxen, Nexo, MMOItems… (`craftengine:pack:id`, `executableitems:id`, `mythic:Name`).

## Chat

- `/gc` switches the player's chat to the party, `/global` goes back to public chat. `/gc <message>` and `/global <message>` for a single message.
- Class and level shown before the name (can be disabled if another plugin handles chat: `%cykclasses_*%` placeholders).

## HUD (`hud.yml`)

- **XP gained** in a bossbar for 5 s, with stacking of successive gains.
- **Floating damage** above mobs and players: normal, critical, skill, healing — formats, size, duration and visibility are configurable.
- **Target health** in a bossbar (colour depends on health) and/or above its head, with the name and level of MythicMobs mobs.

## MythicMobs (optional)

- Custom mob names and levels in the displays; damage from MythicMobs skills is shown.
- XP per mob (`mythicmobs.mob-xp` in `config.yml`, + bonus per level).
- `MYTHIC` class skills that cast a MythicMobs skill (`params: {skill: "MythicName"}`).

## Commands

| Command | Description |
|---|---|
| `/class` | Class menu (character menu once the class is chosen) |
| `/class info [player]` | Profile (class, level, mana, stats) |
| `/class choose <class>` | Choose a class |
| `/class subclass [id]` | Subclass menu / choice |
| `/class skills` | Skill library |
| `/class bar` | Edit the eight equipped skills |
| `/class reset` | Confirm class reset (also clears allocated attributes and tree ranks) |
| `/class tree` · `/class stats` | Skill tree · attributes |
| `/race` · `/traits [reroll]` · `/weaknesses [reroll]` · `/metier` | Character |
| `/party` · `/gc` · `/global` | Party and chat |
| `/quests` (`/class quests`) `[start\|abandon\|track\|tracker\|tutorial]` | Quest journal and tracking |
| `/titles` (`/class titles`) `[equip <id>\|unequip]` | Titles |
| `/cast <equipped-id\|slot>` | Cast a skill |
| `/class admin …` | Administration (full list on the [wiki](docs/wiki/EN-Commands.md)) |
| `/class admin reload` | Reload the configuration |

French command names are also available (`/classe`, `/competence`, `/groupe`, `/quetes`, `/titres`, `/arbre`, `/metier`, `/faiblesses`), and many subcommands accept English and French.

Permissions: `cykclasses.use`, `cykclasses.reset` (everyone), `cykclasses.admin` (op).

## Placeholders

New progression keys (see [commands](docs/wiki/EN-Commands.md)): `%cykclasses_effective_id%`, `%cykclasses_subclass_id%`, `%cykclasses_trial_passed%`, `%cykclasses_in_combat%`, `%cykclasses_tree_reset_remaining%`, `%cykclasses_stats_reset_remaining%`, `%cykclasses_class_reset_remaining%`.

`%cykclasses_class%`, `%cykclasses_subclass%`, `%cykclasses_race%`, `%cykclasses_job%`, `%cykclasses_traits%`, `%cykclasses_weaknesses%`, `%cykclasses_weaknesses_count%`, `%cykclasses_skill_points%`, `%cykclasses_attribute_points%`, `%cykclasses_party_chat%`, `%cykclasses_display%`, `%cykclasses_class_id%`, `%cykclasses_level%`, `%cykclasses_xp%`, `%cykclasses_xp_required%`, `%cykclasses_xp_percent%`, `%cykclasses_mana%`, `%cykclasses_max_mana%`, `%cykclasses_title%`, `%cykclasses_titles_count%`, `%cykclasses_quests_completed%`, `%cykclasses_quests_active%`, `%cykclasses_quests_total%`, `%cykclasses_quest_tracked%`

## Configuration

Files organised by theme in `plugins/Classes_and_Magie/` (files from an older version are moved automatically):

- `config.yml` — **language** (`en`, `zh` or `fr`), **modules** (enable or disable races, traits, weaknesses, jobs, skill tree, attributes, parties, forge, gems, kits, restrictions, quests, titles), storage, XP curve, XP per monster, mana, skill mode, HUD, reset, quests.
- `classes/` — `classes.yml` (classes, subclasses, stats, weaknesses, conditions and skills; the top of the file documents every type), `skilltree.yml`, `attributes.yml`.
- `character/` — `races.yml`, `traits.yml`, `weaknesses.yml`, `titles.yml`.
- `jobs/` — `jobs.yml`, `forge.yml`, `gems.yml`.
- `items/` — `kits.yml`, `items.yml`.
- `display/` — `hud.yml` (XP gained, floating damage, target health, party and quest sidebar), `messages.yml` (every text, in [MiniMessage](https://docs.advntr.dev/minimessage/format.html) format).
- `quests/` — quests (every `.yml` file in the folder).
- `data/` — player and server data (do not edit by hand).

With `language: fr`, the files are created in French, in French-named folders (`personnage/`, `metiers/`, `objets/`, `affichage/`, `quetes/`, `donnees/`). Existing folders retain their names. Changing the language does not translate existing files. Back up first, generate a fresh preset separately and merge the differences, including class, tree and message files. Ids (classes, races, jobs, skills, quests, titles) are the same in all three languages, so player data is not affected.

## API

```java
RpgClass rc = CykClassesAPI.getClass(player);
CykClassesAPI.addXp(player, 50);

// Register your own skill type, then use it in classes.yml (type: MY_SPELL)
CykClassesAPI.registerSkillType("MY_SPELL", ctx -> {
    ctx.player().sendMessage("Abracadabra!");
    return true; // true = cost and cooldown applied
});
```

Events: `PlayerClassChangeEvent` (cancellable), `PlayerClassLevelUpEvent`, `SkillCastEvent` (cancellable, mana cost can be changed), `SkillCastSuccessEvent` (committed cast, not a hit; origin captured before movement).

## Building

JDK 25 toolchain and release 25. Pass the Paper property explicitly: the Gradle default (26.1.2) is a compile canary, not a supported server. Neither 26.1.2 nor 26.2 is supported.

```bash
./gradlew shadowJar --no-daemon "-PpaperVersion=26.3.build.+" -PreleaseVersion=1.12.0-plus6-cam1
# -> build/libs/Classes_and_Magie-1.12.0-plus6-cam1.jar
```

Install the shaded jar in `plugins/`, not the plain jar. Omit `-PreleaseVersion` for `1.0.0-SNAPSHOT`; use `-PmythicJar=<path>` for a local MythicMobs compile dependency. Default files are in `src/main/resources/lang/<language>/`.

## Releases

The Paper 26.3 build workflow uploads an artifact. Wiki and Release run manually. Release prepares a GitHub release with the `.jar` and a changelog generated from the commit messages ([Conventional Commits](https://www.conventionalcommits.org/)):
`feat:` → minor version, `fix:` → patch, `feat!:` → major version. Add `[skip release]` to the message to skip publishing.

The changelog is bilingual: the commit subject (in English) feeds the English part. For the French part, add a `FR: French summary` line to the commit body, followed by the French details (without it, the English text is reused):

```text
feat(jobs): new USE_ITEM action

- Bone meal and hoes can be reserved to a job
FR: nouvelle action USE_ITEM
- La poudre d'os et les houes peuvent être réservées à un métier
```

## Credits

Architecture inspired by open-source RPG plugins such as [Fabled (formerly ProSkillAPI)](https://github.com/magemonkeystudio/fabled) and [MMOCore](https://gitlab.com/phoenix-dvpmt/mmocore). Original code.

## License

[GPL-3.0-only](LICENSE) — © Cykalos.

The plugin is free software: anyone can use, modify and redistribute it, as long as the author credit is kept and any modified version is published under the same license, with its source code.
