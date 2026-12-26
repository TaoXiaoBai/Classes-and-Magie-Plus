# Limits

[🇫🇷 Français](Limites.md) · 🇬🇧 English

What Classes and Magie **does not do** (or not yet), to avoid bad surprises.

## Character

- A single class and a single subclass; no multiclassing and no sub-subclass.
- Only eight skills can be equipped at once. The [library](EN-Skills.md) can be larger; casting by ID still requires an equipped skill.
- Normal subclass selection requires level 20 and a recorded trial pass for the current base class. Empty or extra requirement lists do not bypass the check.
- Traits and weaknesses cannot be chosen, only rerolled (limited number).
- Weakness types and conditions are predefined (about a dozen types, about twenty conditions), but they combine freely.

## Jobs and crafting

- A single active job and a single specialization per job.
- Automatic forge targets are material names, not custom IDs. [Admin gear operations](EN-Forge.md#gear-operations) can process named items and reroll non-unique stats without changing rarity.
- A socketed gem is final; no fusion or recutting.
- A destroyed unique item (lava, cactus…) is not released automatically: `/class admin releaseunique <id>`.

## Quests

- No built-in NPCs and no multiple-choice dialogues (an NPC from another plugin can be used as a target).
- About forty predefined objective types, combinable with conditions.

## Titles

- Only one title equipped at a time.

## Items

- Forbidden items stay visible (no hiding).
- The plugin does not create custom items: it references those from CraftEngine, MythicCrucible, ExecutableItems…

## Technical

- Supported deployment target: Paper 26.3 only (not Spigot or Folia).
- The sidebar (party and quests) uses the scoreboard and can conflict with another scoreboard plugin.
- Parties do not survive a restart.
- New skill mechanics require Java or MythicMobs.
- English, French and Simplified Chinese presets are included. Changing `language` does not translate existing files or automatically switch module settings. See [Installation](EN-Installation.md#language).
