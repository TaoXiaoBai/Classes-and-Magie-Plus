package fr.cykalos.cykclasses.command;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.gui.SkillsGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * /competence <id|number> — useful for macros and key bindings.
 */
public final class CompetenceCommand implements TabExecutor {

    private final CykClasses plugin;

    public CompetenceCommand(CykClasses plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!plugin.profiles().get(player).hasClass()) {
            plugin.messages().send(player, "no-class");
            return true;
        }
        if (args.length == 0) {
            new SkillsGui(plugin, player).open();
            return true;
        }
        try {
            int slot = Integer.parseInt(args[0]);
            plugin.skills().castSlot(player, slot - 1);
        } catch (NumberFormatException e) {
            plugin.skills().cast(player, args[0]);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1 || !(sender instanceof Player player)) {
            return List.of();
        }
        List<String> ids = new ArrayList<>();
        var p = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (p == null) return List.of();
        for (int i = 0; i < 8; i++) {
            String id = plugin.loadout().id(p, i);
            if (!id.isEmpty()) {
                ids.add(id);
                ids.add(String.valueOf(i + 1));
            }
        }
        String last = args[0].toLowerCase(Locale.ROOT);
        return ids.stream().filter(i -> i.startsWith(last)).collect(Collectors.toList());
    }
}
