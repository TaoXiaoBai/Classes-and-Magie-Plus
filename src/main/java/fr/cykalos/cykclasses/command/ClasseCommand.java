package fr.cykalos.cykclasses.command;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.gui.ClassSelectGui;
import fr.cykalos.cykclasses.gui.ClassExitGui;
import fr.cykalos.cykclasses.gui.SkillsGui;
import fr.cykalos.cykclasses.gui.SubclassGui;
import fr.cykalos.cykclasses.model.ClassStats;
import fr.cykalos.cykclasses.model.RpgClass;
import fr.cykalos.cykclasses.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class ClasseCommand implements TabExecutor {

    private final CykClasses plugin;

    public ClasseCommand(CykClasses plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.messages().sendList(sender, "help");
                return true;
            }
            new ClassSelectGui(plugin, player).open();
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help", "aide" -> {
                plugin.messages().sendList(sender, "help");
                if (sender.hasPermission("cykclasses.admin")) {
                    plugin.messages().sendList(sender, "admin-help");
                }
            }
            case "info" -> info(sender, args);
            case "choisir", "choose" -> {
                Player player = requirePlayer(sender);
                if (player == null) return true;
                if (args.length < 2) {
                    new ClassSelectGui(plugin, player).open();
                    return true;
                }
                RpgClass rc = plugin.classes().find(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                if (rc == null || rc.isSubclass()) {
                    plugin.messages().send(sender, "unknown-class", Text.ph("class", args[1]));
                    return true;
                }
                plugin.classService().choose(player, rc);
            }
            case "sous-classe", "subclass", "evolution" -> {
                Player player = requirePlayer(sender);
                if (player == null) return true;
                if (!plugin.profiles().get(player).hasClass()) {
                    plugin.messages().send(player, "no-class");
                    return true;
                }
                if (args.length >= 2) {
                    RpgClass rc = plugin.classes().find(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                    if (rc == null || !rc.isSubclass()) {
                        plugin.messages().send(sender, "unknown-class", Text.ph("class", args[1]));
                        return true;
                    }
                    plugin.classService().chooseSubclass(player, rc);
                    return true;
                }
                new SubclassGui(plugin, player).open();
            }
            case "competences", "skills" -> {
                Player player = requirePlayer(sender);
                if (player == null) return true;
                if (!plugin.profiles().get(player).hasClass()) {
                    plugin.messages().send(player, "no-class");
                    return true;
                }
                new SkillsGui(plugin, player).open();
            }
            case "reset" -> {
                Player player = requirePlayer(sender);
                if (player == null) return true;
                ClassExitGui.request(plugin, player);
            }
            case "bar" -> bar(sender, args);
            case "admin" -> admin(sender, args);
            // Classes and Magie+: /class stats and /class tree (the bare /stats and /tree belong to other plugins)
            case "stats", "attributs", "attributes", "tree", "arbre", "talents" -> {
                String target = List.of("tree", "arbre", "talents").contains(sub) ? "arbre" : "attributs";
                org.bukkit.command.PluginCommand pc = plugin.getCommand(target);
                if (pc != null) {
                    pc.execute(sender, target, java.util.Arrays.copyOfRange(args, 1, args.length));
                }
            }
            case "quetes", "quests", "quete" -> {
                if (!plugin.modules().quests()) {
                    plugin.messages().send(sender, "module-disabled");
                } else {
                    new QuetesCommand(plugin).onCommand(sender, command, label, java.util.Arrays.copyOfRange(args, 1, args.length));
                }
            }
            case "titres", "titles", "titre" -> {
                if (!plugin.modules().titles()) {
                    plugin.messages().send(sender, "module-disabled");
                } else {
                    new TitresCommand(plugin).onCommand(sender, command, label, java.util.Arrays.copyOfRange(args, 1, args.length));
                }
            }
            default -> plugin.messages().sendList(sender, "help");
        }
        return true;
    }

    private void bar(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) return;
        var p = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (p == null || !p.hasClass()) {
            plugin.messages().send(player, "no-class");
            return;
        }
        if (args.length == 1) {
            new fr.cykalos.cykclasses.gui.BarGui(plugin, player).open();
            return;
        }
        int slot = parseInt(args, 2, 0) - 1;
        if (args.length == 10 && args[1].equalsIgnoreCase("apply")) {
            plugin.loadout().submit(player, java.util.Arrays.stream(args, 2, 10)
                    .map(id -> id.equals("-") ? "" : id).toList());
        } else if (args.length == 4 && args[1].equalsIgnoreCase("set")) {
            plugin.loadout().set(player, slot, args[3]);
        } else if (args.length == 3 && args[1].equalsIgnoreCase("clear")) {
            plugin.loadout().clear(player, slot);
        } else {
            plugin.messages().send(player, "loadout.usage");
        }
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player p) {
            return p;
        }
        plugin.messages().send(sender, "player-only");
        return null;
    }

    private void info(CommandSender sender, String[] args) {
        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                plugin.messages().send(sender, "player-not-found", Text.ph("player", args[1]));
                return;
            }
        } else if (sender instanceof Player p) {
            target = p;
        } else {
            plugin.messages().send(sender, "player-only");
            return;
        }
        PlayerProfile profile = plugin.profiles().get(target);
        RpgClass base = plugin.classes().get(profile.getClassId());
        RpgClass sub = plugin.classes().get(profile.getSubclassId());
        ClassStats s = plugin.stats().stats(profile);
        sender.sendMessage(plugin.messages().get("info-header", Text.ph("player", target.getName())));
        sender.sendMessage(plugin.messages().get("info-class", Text.ph("class", base == null ? "<gray>" + plugin.messages().raw("labels.none") : base.name)));
        sender.sendMessage(plugin.messages().get("info-subclass", Text.ph("subclass", sub == null ? "<gray>" + plugin.messages().raw("labels.none") : sub.name)));
        sender.sendMessage(plugin.messages().get("info-level",
                Text.ph("level", profile.getLevel()),
                Text.ph("xp", Text.format(Math.floor(profile.getXp()))),
                Text.ph("xp_required", Text.format(plugin.levels().xpRequired(profile.getLevel())))));
        sender.sendMessage(plugin.messages().get("info-mana",
                Text.ph("mana", (int) profile.getMana()),
                Text.ph("max_mana", (int) plugin.stats().maxMana(profile)),
                Text.ph("regen", Text.format(s.regen(profile.getLevel())))));
        sender.sendMessage(plugin.messages().get("info-stats",
                Text.ph("melee", Text.percent(s.meleeDamage)),
                Text.ph("ranged", Text.percent(s.rangedDamage)),
                Text.ph("magic", Text.percent(s.magicDamage)),
                Text.ph("taken", Text.percent(s.damageTaken))));
    }

    /** English names of the admin actions → internal name. */
    static String adminAlias(String action) {
        String a = action.toLowerCase(Locale.ROOT);
        return switch (a) {
            case "weakness" -> "faiblesse";
            case "gem" -> "gemme";
            case "releaseunique" -> "libererunique";
            case "quest", "quests", "quetes" -> "quete";
            case "title", "titles", "titres" -> "titre";
            default -> a;
        };
    }

    /** Name suggested by tab completion: the displayed name (without spaces) in English, the id in French. */
    private static String completionName(RpgClass c) {
        String plain = Text.plain(c.name).toLowerCase(Locale.ROOT);
        return fr() || plain.contains(" ") ? c.id : plain;
    }

    private static boolean fr() {
        return fr.cykalos.cykclasses.config.ConfigFiles.french();
    }

    private void trial(CommandSender sender, String[] args) {
        if (!(sender instanceof Player || sender instanceof org.bukkit.command.ConsoleCommandSender)) {
            plugin.messages().send(sender, "no-permission");
            return;
        }
        if (args.length != 5 || !(args[2].equalsIgnoreCase("grant") || args[2].equalsIgnoreCase("revoke"))) {
            sender.sendMessage("用法：class admin trial grant|revoke 玩家名 基础职业编号");
            return;
        }
        boolean grant = args[2].equalsIgnoreCase("grant");
        Player target = Bukkit.getPlayerExact(args[3]);
        PlayerProfile p = target == null ? null : plugin.profiles().getIfLoaded(target.getUniqueId());
        RpgClass base = plugin.classes().get(args[4]);
        if (p == null || base == null || base.isSubclass() || !base.id.equals(p.getClassId())
                || (grant && (p.getLevel() < 20 || p.getSubclassId() != null))) {
            sender.sendMessage("未更改。请核对旅人是否在线、当前战斗职业、等级和进阶情况。");
            return;
        }
        p.setTrialPassed(grant);
        plugin.profiles().saveAsync(p, grant);
        plugin.getLogger().info("Trial " + args[2] + " by " + sender.getName() + " for " + p.getUuid() + " " + base.id);
        sender.sendMessage("试炼记录已提交保存。请核对通过状态。");
    }

    private void admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("cykclasses.admin")) {
            plugin.messages().send(sender, "no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.messages().sendList(sender, "admin-help");
            return;
        }
        args[1] = adminAlias(args[1]);
        String action = args[1];
        if (action.equals("trial")) {
            trial(sender, args);
            return;
        }
        // /classe admin quete <player> <start|complete|reset|resetall> [id]
        if (action.equals("quete") || action.equals("quetes")) {
            new QuetesCommand(plugin).admin(sender, java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        // /classe admin titre <player> <give|take|reset> [id] · /classe admin titre liberer <id>
        if (action.equals("titre") || action.equals("titres")) {
            new TitresCommand(plugin).admin(sender, java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        if (action.equals("libererunique")) {
            if (args.length < 3) {
                plugin.messages().sendList(sender, "admin-help");
            } else if (plugin.gear().releaseUnique(args[2])) {
                plugin.messages().send(sender, "admin-done");
            } else {
                plugin.messages().send(sender, "forge.unique-not-taken");
            }
            return;
        }
        if (action.equals("reload")) {
            plugin.reload();
            plugin.messages().send(sender, "reloaded",
                    Text.ph("classes", plugin.classes().all().size()),
                    Text.ph("skills", plugin.classes().skillCount()));
            return;
        }
        if (args.length < 3) {
            plugin.messages().sendList(sender, "admin-help");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            plugin.messages().send(sender, "player-not-found", Text.ph("player", args[2]));
            return;
        }
        PlayerProfile profile = plugin.profiles().get(target);
        switch (action) {
            case "barlock" -> {
                if (args.length < 4 || !(args[3].equalsIgnoreCase("on") || args[3].equalsIgnoreCase("off"))) {
                    plugin.messages().send(sender, "loadout.lock-usage");
                    return;
                }
                boolean enable = args[3].equalsIgnoreCase("on");
                String reason = args.length > 4 ? String.join(" ", java.util.Arrays.copyOfRange(args, 4, args.length))
                        : Text.plain(plugin.messages().raw("loadout.locked"));
                plugin.loadout().lock(target.getUniqueId(), enable ? reason : null);
                if (!enable) plugin.runtime().clear(target);
                plugin.messages().send(sender, "admin-done");
            }
            case "setlevel" -> {
                int level = parseInt(args, 3, 1);
                plugin.levels().setLevel(target, level);
                plugin.messages().send(sender, "admin-set-level", Text.ph("player", target.getName()), Text.ph("level", profile.getLevel()));
            }
            case "addxp" -> {
                double xp = parseInt(args, 3, 0);
                plugin.levels().addXp(target, xp);
                plugin.messages().send(sender, "admin-add-xp", Text.ph("player", target.getName()), Text.ph("xp", Text.format(xp)));
            }
            case "setclass" -> {
                if (args.length < 4) {
                    plugin.messages().sendList(sender, "admin-help");
                    return;
                }
                RpgClass rc = plugin.classes().get(args[3]);
                if (rc == null) {
                    plugin.messages().send(sender, "unknown-class", Text.ph("class", args[3]));
                    return;
                }
                plugin.classService().apply(target, profile, rc, true);
                plugin.getLogger().info("Forced class by " + sender.getName() + " for " + profile.getUuid() + " " + rc.id);
                plugin.messages().send(sender, "admin-set-class", Text.ph("player", target.getName()), Text.ph("class", rc.name));
            }
            case "reset" -> {
                plugin.classService().reset(target, true);
                profile.setLastReset(0);
                plugin.messages().send(sender, "admin-reset", Text.ph("player", target.getName()));
            }
            case "setrace" -> {
                var race = args.length > 3 ? plugin.content().race(args[3]) : null;
                if (race == null) {
                    plugin.messages().send(sender, "unknown-class", Text.ph("class", args.length > 3 ? args[3] : "?"));
                    return;
                }
                profile.setRaceId(race.id());
                plugin.stats().apply(target);
                plugin.messages().send(sender, "admin-done");
            }
            case "resetrace" -> {
                profile.setRaceId(null);
                plugin.stats().apply(target);
                plugin.character().continueCreation(target);
                plugin.messages().send(sender, "admin-done");
            }
            case "faiblesse" -> {
                // /classe admin faiblesse <player> <reset|add|remove> [id]
                String op = args.length > 3 ? args[3].toLowerCase(Locale.ROOT) : "";
                if (op.equals("reset")) {
                    plugin.character().resetWeaknesses(target);
                    plugin.character().continueCreation(target);
                } else if ((op.equals("add") || op.equals("remove")) && args.length > 4) {
                    if (!plugin.character().setWeakness(target, args[4], op.equals("add"))) {
                        plugin.messages().send(sender, "unknown-class", Text.ph("class", args[4]));
                        return;
                    }
                } else {
                    plugin.messages().sendList(sender, "admin-help");
                    return;
                }
                plugin.messages().send(sender, "admin-done");
            }
            case "resettraits" -> {
                plugin.character().resetTraits(target);
                plugin.character().continueCreation(target);
                plugin.messages().send(sender, "admin-done");
            }
            case "setjob" -> {
                var job = args.length > 3 ? plugin.content().job(args[3]) : null;
                profile.setJobId(job == null ? null : job.id());
                profile.setJobPromptDone(true);
                plugin.stats().apply(target);
                plugin.messages().send(sender, "admin-done");
            }
            case "addpoints" -> {
                // /classe admin addpoints <player> <competences|skills|stats> <n>
                String type = args.length > 3 ? args[3].toLowerCase(Locale.ROOT) : "";
                int n = parseInt(args, 4, 1);
                if (type.startsWith("comp") || type.startsWith("skill") || type.startsWith("arbre")) {
                    profile.setBonusSkillPoints(profile.getBonusSkillPoints() + n);
                } else {
                    profile.setBonusAttributePoints(profile.getBonusAttributePoints() + n);
                }
                plugin.messages().send(sender, "admin-done");
            }
            case "resettree" -> {
                plugin.character().resetTree(target, true);
                plugin.messages().send(sender, "admin-done");
            }
            case "resetstats" -> {
                plugin.character().resetAttributes(target, true);
                plugin.messages().send(sender, "admin-done");
            }
            case "kit" -> {
                String cls = args.length > 3 ? args[3] : profile.getClassId();
                profile.kitsReceived().remove(cls == null ? "" : cls.toLowerCase(Locale.ROOT));
                plugin.character().giveKit(target, cls);
                plugin.messages().send(sender, "admin-done");
            }
            case "gemme" -> {
                var gem = args.length > 3 ? plugin.gear().gems().get(args[3].toLowerCase(Locale.ROOT)) : null;
                if (gem == null) {
                    plugin.messages().send(sender, "unknown-class", Text.ph("class", args.length > 3 ? args[3] : "?"));
                    return;
                }
                // /classe admin gemme <player> <id> [n] [rarity] [purity]: raw without a rarity, cut otherwise
                var stack = args.length > 5
                        ? plugin.gear().createGem(gem, parseInt(args, 4, 1), args[5].toUpperCase(Locale.ROOT), parseInt(args, 6, 100))
                        : plugin.gear().createRawGem(gem, parseInt(args, 4, 1));
                target.getInventory().addItem(stack);
                plugin.messages().send(sender, "admin-done");
            }
            case "gear" -> {
                // Classes and Magie+: /classe admin gear <player> <hand|head|chest|legs|feet|offhand|<index>> <forge <rarity>|loot <rarity>|reroll|socket|plus <n>|req <n>|refresh|stats>
                // Called by the town scripts (Denizen) for MythicMobs gear: quality, reroll, upgrade level, required tier.
                if (args.length < 5) {
                    plugin.messages().sendList(sender, "admin-help");
                    return;
                }
                String op = args[4].toLowerCase(Locale.ROOT);
                if (op.equals("stats")) {
                    // recalculates the player's stats (after a rank permission changed)
                    plugin.stats().apply(target);
                    sender.sendMessage("GEAR_OK stats");
                    return;
                }
                // slot: hand|head|chest|legs|feet|offhand, or a number = inventory index (0-8 hotbar, 9-35 backpack)
                int index = parseInt(args, 3, -1);
                org.bukkit.inventory.EquipmentSlot slot = switch (args[3].toLowerCase(Locale.ROOT)) {
                    case "head" -> org.bukkit.inventory.EquipmentSlot.HEAD;
                    case "chest" -> org.bukkit.inventory.EquipmentSlot.CHEST;
                    case "legs" -> org.bukkit.inventory.EquipmentSlot.LEGS;
                    case "feet" -> org.bukkit.inventory.EquipmentSlot.FEET;
                    case "offhand" -> org.bukkit.inventory.EquipmentSlot.OFF_HAND;
                    default -> org.bukkit.inventory.EquipmentSlot.HAND;
                };
                var item = index >= 0 ? target.getInventory().getItem(index) : target.getInventory().getItem(slot);
                if (item == null || item.getType().isAir()) {
                    sender.sendMessage("GEAR_FAIL empty");
                    return;
                }
                boolean ok = true;
                switch (op) {
                    case "forge", "loot" -> {
                        if (args.length < 6) {
                            sender.sendMessage("GEAR_FAIL rarity");
                            return;
                        }
                        item = plugin.gear().forge(item, target, plugin.jobs().level(profile), args[5]);
                        if (op.equals("loot")) {
                            plugin.gear().clearCrafter(item);
                        }
                        ok = plugin.gear().isGear(item);
                    }
                    case "reroll" -> ok = plugin.gear().reroll(item);
                    case "socket" -> {
                        // the cut gem is in the off hand; one is used up when it fits
                        var gemStack = target.getInventory().getItemInOffHand();
                        var res = plugin.gear().socket(item, gemStack.asOne());
                        ok = res == fr.cykalos.cykclasses.service.GearService.SocketResult.OK;
                        if (ok) {
                            gemStack.setAmount(gemStack.getAmount() - 1);
                            target.getInventory().setItemInOffHand(gemStack.getAmount() > 0 ? gemStack : null);
                        } else {
                            op = "socket " + res.name();
                        }
                    }
                    case "plus" -> plugin.gear().setPlus(item, parseInt(args, 5, 0));
                    case "req" -> plugin.gear().setReq(item, parseInt(args, 5, 0));
                    case "refresh" -> plugin.gear().refreshLore(item);
                    default -> ok = false;
                }
                if (index >= 0) {
                    target.getInventory().setItem(index, item);
                } else {
                    target.getInventory().setItem(slot, item);
                }
                plugin.stats().apply(target);
                sender.sendMessage(ok ? "GEAR_OK " + op : "GEAR_FAIL " + op);
            }
            case "forge" -> {
                // /classe admin forge <player> <rarity>: applies a rarity to the item in hand (testing)
                var hand = target.getInventory().getItemInMainHand();
                if (hand.getType().isAir() || args.length < 4) {
                    plugin.messages().sendList(sender, "admin-help");
                    return;
                }
                target.getInventory().setItemInMainHand(plugin.gear().forge(hand, target, plugin.jobs().level(profile), args[3]));
                plugin.stats().apply(target);
                plugin.messages().send(sender, "admin-done");
            }
            case "jobxp" -> {
                var job = plugin.content().job(profile.getJobId());
                if (job == null) {
                    plugin.messages().send(sender, "job.none");
                    return;
                }
                plugin.jobs().addXp(target, profile, job, parseInt(args, 3, 100));
                plugin.messages().send(sender, "admin-done");
            }
            case "resetspec" -> {
                if (profile.getJobId() != null) {
                    profile.setJobSpec(profile.getJobId(), null);
                    plugin.stats().apply(target);
                }
                plugin.messages().send(sender, "admin-done");
            }
            case "setjoblevel" -> {
                if (profile.getJobId() == null) {
                    plugin.messages().send(sender, "job.none");
                    return;
                }
                profile.setJobLevel(profile.getJobId(), Math.min(plugin.jobs().maxLevel(), parseInt(args, 3, 1)));
                profile.setJobXp(profile.getJobId(), 0);
                plugin.messages().send(sender, "admin-done");
            }
            case "mana" -> {
                profile.setMana(plugin.stats().maxMana(profile));
                profile.clearCooldowns();
                plugin.messages().send(sender, "admin-mana", Text.ph("player", target.getName()));
            }
            default -> plugin.messages().sendList(sender, "admin-help");
        }
    }

    private int parseInt(String[] args, int index, int def) {
        if (args.length <= index) {
            return def;
        }
        try {
            return Integer.parseInt(args[index]);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> options = new ArrayList<>();
        String first = args[0].toLowerCase(Locale.ROOT);
        if (args.length >= 2 && List.of("tree", "arbre", "talents", "stats", "attributs", "attributes").contains(first)) {
            String target = List.of("tree", "arbre", "talents").contains(first) ? "arbre" : "attributs";
            var pc = plugin.getCommand(target);
            return pc == null ? List.of() : pc.tabComplete(sender, target, java.util.Arrays.copyOfRange(args, 1, args.length));
        }
        if (args.length >= 2 && first.equals("admin")) {
            args = args.clone();
            args[1] = adminAlias(args[1]);
        }
        if (args.length >= 2 && List.of("quetes", "quests", "quete").contains(first)) {
            return new QuetesCommand(plugin).onTabComplete(sender, command, alias, java.util.Arrays.copyOfRange(args, 1, args.length));
        }
        if (args.length >= 2 && List.of("titres", "titles", "titre").contains(first)) {
            return new TitresCommand(plugin).onTabComplete(sender, command, alias, java.util.Arrays.copyOfRange(args, 1, args.length));
        }
        if (args.length >= 3 && first.equals("admin") && List.of("quete", "quetes").contains(args[1].toLowerCase(Locale.ROOT))) {
            return new QuetesCommand(plugin).adminTab(java.util.Arrays.copyOfRange(args, 1, args.length));
        }
        if (args.length >= 3 && first.equals("admin") && List.of("titre", "titres").contains(args[1].toLowerCase(Locale.ROOT))) {
            return new TitresCommand(plugin).adminTab(java.util.Arrays.copyOfRange(args, 1, args.length));
        }
        if (args.length == 1) {
            options.add("bar");
            options.addAll(fr() ? List.of("aide", "info", "choisir", "sous-classe", "competences", "reset")
                    : List.of("help", "info", "choose", "subclass", "skills", "reset"));
            if (plugin.modules().attributes()) {
                options.add(fr() ? "attributs" : "stats");
            }
            if (plugin.modules().skillTree()) {
                options.add(fr() ? "arbre" : "tree");
            }
            if (plugin.modules().quests()) {
                options.add(fr() ? "quetes" : "quests");
            }
            if (plugin.modules().titles()) {
                options.add(fr() ? "titres" : "titles");
            }
            if (sender.hasPermission("cykclasses.admin")) {
                options.add("admin");
            }
        } else if (first.equals("bar") && sender instanceof Player player) {
            var p = plugin.profiles().getIfLoaded(player.getUniqueId());
            if (p == null || !p.hasClass()) return List.of();
            if (args.length == 2) options.addAll(List.of("set", "clear", "apply"));
            boolean apply = args[1].equalsIgnoreCase("apply");
            if (!apply && args.length == 3) for (int i = 1; i <= 8; i++) options.add(String.valueOf(i));
            if (apply && args.length >= 3 && args.length <= 10 || args.length == 4 && args[1].equalsIgnoreCase("set")) {
                if (apply) options.add("-");
                plugin.skills().skillsOf(p).stream().filter(s -> p.getLevel() >= s.unlockLevel).forEach(s -> options.add(s.id));
            }
        } else if (args.length == 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "choisir", "choose" -> plugin.classes().baseClasses().forEach(c -> options.add(completionName(c)));
                case "sous-classe", "subclass", "evolution" -> {
                    if (sender instanceof Player p) {
                        RpgClass base = plugin.classes().get(plugin.profiles().get(p).getClassId());
                        if (base != null) {
                            base.subclasses().values().forEach(c -> options.add(completionName(c)));
                        }
                    }
                }
                case "info" -> Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
                case "admin" -> {
                    if (sender.hasPermission("cykclasses.admin")) {
                        options.addAll(List.of("barlock", "setlevel", "addxp", "setclass", "reset", "mana", "reload", "setrace",
                                "resetrace", "resettraits", "setjob", "addpoints", "resettree", "resetstats", "kit", "forge", "gear",
                                "jobxp", "setjoblevel", "resetspec"));
                        options.addAll(fr() ? List.of("gemme", "libererunique", "faiblesse", "quete", "titre")
                                : List.of("gem", "releaseunique", "weakness", "quest", "title"));
                    }
                }
                default -> {
                }
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("admin")) {
            if (args[1].equalsIgnoreCase("libererunique")) {
                options.addAll(plugin.gear().uniqueTaken().keySet());
            } else {
                Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
            }
        } else if (args.length == 4 && args[0].equalsIgnoreCase("admin")) {
            switch (args[1].toLowerCase(Locale.ROOT)) {
                case "barlock" -> options.addAll(List.of("on", "off"));
                case "setclass", "kit" -> plugin.classes().all().forEach(c -> options.add(c.id));
                case "setrace" -> plugin.content().races().forEach(r -> options.add(r.id()));
                case "setjob" -> plugin.content().jobs().forEach(j -> options.add(j.id()));
                case "addpoints" -> options.addAll(List.of(fr() ? "competences" : "skills", "stats"));
                case "gemme" -> options.addAll(plugin.gear().gems().keySet());
                case "forge" -> plugin.gear().rarities().forEach(r -> options.add(r.id().toLowerCase(Locale.ROOT)));
                case "faiblesse" -> options.addAll(List.of("reset", "add", "remove"));
                default -> {
                }
            }
        } else if (args.length == 5 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("faiblesse")) {
            plugin.content().weaknesses().forEach(w -> options.add(w.id()));
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(last)).collect(Collectors.toList());
    }
}
