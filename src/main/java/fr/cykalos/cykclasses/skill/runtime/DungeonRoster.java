package fr.cykalos.cykclasses.skill.runtime;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.logging.Logger;

/** Optional read-only Denizen bridge. Resolve on first use, after both plugins have enabled. */
final class DungeonRoster {
    private final Logger log;
    private Access access;
    private boolean failed;

    DungeonRoster(Logger log) { this.log = log; }

    private static final class Access {
        final Constructor<?> entity, player;
        final Method entityFlags, playerFlags, value;
        final Field server;

        Access(ClassLoader cl) throws ReflectiveOperationException {
            var e = cl.loadClass("com.denizenscript.denizen.objects.EntityTag");
            var p = cl.loadClass("com.denizenscript.denizen.objects.PlayerTag");
            entity = e.getConstructor(Entity.class);
            player = p.getConstructor(Player.class);
            entityFlags = e.getMethod("getFlagTracker");
            playerFlags = p.getMethod("getFlagTracker");
            value = entityFlags.getReturnType().getMethod("getFlagValue", String.class);
            server = cl.loadClass("com.denizenscript.denizencore.DenizenCore").getField("serverFlagMap");
        }

        String get(Object tracker, String key) throws ReflectiveOperationException {
            Object tag = value.invoke(tracker, key);
            return tag == null ? "" : tag.toString();
        }
    }

    enum Status { UNMARKED, STALE, MEMBER, BOSS }

    Status status(Player owner, Entity mob) {
        var plugin = Bukkit.getPluginManager().getPlugin("Denizen");
        if (failed || plugin == null || !plugin.isEnabled()) return Status.UNMARKED;
        try {
            if (access == null) access = new Access(plugin.getClass().getClassLoader());
            Access a = access;
            Object e = a.entity.newInstance(mob);
            Object flags = a.entityFlags.invoke(e);
            String id = a.get(flags, "dun_mob");
            if (id.isEmpty()) return Status.UNMARKED;
            boolean boss = id.equals(a.get(flags, "dun_boss"));
            if (owner == null) return boss ? Status.BOSS : Status.MEMBER;
            Object server = a.server.get(null);
            Object p = a.player.newInstance(owner);
            Object playerFlags = a.playerFlags.invoke(p);
            String prefix = "dun." + id + ".";
            String run = a.get(flags, "dun_run");
            if (run.isEmpty() || !run.equals(a.get(server, prefix + "run")) || !run.equals(a.get(playerFlags, "dun.run"))
                    || !id.equals(a.get(playerFlags, "dun.in")) || !"running".equals(a.get(server, prefix + "state"))
                    || !contains(a.value.invoke(server, prefix + "members"), p)) return Status.STALE;
            if (boss) return a.get(server, prefix + "boss").equals(e.toString()) ? Status.BOSS : Status.STALE;
            return contains(a.value.invoke(server, prefix + "alive"), e) ? Status.MEMBER : Status.STALE;
        } catch (ReflectiveOperationException | LinkageError ex) {
            failed = true;
            log.warning("Cannot query Denizen dungeon roster: " + ex);
            return Status.UNMARKED;
        }
    }

    private static boolean contains(Object list, Object tag) {
        if (!(list instanceof Iterable<?> items)) return false;
        for (Object item : items) if (item.toString().equalsIgnoreCase(tag.toString())) return true;
        return false;
    }
}
