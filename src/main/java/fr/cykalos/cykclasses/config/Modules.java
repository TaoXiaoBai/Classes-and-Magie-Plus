package fr.cykalos.cykclasses.config;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * Modules that can be toggled in config.yml → modules. A disabled module disappears from the game:
 * creation step skipped, command unavailable, no effect on stats.
 */
public final class Modules {

    private boolean races = true;
    private boolean traits = true;
    private boolean weaknesses = true;
    private boolean jobs = true;
    private boolean skillTree = true;
    private boolean attributes = true;
    private boolean parties = true;
    private boolean forge = true;
    private boolean gems = true;
    private boolean kits = true;
    private boolean itemRestrictions = true;
    private boolean quests = true;
    private boolean titles = true;

    public void load(FileConfiguration c) {
        races = c.getBoolean("modules.races", true);
        traits = c.getBoolean("modules.traits", true);
        weaknesses = c.getBoolean("modules.weaknesses", true);
        jobs = c.getBoolean("modules.jobs", true);
        skillTree = c.getBoolean("modules.skill-tree", true);
        attributes = c.getBoolean("modules.attributes", true);
        parties = c.getBoolean("modules.parties", true);
        forge = c.getBoolean("modules.forge", true);
        gems = c.getBoolean("modules.gems", true);
        kits = c.getBoolean("modules.kits", true);
        itemRestrictions = c.getBoolean("modules.item-restrictions", true);
        quests = c.getBoolean("modules.quests", true);
        titles = c.getBoolean("modules.titles", true);
    }

    public boolean races() { return races; }
    public boolean traits() { return traits; }
    public boolean weaknesses() { return weaknesses; }
    public boolean jobs() { return jobs; }
    public boolean skillTree() { return skillTree; }
    public boolean attributes() { return attributes; }
    public boolean parties() { return parties; }
    public boolean forge() { return forge; }
    public boolean gems() { return gems; }
    public boolean kits() { return kits; }
    public boolean itemRestrictions() { return itemRestrictions; }
    public boolean quests() { return quests; }
    public boolean titles() { return titles; }

    /** Module linked to a command (null = always available). */
    public boolean commandEnabled(String command) {
        return switch (command) {
            case "race" -> races;
            case "traits" -> traits;
            case "faiblesses" -> weaknesses;
            case "metier" -> jobs;
            case "arbre" -> skillTree;
            case "attributs" -> attributes;
            case "groupe", "gc" -> parties;
            case "quetes" -> quests;
            case "titres" -> titles;
            default -> true;
        };
    }
}
