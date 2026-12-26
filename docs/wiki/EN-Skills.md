# Skills and loadouts: all 85 skills

[简体中文](ZH-Skills.md) · [Classes and routes](EN-Classes.md)

1. Browse `/class skills` without casting. Newly learned skills try to fill empty slots. If the bar is full, edit the draft in `/class bar` and apply it. Leveling does not automatically restore skills you cleared manually.
2. Stand upright and press **F**. Cast with **1–8** or the wheel; press F again to exit. Default idle timeout: 15s. `/cast 1` and `/cast charge` also require the skill to be equipped.
3. A Warrior can use `/class bar set 1 charge` and `/class bar clear 1`. You cannot edit while dead, activity-locked or in combat. Wait 10s after combat or a successful initial cast. Submit exactly eight slots, with no duplicates, locked skills or missing prerequisites.

**Reading the tables:** Levels are class levels. Mana and cooldowns are unmodified; damage and healing are base points, 2 HP per heart. Blood rage also costs 6 HP and requires more than 6 HP. By default mana regenerates every 20 ticks, at half rate for 5s after recorded combat. `↔` marks a shared 3s movement cooldown. The later cooldown wins. Tripwire bypasses the group while Afterimage is active. A timed second press of the same skill does not charge again.

**Equip with** lists direct prerequisites, not cast conditions. For example, Sprout step also needs Roots through Seed drop, and you must wait for a seed. Ordinary-mob controls are not guaranteed against bosses or custom mobs. Plant banner, Hold ground, Life line, Intercede, Keep oath and Frost seal share a 160-tick protection lock on trigger; do not count on stacking them on one hit. Some English resource labels are still Chinese; the translations below use the exact command IDs alongside them.

## Warrior · `guerrier`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 1 | Charge `charge` ↔ | 15 | 8 | — | Rushes straight ahead and rams the enemies in your way. |
| 3 | Taunt `taunt` | 10 | 14 | — | Draw up to two ordinary mobs within 6 blocks to you for 3s, prioritizing those chasing allies. Mobs already chasing you stop for 0.6s. |
| 5 | War cry `cri_de_guerre` | 25 | 30 | — | Gives Strength and Resistance to you and nearby allies. |
| 8 | Plant banner `plant_banner` | 16 | 18 | — | Plant a banner for 5s. Within 3 blocks, the first melee hit by an ordinary mob on you or an ally deals 5 less damage and knocks the attacker back 2 blocks. |
| 10 | Whirlwind `tourbillon` | 30 | 14 | — | Spins and strikes 3 times every enemy around. |
| 13 | Split ranks `split_ranks` | 12 | 12 | — | Push up to two ordinary mobs in front of you sideways by 2 blocks. Range 3; no damage. |
| 16 | Hold ground `hold_ground` | 16 | 18 | — | Stand still for 3s to block knockback, not damage, from the next ordinary melee hit. |

### Berserker · `berserker`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Blood rage `rage_sanguinaire` | 0 | 35 | — | Sacrifices health: +30% damage and 25% life steal for 10s. |
| 25 | Devastating strike `frappe_devastatrice` | 20 | 12 | — | Your next attack deals x2.5 damage. |
| 30 | Vendetta `vendetta` ↔ | 14 | 15 | — | Within 3s of being hit by an ordinary mob, chase it up to 5 blocks. Walls stop you. |
| 35 | War draught `war_draught` | 14 | 24 | `rage_sanguinaire` | During Blood rage, trade the next successful life steal for a flat 3 HP refund. |
| 40 | Break siege `break_siege` | 22 | 22 | `rage_sanguinaire` | End Blood rage before hitting up to three visible foes within 3 blocks. Base 5 plus 1 per full 2s left, capped at 9. |

### Paladin · `paladin`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Holy shield `bouclier_sacre` | 35 | 40 | — | Absorption III for you and your nearby allies. |
| 25 | Judgment `jugement` | 25 | 10 | — | A holy lightning bolt strikes your target. x1.5 against the undead. |
| 30 | Intercede `intercede` | 20 | 24 | — | Guard an ally within 6 blocks for 6s. Share 30% of actual HP lost on the next basic hit, up to 5. Cannot prevent death. |
| 35 | Escort link `escort_link` | 14 | 20 | — | Link to an ally within 8 blocks for 5s. The first ordinary mob crossing targets you for 2s. Breaks beyond 10 blocks. |
| 40 | Keep oath `keep_oath` | 30 | 36 | — | Link within 8 blocks for 6s. A basic hit below half health can trigger a transfer of up to 6 absorption from the partner. Solo: bank up to 4 absorption for after a nonfatal hit. |

## Mage · `mage`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 1 | Arcane missile `projectile_arcanique` | 10 | 1.5 | — | Launches a sphere of arcane energy at your target. |
| 3 | Reflux `reflux` | 0 | 28 | — | Stand still for 2s to restore 12 mana. Moving or taking damage interrupts you. |
| 5 | Blink `transfert` ↔ | 20 | 8 | — | Teleports you up to 8 blocks in the direction you aim. |
| 8 | Star eye `star_eye` | 18 | 12 | `projectile_arcanique` | Place an eye within 12 blocks for 5s. Your next Arcane missile fires from the eye toward your crosshair at normal damage. |
| 10 | Mana shield `bouclier_de_mana` | 25 | 30 | — | 50% of the damage taken is absorbed by your mana (10s). |
| 13 | Dispel shell `dispel_shell` | 0 | 18 | `bouclier_de_mana` | End Mana shield for 1 mana per full second left, up to 6. Blocked during Reflux and for 1s after completion. |
| 16 | Refraction `refraction` | 24 | 12 | — | Bounce a beam once off a wall. Total range 16, first foe takes 8 base damage. |

### Pyromancer · `pyromancien`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Fireball `boule_de_feu` | 20 | 4 | — | Explodes on impact and sets nearby enemies on fire. |
| 25 | Draw Flame `draw_flame` | 16 | 15 | `boule_de_feu` | Aim at an enemy within 12 blocks ignited by your Fireball. Consume the fire to push up to two ordinary mobs within 2 blocks away by 2 blocks. Rain puts out the fire. Learn Undying Ember to use Draw Flame in the rain. |
| 30 | Meteor shower `pluie_de_meteores` | 60 | 45 | — | Rains 8 meteors on the targeted area. |
| 35 | Burning aura `aura_ardente` | 35 | 25 | — | Burns the enemies around you for 8 seconds. |
| 40 | Ember trail `ember_trail` | 28 | 26 | `aura_ardente` | End Burning aura to ignite up to 6 blocks of your recent path for 5s. Up to three foes take 7 on entry and 3 more after staying 2s. |

### Cryomancer · `cryomancien`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Frost nova `nova_de_givre` | 30 | 15 | — | Freezes and heavily slows the enemies around you. |
| 25 | Ice lance `lance_de_glace` | 15 | 3 | — | Fast projectile. x1.8 damage on a slowed or frozen target. |
| 30 | Thin ice `thin_ice` | 26 | 20 | — | Aim at ground within 12 blocks to lay a 5-block line for 5s. Ordinary mobs slide back 2 blocks on first crossing. |
| 35 | Frost seal `frost_seal` | 18 | 20 | `thin_ice` | Trade the ice line for a screen lasting its remaining time, at most 3s. Stops one ordinary mob arrow instead of sliding mobs. |
| 40 | Shatter frost `shatter_frost` | 32 | 20 | `nova_de_givre` | Consume your Frost nova slow within 12 blocks. Hit up to two other foes within 4 blocks for 7 each; eligible ordinary mobs are slowed for 2s. |

## Archer · `archer`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 1 | Piercing arrow `fleche_percante` | 15 | 6 | — | A gravity-free arrow that pierces 4 enemies. |
| 3 | Vault `vault` ↔ | 12 | 14 | — | Leap straight up to clear low obstacles. Gain Slow Falling for 2s. |
| 5 | Volley `volee` | 25 | 12 | — | Shoots 7 arrows in a fan. |
| 8 | Tether arrow `tether_arrow` | 16 | 14 | — | Tether an ordinary mob within 18 blocks to the impact point for 4s. If it strays over 3 blocks away, the rope pulls it back 2 blocks and snaps. |
| 10 | Backflip `bond_arriere` ↔ | 10 | 8 | — | Jumps back to put some distance between you. |
| 13 | Woodland step `woodland_step` ↔ | 10 | 12 | — | Strafe left or right to dodge 3 blocks on level ground. No gap crossing or Slow Falling. |
| 16 | Cut string `cut_string` | 18 | 16 | — | Keep an ordinary archer within sight, range 18. Nullify its next standard arrow within 3s. |

### Hunter · `chasseur`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Hunter's mark `marque_du_chasseur` | 15 | 15 | — | The target glows and takes +25% damage for 12s. |
| 25 | Bear trap `piege_a_loup` | 20 | 18 | — | Places a trap that roots and hurts the first enemy. |
| 30 | Move trap `move_trap` | 15 | 16 | `piege_a_loup` | Move an untriggered trap to visible ground within 10 blocks without refreshing its lifetime. |
| 35 | Trail snare `trail_snare` | 16 | 20 | `piege_a_loup`, `marque_du_chasseur` | Connect your trap to your marked target within 6 blocks of it. The first ordinary mob crossing in 4s trips it. No Reel net follow-up. |
| 40 | Reel net `reel_net` | 24 | 24 | `piege_a_loup`, `marque_du_chasseur` | Within 4s of your marked prey stepping into the trap, spend the mark for 9 damage and pull up to two nearby ordinary mobs 2 blocks toward the trap. |

### Ranger · `rodeur`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Arrow rain `pluie_de_fleches` | 45 | 30 | — | Five waves of six arrows, 3 base damage per arrow. Range 30. |
| 25 | Explosive arrow `fleche_explosive` | 30 | 15 | — | Explodes on impact (does not destroy blocks). |
| 30 | Wind shift `wind_shift` | 18 | 20 | `pluie_de_fleches` | Move remaining rain to visible ground within 6 blocks of the impact site, or preselect the third wave destination up to 3s ahead. Excludes Hold volley. |
| 35 | Hold volley `hold_volley` | 12 | 18 | `pluie_de_fleches` | Cast Arrow rain within 10s. Press Hold volley again within 3s of withholding waves four and five or lose them. Excludes Wind shift. |
| 40 | Pinning line `pinning_line` | 28 | 23 | `pluie_de_fleches` | Cast Arrow rain within 10s to alternate five waves between two 6-block lines. First crossing stops ordinary mobs for 0.8s. |

## Assassin · `assassin`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 1 | Shadow step `pas_de_l_ombre` ↔ | 20 | 10 | — | Appear behind your target, strike it and stun it for 1s. |
| 3 | Afterimage `afterimage` ↔ | 12 | 18 | — | Mark your spot. Cast again within 4s to return from up to 6 blocks away. Requires a clear path in the same room. |
| 5 | Vanish `disparition` | 25 | 30 | — | Invisibility and speed for 6s. Monsters lose your trail. |
| 8 | Tripwire `tripwire` ↔ | 12 | 14 | — | Step back 2 blocks and leave a 3-block wire. The first pursuer to cross within 4s stops for 1s. With Afterimage active, lay the wire along your return path instead of stepping back. |
| 10 | Poisoned blade `lame_empoisonnee` | 15 | 15 | — | Your next 3 attacks poison the target. |
| 13 | Sheath blade `sheath_blade` | 8 | 14 | `lame_empoisonnee` | Store remaining Poisoned blade charges for 4s. Press again to draw early. |
| 16 | Sever vein `sever_vein` | 16 | 12 | `lame_empoisonnee` | Remove your poison from a foe within 3 blocks. Deal 2 per full second left, up to 8. |

### Shadow · `ombre`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Shadow veil `voile_d_ombre` | 30 | 25 | — | Blinds and slows nearby enemies. |
| 25 | Execution `execution` | 25 | 12 | — | Damage increased by the target's missing health. |
| 30 | Borrow shadow `borrow_shadow` ↔ | 18 | 20 | `afterimage` | Spend an Afterimage within 6 blocks to land 3 blocks ahead of it in your facing direction. Light level must be 7 or less. |
| 35 | Snuff light `snuff_light` | 15 | 18 | `voile_d_ombre` | Mark an ordinary mob in Shadow veil for 5s. When it targets you or an ally again, it faces the center for 1s. Attacking early breaks the mark. |
| 40 | Rear guard `rear_guard` | 24 | 26 | `disparition` | End Vanish for a 3s decoy distracting up to three ordinary mobs within 5 blocks. A melee mob reaching it breaks it and takes 6 damage. |

### Duelist · `duelliste`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Parry `parade` | 10 | 6 | — | Cancels the next hit taken (1.5s) and strikes back. |
| 25 | Lunge `fente` ↔ | 15 | 7 | — | Leap forward and pierce through enemies. |
| 30 | Disarm turn `disarm_turn` | 16 | 15 | — | React within 0.6s when an approaching ordinary melee pursuer faces you and enters 3 blocks. Turn it away and prevent retargeting for 1s. |
| 35 | Slip past `slip_past` ↔ | 12 | 12 | `parade` | Spend an active Parry to sidestep beside a nearby pursuer by 2 blocks. No counter or Riposte path. |
| 40 | Riposte path `riposte_path` | 22 | 18 | `parade`, `fente` | Within 3s of parrying an ordinary basic attack, Lunge and retrace the path. Hit up to three foes once each for 7. |

## Cleric · `clerc`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 1 | Heal `soin` | 20 | 5 | — | Heals the targeted ally, or yourself. |
| 3 | Guiding light `guiding_light` | 12 | 6 | — | Send a holy flame up to 14 blocks, dealing 5 damage to the first enemy. If it reaches a wounded ally first, it heals 3 HP instead and stops. |
| 5 | Blessing `benediction` | 30 | 25 | — | Regeneration II for you and nearby allies. |
| 8 | Life line `life_line` | 20 | 18 | — | Link yourself or one ally within 10 blocks for 6s. The first hit from an ordinary mob restores half the HP lost, up to 5 HP. Fatal hits do not count. |
| 10 | Purify `purification` | 25 | 20 | — | Removes negative effects, fire and freezing from allies. |
| 13 | Share burden `share_burden` | 12 | 12 | — | Take poison or slowness from an ally within 10 blocks for up to 3s. You cannot take an effect you already have. |
| 16 | Overflow `overflow` | 18 | 18 | `soin` | Heal within 5s. Up to 4 excess HP go to the nearest other wounded ally within 5 blocks of the recipient. |

### Priest · `pretre`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Divine grace `grace_divine` | 60 | 45 | — | Large area heal and absorption for allies. |
| 25 | Holy light `lumiere_sacree` | 35 | 12 | — | Burst of light. x2.5 against the undead. |
| 30 | Prayer seal `prayer_seal` | 24 | 24 | — | Seal yourself or an ally within 10 blocks for 8s. The holder’s next successful melee hit heals them for 4. |
| 35 | Absolution `absolution` | 16 | 18 | `prayer_seal` | Trade the heal from your Prayer seal to extinguish or cure poison on its holder. Keep the seal if neither applies. |
| 40 | Dawn prayer `dawn_prayer` | 35 | 36 | `soin` | Heal within 5s. Budget 1.5× normal: primary target first at normal strength, then up to two others within 6 blocks by highest missing HP fraction. Excludes Overflow. |

### Druid · `druide`

| Lv | Skill · ID | Mana | CD (s) | Equip with | Effect |
|---:|---|---:|---:|---|---|
| 20 | Roots `racines` | 30 | 18 | — | Root nearby enemies and deal periodic damage for 4s. |
| 25 | Wild spirit `esprit_sauvage` | 45 | 50 | — | +8 max health, Strength and Resistance for 15s. |
| 30 | Seed drop `seed_drop` | 20 | 20 | `racines` | Cast during Roots. Once roots expire, a seed remains for 6s. The first ally entering receives 5 healing. |
| 35 | Sprout step `sprout_step` | 14 | 16 | `seed_drop` | Spend the seed instead of healing to pull up to two ordinary mobs within 3 blocks toward it by 2 blocks. |
| 40 | Branch wall `branch_wall` | 24 | 24 | `racines` | End Roots and its damage early. A 5-block hedge lasts 4s and stops up to two new pursuers for 1.5s each. |
