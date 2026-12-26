# Commands, permissions and API

[🇫🇷 Français](Commandes.md) · 🇬🇧 English · [简体中文](ZH-Commands.md)

Aliases work independently of `language`. This fork leaves `/skill`, `/job`, `/jobs`, `/tree` and `/stats` to other plugins. Use the commands below instead.

## Players

| Command | Description |
|---|---|
| `/class` | Class menu (character menu once the class is chosen) |
| `/class info [player]` | Profile: class, level, mana, stats |
| `/class choose <class>` | Choose a class (id or displayed name) |
| `/class subclass [id]` | View or choose a subclass; requires level 20 and the matching base-class trial. The configuration must specify exactly `LEVEL 20` and `COUNTER town_trial_<base-id> 1` |
| `/class skills` · `/class bar` | Browse skills or edit the [eight-slot loadout](EN-Skills-and-mana.md) |
| `/class bar set <slot> <id>` · `/class bar clear <slot>` | Assign or clear a slot (1–8) |
| `/class bar apply <s1> … <s8>` | Replace all eight slots together. Use `-` for each empty slot |
| `/class reset` | Open the class reset confirmation |
| `/cast <equipped-id\|slot>` | Cast an equipped skill by ID or slot (1–8) |
| `/race` · `/traits [reroll]` · `/weaknesses [reroll]` | Race, traits, weaknesses |
| `/metier` | Job, levels, recipes, specialization |
| `/class tree [reset]` · `/class stats [reset]` | Skill tree, attributes |
| `/class tree invest <tree> <node>` · `/class stats add <attribute> <1\|5>` | Invest in a node or allocate attribute points |
| `/party …` · `/gc` · `/global` | Party and chat |
| `/quests` (`/class quests`) | Quest journal |
| `/quests start\|abandon\|track <id>` | Start, abandon, track a quest |
| `/quests tracker` · `/quests tutorial` | Sidebar, tutorial |
| `/titles` (`/class titles`) · `/titles equip <id>` · `/titles unequip` | Titles |

## Administration (`/class admin …`)

| Subcommand | Effect |
|---|---|
| `setlevel <player> <level>` · `addxp <player> <xp>` | Class level |
| `setclass <player> <class\|subclass>` · `reset <player>` | Class |
| `mana <player>` | Fills mana and clears cooldowns |
| `trial grant\|revoke <player> <base-id>` | Record or revoke a trial pass for the current base class. Grant requires level 20+ and no subclass; revoke does not undo a subclass |
| `barlock <player> on [reason]` · `barlock <player> off` | Prevent loadout edits across reconnects. Unlock also clears temporary skill state |
| `setrace <player> <race>` · `resetrace <player>` · `resettraits <player>` | Character |
| `setjob <player> [job]` · `jobxp <player> <xp>` · `setjoblevel <player> <lvl>` · `resetspec <player>` | Job |
| `addpoints <player> <skills\|stats> <n>` · `resettree <player>` · `resetstats <player>` | Points |
| `weakness <player> <reset\|add\|remove> [id]` | Weaknesses |
| `kit <player> [class]` | Gives a kit again |
| `gem <player> <id> [n] [rarity] [purity]` | Raw gem (without rarity) or cut gem |
| `forge <player> <rarity>` | Forges the item in hand |
| `gear <player> <slot> <operation> [value]` | [Gear operations](EN-Forge.md#gear-operations), including rerolling and socketing |
| `releaseunique <id>` | Makes a unique item forgeable again |
| `quest <player> <start\|complete\|reset> <id>` · `quest <player> resetall` | Quests (see [Quests](EN-Quests.md#administration)) |
| `title <player> <give\|take\|reset> [id]` · `title release <id>` | Titles (see [Titles](EN-Titles.md#administration)) |
| `reload` | Reloads the configuration |

## French command names

| English | French |
|---|---|
| `/class` · `choose` · `subclass` · `skills` · `quests` · `titles` | `/classe` · `choisir` · `sous-classe` · `competences` · `quetes` · `titres` |
| `/cast` · `/party` · `/class tree` · `/class stats` · `/weaknesses` | `/competence` · `/groupe` · `/arbre` · `/attributs` · `/faiblesses` |
| `/quests` `start` · `abandon` · `track` · `tracker` · `tutorial` | `/quetes` `commencer` · `abandonner` · `suivre` · `panneau` · `tutoriel` |
| `/titles` `equip` · `unequip` | `/titres` `equiper` · `retirer` |
| `/party` `create` · `invite` · `accept` · `deny` · `leave` · `kick` · `lead` · `disband` | `/groupe` `creer` · `inviter` · `accepter` · `refuser` · `quitter` · `expulser` · `chef` · `dissoudre` |
| `reroll` | `relancer` |
| admin `weakness` · `gem` · `releaseunique` · `quest` · `title release` | `faiblesse` · `gemme` · `libererunique` · `quete` · `titre liberer` |

## Permissions

| Permission | Default |
|---|---|
| `cykclasses.use`, `cykclasses.reset` | everyone |
| `cykclasses.admin` | op |
| `cykclasses.bypass.items`, `cykclasses.bypass.jobs` | nobody |
| `cykclasses.chat.spy` | nobody |

## Placeholders (PlaceholderAPI)

`%cykclasses_class%`, `%cykclasses_class_id%`, `%cykclasses_subclass%`, `%cykclasses_race%`, `%cykclasses_job%`, `%cykclasses_traits%`, `%cykclasses_weaknesses%`, `%cykclasses_weaknesses_count%`, `%cykclasses_level%`, `%cykclasses_xp%`, `%cykclasses_xp_required%`, `%cykclasses_xp_percent%`, `%cykclasses_mana%`, `%cykclasses_max_mana%`, `%cykclasses_skill_points%`, `%cykclasses_attribute_points%`, `%cykclasses_party_chat%`, `%cykclasses_display%`, `%cykclasses_title%`, `%cykclasses_title_id%`, `%cykclasses_titles_count%`, `%cykclasses_titles_total%`, `%cykclasses_quests_completed%`, `%cykclasses_quests_active%`, `%cykclasses_quests_total%`, `%cykclasses_quest_tracked%`

For character menus, wrap the following keys in `%cykclasses_…%`:

- `effective_id`, `subclass_id`, `trial_passed`, `in_combat`; `class_reset_remaining`, `tree_reset_remaining`, `stats_reset_remaining` (seconds).
- `subclass_<id>_available`, `subclass_<id>_<n>_progress`, `tree_<tree>_<node>_state`, `tree_<tree>_<node>_reason`, `attribute_<id>_value`, `stats_regen`.
- `bar_can_edit`, `bar_reason`, `bar_1_id` through `bar_8_id`. **Library index and bar slot differ**: `%cykclasses_skill_1_slot%` returns the first listed skill's slot, or `0` if unequipped. Use `skill_<n>_id`, `skill_<n>_missing`, `skill_<n>_mana`, `skill_<n>_remaining` and `skill_<n>_group_remaining` for its ID, missing dependencies, mana cost and separate cooldown timers (seconds).

## Java API

```java
RpgClass rc = CykClassesAPI.getClass(player);
CykClassesAPI.addXp(player, 50);

// New skill type, then usable in classes.yml (type: MY_SPELL)
CykClassesAPI.registerSkillType("MY_SPELL", ctx -> {
    ctx.player().sendMessage("Abracadabra!");
    return true; // true = cost and cooldown applied
});
```

Events: `PlayerClassChangeEvent` (cancellable), `PlayerClassLevelUpEvent`, `SkillCastEvent` (cancellable, mana cost can be changed). Listen to `SkillCastSuccessEvent` for successful casts, including successful follow-up phases.
