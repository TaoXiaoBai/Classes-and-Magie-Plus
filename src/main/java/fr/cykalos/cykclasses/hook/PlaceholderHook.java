package fr.cykalos.cykclasses.hook;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.gui.AttributesGui;
import fr.cykalos.cykclasses.gui.SubclassGui;
import fr.cykalos.cykclasses.model.RpgClass;
import fr.cykalos.cykclasses.party.Party;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.util.Text;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * PlaceholderAPI placeholders %cykclasses_<name>% (class, subclass, race, job, level, mana, traits, weaknesses,
 * titles, quests…): see the "Commands" page of the wiki for the full list.
 */
public final class PlaceholderHook extends PlaceholderExpansion {

    private final CykClasses plugin;

    public PlaceholderHook(CykClasses plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "cykclasses";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Cykalos";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }
        String lower = params.toLowerCase();
        // Party placeholders do not need the class profile (they work for players without a class too)
        if (lower.startsWith("party_") && !lower.equals("party_chat")) {
            return party(player, lower);
        }
        PlayerProfile profile = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (profile == null) {
            return "";
        }
        RpgClass base = plugin.classes().get(profile.getClassId());
        RpgClass effective = plugin.classes().effective(profile);
        return switch (lower) {
            case "effective_id" -> effective == null ? "" : effective.id;
            case "subclass_id" -> {
                var sub = plugin.classes().get(profile.getSubclassId());
                yield sub == null ? "" : sub.id;
            }
            case "tree_reset_remaining" -> seconds(plugin.character().treeResetLeft(profile));
            case "stats_reset_remaining" -> seconds(plugin.character().attributeResetLeft(profile));
            case "class_reset_remaining" -> seconds(plugin.classService().classResetLeft(profile));
            case "class" -> base == null ? Text.plain(fr.cykalos.cykclasses.config.Messages.text("labels.none")) : Text.plain(base.name);
            case "class_id" -> base == null ? "" : base.id;
            case "trial_passed" -> Boolean.toString(profile.trialPassed());
            case "in_combat" -> Boolean.toString(plugin.runtime().inCombat(profile.getUuid()));
            case "subclass" -> {
                RpgClass sub = plugin.classes().get(profile.getSubclassId());
                yield sub == null ? "" : Text.plain(sub.name);
            }
            case "display" -> effective == null ? Text.plain(fr.cykalos.cykclasses.config.Messages.text("labels.none")) : Text.plain(effective.name);
            case "level" -> String.valueOf(profile.getLevel());
            case "xp" -> String.valueOf((long) profile.getXp());
            case "xp_required" -> String.valueOf((long) plugin.levels().xpRequired(profile.getLevel()));
            case "xp_percent" -> String.valueOf((int) (profile.getXp() / plugin.levels().xpRequired(profile.getLevel()) * 100));
            case "mana" -> String.valueOf((int) profile.getMana());
            case "max_mana" -> String.valueOf((int) plugin.stats().maxMana(profile));
            case "race" -> {
                var race = plugin.content().race(profile.getRaceId());
                yield race == null ? "" : Text.plain(race.name());
            }
            case "job" -> {
                var job = plugin.content().job(profile.getJobId());
                yield job == null ? "" : Text.plain(job.name());
            }
            case "traits" -> {
                java.util.List<String> names = new java.util.ArrayList<>();
                for (String id : profile.getTraits()) {
                    var t = plugin.content().trait(id);
                    if (t != null) {
                        names.add(Text.plain(t.name()));
                    }
                }
                yield String.join(", ", names);
            }
            case "weaknesses" -> String.join(", ", plugin.character().allWeaknessLabels(profile));
            case "weaknesses_count" -> String.valueOf(plugin.character().allWeaknessLabels(profile).size());
            case "skill_points" -> String.valueOf(plugin.stats().availableSkillPoints(profile));
            case "attribute_points" -> String.valueOf(plugin.stats().availableAttributePoints(profile));
            case "party_chat" -> profile.isPartyChat() ? "groupe" : "global";
            case "title" -> {
                var t = plugin.titles().equipped(profile);
                yield t == null ? "" : Text.plain(t.name());
            }
            case "title_id" -> {
                var t = plugin.titles().equipped(profile);
                yield t == null ? "" : t.id();
            }
            case "titles_count" -> String.valueOf(profile.titles().size());
            case "titles_total" -> String.valueOf(plugin.titles().all().size());
            case "quests_completed" -> String.valueOf(profile.questsCompleted().size());
            case "quests_active" -> String.valueOf(profile.questStages().size());
            case "quests_total" -> String.valueOf(plugin.quests().all().size());
            case "quest_tracked" -> {
                var q = profile.questsTracked().isEmpty() ? null : plugin.quests().get(profile.questsTracked().get(0));
                yield q == null ? "" : Text.plain(q.name);
            }
            default -> character(player, profile, lower);
        };
    }

    private static final Pattern REQUIREMENT = Pattern.compile("subclass_(.+)_([^_]*)_(progress|goal|met|text)");
    private static final Pattern NODE = Pattern.compile("tree_(.+)_(rank|max|state|reason)");
    private static final Pattern ATTRIBUTE = Pattern.compile("attribute_(.+)_(value|max)");
    private static final Pattern SKILL = Pattern.compile("skill_([^_]*)_(unlocked|level|mana|cooldown|remaining|id|slot|group_remaining|phase|phase_remaining|missing)");

    private static String seconds(long millis) {
        return String.valueOf(Math.max(0, Math.ceilDiv(millis, 1000L)));
    }

    private static int index(String number) {
        try {
            return Integer.parseInt(number) - 1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String number(double value) {
        return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private String character(OfflinePlayer player, PlayerProfile p, String key) {
        if (key.startsWith("subclass_") && key.endsWith("_available")) {
            if (key.length() <= "subclass__available".length()) return "";
            String id = key.substring("subclass_".length(), key.length() - "_available".length());
            var sub = plugin.classes().get(id);
            if (sub == null || !sub.isSubclass()) return "";
            return plugin.levels().availableSubclasses(player.getPlayer(), p).contains(sub.id) ? "yes" : "no";
        }
        var req = REQUIREMENT.matcher(key);
        if (req.matches()) {
            var sub = plugin.classes().get(req.group(1));
            int i = index(req.group(2));
            if (sub == null || !sub.isSubclass() || i < 0 || i >= sub.requirements().size()) return "";
            var r = sub.requirements().get(i);
            Player viewer = player.getPlayer();
            return switch (req.group(3)) {
                case "progress" -> number(r.progress(p, viewer));
                case "goal" -> number(r.goal());
                case "met" -> r.isMet(p, viewer) ? "yes" : "no";
                default -> PlainTextComponentSerializer.plainText().serialize(
                        SubclassGui.requirementLine(plugin, r, p, viewer, r.isMet(p, viewer)));
            };
        }
        var nodeKey = NODE.matcher(key);
        if (nodeKey.matches()) {
            if (!p.hasClass() || !plugin.modules().skillTree()) return "";
            for (var tree : plugin.stats().treesOf(p)) {
                String prefix = tree.classId() + "_";
                if (!nodeKey.group(1).startsWith(prefix)) continue;
                var node = tree.nodes().get(nodeKey.group(1).substring(prefix.length()));
                if (node == null) continue;
                int rank = p.getNodeRank(tree.classId() + ":" + node.id());
                String field = nodeKey.group(2);
                if (field.equals("rank")) return String.valueOf(rank);
                if (field.equals("max")) return String.valueOf(node.maxRank());
                String reason = plugin.character().cannotInvest(p, tree, node);
                if (field.equals("reason")) return reason == null ? "" : Text.plain(reason);
                return rank >= node.maxRank() ? "maxed" : rank > 0 ? "invested" : reason == null ? "available" : "locked";
            }
            return "";
        }
        var attr = ATTRIBUTE.matcher(key);
        if (attr.matches()) {
            var a = plugin.content().attribute(attr.group(1));
            if (a == null || !plugin.modules().attributes()) return "";
            return String.valueOf(attr.group(2).equals("value") ? p.getAttribute(a.id()) : a.max());
        }
        if (key.startsWith("stats_")) {
            var s = new AttributesGui.Summary(plugin.stats().stats(p), p.getLevel());
            return switch (key) {
                case "stats_max_health" -> s.maxHealth();
                case "stats_max_mana" -> s.maxMana();
                case "stats_regen" -> s.regen();
                case "stats_melee" -> s.melee();
                case "stats_ranged" -> s.ranged();
                case "stats_magic" -> s.magic();
                case "stats_taken" -> s.taken();
                case "stats_crit" -> s.crit();
                case "stats_crit_multiplier" -> s.multiplier();
                case "stats_armor" -> s.armor();
                case "stats_speed" -> s.speed();
                default -> null;
            };
        }
        if (key.equals("bar_can_edit") || key.equals("bar_reason")) {
            Player online = player.getPlayer();
            if (online == null) return "";
            String reason = plugin.loadout().reason(online);
            return key.equals("bar_reason") ? reason : reason.isEmpty() ? "yes" : "no";
        }
        if (key.startsWith("bar_") && key.endsWith("_id") && key.length() > 7) {
            return plugin.loadout().id(p, index(key.substring(4, key.length() - 3)));
        }
        var skill = SKILL.matcher(key);
        if (skill.matches()) {
            int i = index(skill.group(1));
            var skills = plugin.skills().skillsOf(p);
            if (i < 0 || i >= skills.size()) return "";
            var def = skills.get(i);
            return switch (skill.group(2)) {
                case "id" -> def.id;
                case "slot" -> String.valueOf(plugin.loadout().slot(p, def.id) + 1);
                case "missing" -> String.join(",", def.requiresEquipped.stream().filter(id -> plugin.loadout().slot(p, id) < 0).toList());
                case "group_remaining" -> seconds(plugin.skills().groupEnd(p, def) - System.currentTimeMillis());
                case "phase", "phase_remaining" -> {
                    Player online = player.getPlayer();
                    long left = online == null ? 0 : plugin.runtime().phaseRemaining(online, def.id);
                    yield skill.group(2).equals("phase") ? (left > 0 ? "yes" : "no") : String.valueOf(left);
                }
                case "unlocked" -> p.getLevel() >= def.unlockLevel ? "yes" : "no";
                case "level" -> String.valueOf(def.unlockLevel);
                case "mana" -> number(SkillService.manaCost(def, plugin.stats().skillMod(p, def.id)));
                case "cooldown" -> number(SkillService.cooldownMillis(def, plugin.stats().skillMod(p, def.id)) / 1000.0);
                default -> seconds(p.getCooldownEnd(def.id) - System.currentTimeMillis());
            };
        }
        return null;
    }

    /**
     * party_in, party_size, party_online, party_max, party_leader,
     * party_mate_&lt;n&gt;[_hp|_maxhp|_dist]: the n-th OTHER member (leader first), n from 1.
     */
    private String party(OfflinePlayer player, String p) {
        var pm = plugin.parties();
        Party party = pm == null ? null : pm.get(player.getUniqueId());
        switch (p) {
            case "party_in":
                return party == null ? "no" : "yes";
            case "party_size":
                return party == null ? "0" : String.valueOf(party.size());
            case "party_online":
                return party == null ? "0" : String.valueOf(party.onlineMembers().stream().filter(m -> !pm.isAway(m.getUniqueId())).count());
            case "party_max":
                return String.valueOf(pm == null ? 0 : pm.maxSize());
            case "party_leader": {
                if (party == null) {
                    return "";
                }
                String n = Bukkit.getOfflinePlayer(party.leader()).getName();
                return n == null ? "" : n;
            }
            default:
                break;
        }
        if (!p.startsWith("party_mate_") || party == null) {
            return p.startsWith("party_mate_") ? "" : null;
        }
        String rest = p.substring("party_mate_".length());
        String field = "";
        int us = rest.indexOf('_');
        if (us >= 0) {
            field = rest.substring(us + 1);
            rest = rest.substring(0, us);
        }
        int n;
        try {
            n = Integer.parseInt(rest);
        } catch (NumberFormatException e) {
            return null;
        }
        List<UUID> mates = new ArrayList<>();
        if (!party.leader().equals(player.getUniqueId())) {
            mates.add(party.leader());
        }
        for (UUID u : party.members()) {
            if (!u.equals(player.getUniqueId()) && !u.equals(party.leader())) {
                mates.add(u);
            }
        }
        if (n < 1 || n > mates.size()) {
            return "";
        }
        UUID mate = mates.get(n - 1);
        Player online = Bukkit.getPlayer(mate);
        boolean here = online != null && online.isOnline() && !pm.isAway(mate);
        switch (field) {
            case "": {
                String name = online != null ? online.getName() : Bukkit.getOfflinePlayer(mate).getName();
                return name == null ? "?" : name;
            }
            case "hp":
                return here ? String.valueOf((int) Math.ceil(online.isDead() ? 0 : online.getHealth())) : "";
            case "maxhp": {
                if (!here) {
                    return "";
                }
                var attr = online.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                return String.valueOf((int) Math.round(attr == null ? 20 : attr.getValue()));
            }
            case "dist": {
                if (!here) {
                    return Text.plain(plugin.messages().raw("party.ph-offline"));
                }
                Player self = player.getPlayer();
                if (self == null || !self.getWorld().equals(online.getWorld())) {
                    return Text.plain(plugin.messages().raw("party.ph-elsewhere"));
                }
                long d = Math.round(self.getLocation().distance(online.getLocation()));
                return Text.plain(plugin.messages().raw("party.ph-dist").replace("<blocks>", String.valueOf(d)));
            }
            default:
                return null;
        }
    }
}
