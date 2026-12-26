<p align="center"><img src="icon.png" width="128" alt="Classes and Magie"></p>

# Classes and Magie+ · 中古小镇

**[简体中文指南](ZH-Home.md)** · **[English guide](EN-Home.md)** · Français (référence historique ci-dessous)

[职业与路线](ZH-Classes.md) · [技能一览](ZH-Skills.md) · [命令](ZH-Commands.md) · [安装与构建](ZH-Installation.md) · [与上游的差异](ZH-Differences.md)

> **Branche Plus, Paper 26.3 uniquement.** Les pages françaises décrivent la version originale de Cykalos. Pour les 85 compétences, les prérequis des épreuves et les commandes de cette branche, consulter les guides anglais ou chinois. La publication du wiki est manuelle.

## Parcours d'un joueur

1. **Classe** (`/classe`) : Guerrier, Mage, Archer, Assassin, Clerc → kit de départ. Une fois la classe choisie, `/classe` ouvre le menu du personnage (classe, race, traits, faiblesses, métier, arbre, attributs, titres, quêtes).
2. **Race** (`/race`) : bonus, faiblesses, et malus si la race ne convient pas à la classe.
3. **Traits** (`/traits`) : 3 traits tirés au hasard, relances limitées, traits uniques.
4. **Faiblesses** (`/faiblesses`) : imposées par la race ou la classe, ou tirées au hasard selon elles.
5. **Métier** (`/metier`) : un seul métier, qui débloque des actions et des recettes par niveau.
6. Progression : niveaux de classe, **sous-classe**, **arbre** (`/arbre`), **attributs** (`/stats`), **spécialisation** de métier au niveau 20.
7. **Titres** (`/titres`) débloqués par les actions du joueur, affichés au-dessus de la tête, avec ou sans effets.
8. **Quêtes** (`/quetes`), toutes facultatives : tutoriel proposé à la fin de la création, histoire principale, quêtes de classe, annexes et secrètes.

Les étapes de création ne peuvent pas être sautées en fermant le menu (il se rouvre), et les traits et faiblesses tirés restent à valider après une déconnexion. Fermer le menu du métier revient à « choisir plus tard ». Un joueur mort pendant la création retrouve l'étape en cours à sa réapparition. Désactivable avec `force-class-selection: false`.

Pendant la création, le joueur est **protégé** : il ne subit aucun dégât, les monstres l'ignorent et il ne peut pas attaquer (`creation-protection: false` pour désactiver).

## Pages

| Page | Contenu |
|---|---|
| [Installation](Installation.md) | Prérequis, plugins compatibles, fichiers de configuration |
| [Classes](Classes.md) | Classes, sous-classes, stats, faiblesses, conditions |
| [Compétences et mana](Compétences-et-mana.md) | Barre de compétences, mana, types de compétences, MythicMobs |
| [Niveaux et XP](Niveaux-et-XP.md) | Courbe d'XP, XP par monstre |
| [Races et traits](Races-et-traits.md) | Races, malus de classe, traits et traits uniques |
| [Faiblesses](Faiblesses.md) | Toutes les faiblesses : imposées, aléatoires, conditions |
| [Progression](Progression.md) | Arbre de compétences et attributs |
| [Titres](Titres.md) | Raretés, titres uniques et secrets, conditions, effets, affichage |
| [Quêtes](Quêtes.md) | Tutoriel, histoire, quêtes de classe, annexes et secrètes, journal, panneau de suivi |
| [Métiers](Métiers.md) | Métiers, restrictions, niveaux, recettes, spécialisations |
| [Forge](Forge.md) | Raretés, stats aléatoires, objets uniques |
| [Gemmes et joaillerie](Gemmes-et-joaillerie.md) | Gemmes brutes, taille, rareté, pureté, incrustation |
| [Objets](Objets.md) | Kits de départ, restrictions d'objets, objets custom |
| [Groupes et chat](Groupes-et-chat.md) | Groupes, règles, chat de groupe |
| [HUD](HUD.md) | Dégâts flottants, PV des cibles, XP |
| [Commandes](Commandes.md) | Commandes, permissions, placeholders, API |
| [Limites](Limites.md) | Ce que le plugin ne fait pas |

## Ordre de calcul des statistiques

Les statistiques finales d'un joueur s'additionnent ou se multiplient dans cet ordre :

`classe (+ sous-classe) → race → malus race/classe → traits → faiblesses → métier → spécialisation → titre équipé → attributs → arbre → équipement forgé et gemmes`

Les valeurs « additives » (PV, mana, armure…) s'ajoutent ; les multiplicateurs (dégâts, dégâts subis) se multiplient.
