package fr.cykalos.cykclasses.skill;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.model.SkillDefinition;
import fr.cykalos.cykclasses.util.Text;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Slot indexes are zero based internally. Only reconciliation and explicit edits change the loadout. */
public final class LoadoutService {
    public static final int SIZE = 8;
    private final CykClasses plugin;
    private final Map<UUID, String> locks = new ConcurrentHashMap<>();

    public LoadoutService(CykClasses plugin) { this.plugin = plugin; }

    public String id(PlayerProfile p, int index) {
        return index >= 0 && index < SIZE && index < p.bar().size() ? p.bar().get(index) : "";
    }

    public int slot(PlayerProfile p, String id) {
        return id == null || id.isEmpty() ? -1 : p.bar().indexOf(id);
    }

    /** A missing bar denotes a pre-loadout save. Eight empty strings denote a deliberate empty bar. */
    public void reconcile(Player player) {
        PlayerProfile p = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (p == null || !p.hasClass()) return;
        var library = plugin.skills().skillsOf(p);
        Map<String, SkillDefinition> learned = new LinkedHashMap<>();
        for (var def : library) if (def.unlockLevel <= p.getLevel()) learned.put(def.id, def);
        List<String> bar = new ArrayList<>(Collections.nCopies(SIZE, ""));
        boolean migrate = p.bar().isEmpty();
        if (migrate) {
            int pos = 0;
            for (var def : library) {
                if (!def.legacy) continue;
                if (pos == SIZE) break;
                if (learned.containsKey(def.id)) bar.set(pos, def.id);
                pos++;
            }
        } else {
            for (int i = 0; i < SIZE; i++) {
                String id = id(p, i);
                if (learned.containsKey(id) && !bar.contains(id)) bar.set(i, id);
            }
        }
        // Newly learned skills may depend on one another. Never auto-restore a manually cleared skill.
        List<SkillDefinition> pending = new ArrayList<>();
        for (var def : learned.values()) {
            if (!p.knownSkills().contains(def.id) && !bar.contains(def.id)) pending.add(def);
        }
        if (migrate) pending.sort(Comparator.comparingInt(s -> s.unlockLevel));
        while (bar.contains("") && pending.removeIf(def -> {
            int i = bar.indexOf("");
            if (i < 0 || !bar.containsAll(def.requiresEquipped)) return false;
            bar.set(i, def.id);
            return true;
        })) { /* resolve dependency chains */ }
        boolean changed;
        do {
            changed = false;
            for (int i = 0; i < SIZE; i++) {
                var def = learned.get(bar.get(i));
                if (def != null && !bar.containsAll(def.requiresEquipped)) {
                    bar.set(i, "");
                    changed = true;
                }
            }
        } while (changed);
        p.saveBar(bar, new ArrayList<>(learned.keySet()));
        if (!pending.isEmpty()) plugin.messages().send(player, "loadout.adjust");
        plugin.skillBar().refresh(player);
    }

    /** A session lock survives reconnects; the activity owner releases it on exit. */
    public void lock(UUID uuid, String reason) {
        if (reason == null || reason.isBlank()) locks.remove(uuid);
        else locks.put(uuid, reason);
    }

    public String reason(Player player) {
        var p = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (p == null || !p.hasClass()) return Text.plain(plugin.messages().raw("no-class"));
        String lock = locks.get(player.getUniqueId());
        if (lock != null) return lock;
        if (player.isDead() || plugin.runtime().inCombat(player)) return Text.plain(plugin.messages().raw("loadout.combat"));
        return "";
    }

    public boolean set(Player player, int index, String skill) {
        if (skill == null || skill.isBlank()) return false;
        return edit(player, index, skill.toLowerCase(Locale.ROOT));
    }

    public boolean clear(Player player, int index) { return edit(player, index, ""); }

    private boolean edit(Player player, int index, String skill) {
        String why = reason(player);
        if (!why.isEmpty()) {
            player.sendMessage(net.kyori.adventure.text.Component.text(why));
            return false;
        }
        PlayerProfile p = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (p == null || index < 0 || index >= SIZE || p.bar().size() != SIZE) {
            plugin.messages().send(player, "loadout.usage");
            return false;
        }
        var def = plugin.skills().find(p, skill);
        if (!skill.isEmpty() && (def == null || p.getLevel() < def.unlockLevel)) {
            plugin.messages().send(player, "loadout.unknown");
            return false;
        }
        List<String> next = new ArrayList<>(p.bar());
        int old = slot(p, skill);
        if (old >= 0) next.set(old, next.get(index));
        next.set(index, skill);
        return submit(player, next);
    }

    /** Commit only a complete valid snapshot. Empty slots are represented by empty strings. */
    public boolean submit(Player player, List<String> draft) {
        String why = reason(player);
        if (!why.isEmpty()) {
            player.sendMessage(net.kyori.adventure.text.Component.text(why));
            return false;
        }
        var p = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (p == null || draft == null || draft.size() != SIZE || draft.stream().anyMatch(Objects::isNull)) {
            plugin.messages().send(player, "loadout.usage");
            return false;
        }
        List<String> next = draft.stream().map(id -> id.toLowerCase(Locale.ROOT)).toList();
        Set<String> seen = new HashSet<>();
        for (String id : next) {
            if (id.isEmpty()) continue;
            var equipped = plugin.skills().find(p, id);
            if (equipped == null || p.getLevel() < equipped.unlockLevel || !seen.add(id)) {
                plugin.messages().send(player, "loadout.invalid");
                return false;
            }
            if (!next.containsAll(equipped.requiresEquipped)) {
                plugin.messages().send(player, "loadout.dependency");
                return false;
            }
        }
        p.saveBar(next, p.knownSkills());
        plugin.skillBar().refresh(player);
        plugin.messages().send(player, "admin-done");
        return true;
    }
}
