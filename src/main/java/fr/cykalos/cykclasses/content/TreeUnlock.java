package fr.cykalos.cykclasses.content;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Non-stacking talents. Never interpret arbitrary config values as permissions. */
public enum TreeUnlock {
    DRAW_FLAME_RAIN;

    public static Set<TreeUnlock> parse(Object raw) {
        if (raw == null) return Set.of();
        if (!(raw instanceof List<?> ids)) throw new IllegalArgumentException("unlocks must be a list of IDs");
        var flags = EnumSet.noneOf(TreeUnlock.class);
        for (Object entry : ids) {
            if (!(entry instanceof String id)) throw new IllegalArgumentException("unlocks must contain strings");
            TreeUnlock flag;
            try { flag = valueOf(id.toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException bad) { throw new IllegalArgumentException("unknown unlock: " + id); }
            if (!flags.add(flag)) throw new IllegalArgumentException("duplicate unlock: " + id);
        }
        return Set.copyOf(flags);
    }
}
