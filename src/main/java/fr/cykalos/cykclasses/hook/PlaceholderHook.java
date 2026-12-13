package fr.cykalos.cykclasses.hook;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.model.RpgClass;
import fr.cykalos.cykclasses.party.Party;
import fr.cykalos.cykclasses.util.Text;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
        return switch (params.toLowerCase()) {
            case "class" -> base == null ? Text.plain(fr.cykalos.cykclasses.config.Messages.text("labels.none")) : Text.plain(base.name);
            case "class_id" -> base == null ? "" : base.id;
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
            default -> null;
        };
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
