package fr.cykalos.cykclasses.command;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.content.Race;
import fr.cykalos.cykclasses.content.Trait;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.gui.AttributesGui;
import fr.cykalos.cykclasses.gui.JobGui;
import fr.cykalos.cykclasses.gui.RaceGui;
import fr.cykalos.cykclasses.gui.SkillTreeGui;
import fr.cykalos.cykclasses.gui.TraitsGui;
import fr.cykalos.cykclasses.gui.WeaknessGui;
import fr.cykalos.cykclasses.util.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * /race, /traits, /faiblesses, /metier, /arbre, /stats.
 */
public final class CharacterCommand implements TabExecutor {

    private final CykClasses plugin;

    public CharacterCommand(CykClasses plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        boolean tree = command.getName().equalsIgnoreCase("arbre");
        if (args.length > 0 && (tree && args[0].equalsIgnoreCase("invest")
                || command.getName().equalsIgnoreCase("attributs") && args[0].equalsIgnoreCase("add"))) {
            allocate(player, tree, args);
            return true;
        }
        PlayerProfile p = plugin.profiles().get(player);
        if (!p.hasClass()) {
            plugin.messages().send(player, "no-class");
            return true;
        }
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "race" -> {
                Race race = plugin.content().race(p.getRaceId());
                if (race == null || plugin.getConfig().getBoolean("character.race-can-change", false)) {
                    new RaceGui(plugin, player).open();
                } else {
                    plugin.messages().send(player, "race.current", Text.ph("race", race.name()));
                }
            }
            case "traits" -> {
                if (sub.equals("relancer") || sub.equals("reroll")) {
                    plugin.character().rerollTraits(player);
                    listTraits(player, p);
                    return true;
                }
                if (!p.isTraitsRolled()) {
                    plugin.character().rollTraits(player, p, false);
                }
                new TraitsGui(plugin, player).open();
            }
            case "faiblesses" -> {
                if (sub.equals("relancer") || sub.equals("reroll")) {
                    plugin.character().rerollWeaknesses(player);
                }
                if (!p.isWeaknessesRolled()) {
                    plugin.character().rollWeaknesses(player, p, false);
                }
                new WeaknessGui(plugin, player).open();
            }
            case "metier" -> new JobGui(plugin, player).open();
            case "arbre" -> {
                if (sub.equals("reset")) {
                    plugin.character().resetTree(player, false);
                    return true;
                }
                new SkillTreeGui(plugin, player, 0).open();
            }
            case "attributs" -> {
                if (sub.equals("reset")) {
                    plugin.character().resetAttributes(player, false);
                    return true;
                }
                new AttributesGui(plugin, player).open();
            }
            default -> {
            }
        }
        return true;
    }

    // Module gating is shared with the GUI commands in CykClasses.registerCommand.
    private void allocate(Player player, boolean tree, String[] args) {
        PlayerProfile p = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (p == null || !p.hasClass()) {
            plugin.messages().send(player, "no-class");
            return;
        }
        if (args.length == 3) {
            if (tree) {
                for (var t : plugin.stats().treesOf(p)) {
                    if (!t.classId().equalsIgnoreCase(args[1])) continue;
                    var node = t.nodes().get(args[2].toLowerCase(Locale.ROOT));
                    if (node == null) break;
                    if (plugin.character().invest(player, t, node)) plugin.messages().send(player, "admin-done");
                    return;
                }
            } else {
                var attr = plugin.content().attribute(args[1]);
                if (attr != null && (args[2].equals("1") || args[2].equals("5"))) {
                    if (plugin.character().addAttribute(player, attr, Integer.parseInt(args[2]))) {
                        plugin.messages().send(player, "admin-done");
                    }
                    return;
                }
            }
        }
        plugin.messages().send(player, tree ? "tree-usage" : "stats-usage");
    }

    private void listTraits(Player player, PlayerProfile p) {
        for (String id : p.getTraits()) {
            Trait t = plugin.content().trait(id);
            if (t != null) {
                player.sendMessage(Text.mm("<gray>• </gray>" + t.name() + " <dark_gray>(" + Text.plain(t.rarity().label()) + ")"));
            }
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        boolean tree = command.getName().equalsIgnoreCase("arbre");
        if (args.length > 0 && (tree || command.getName().equalsIgnoreCase("attributs"))) {
            if (!(sender instanceof Player player)) return List.of();
            var p = plugin.profiles().getIfLoaded(player.getUniqueId());
            String action = tree ? "invest" : "add";
            List<String> options = new java.util.ArrayList<>();
            if (args.length == 1) options.add("reset");
            if (p != null && p.hasClass()) {
                if (args.length == 1) options.add(action);
                else if (args[0].equalsIgnoreCase(action)) {
                    if (tree) {
                        for (var t : plugin.stats().treesOf(p)) {
                            if (args.length == 2) options.add(t.classId());
                            if (args.length == 3 && t.classId().equalsIgnoreCase(args[1])) options.addAll(t.nodes().keySet());
                        }
                    } else if (args.length == 2) {
                        plugin.content().attributes().forEach(a -> options.add(a.id()));
                    } else if (args.length == 3 && plugin.content().attribute(args[1]) != null) {
                        options.addAll(List.of("1", "5"));
                    }
                }
            }
            String last = args[args.length - 1].toLowerCase(Locale.ROOT);
            return options.stream().filter(o -> o.startsWith(last)).toList();
        }
        if (args.length != 1) {
            return List.of();
        }
        return switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "traits", "faiblesses" -> List.of(fr.cykalos.cykclasses.config.ConfigFiles.french() ? "relancer" : "reroll");
            default -> List.of();
        };
    }
}
