package fr.cykalos.cykclasses.hook;

import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Bridge to the Jobs Reborn plugin (Zrips, plugin name "Jobs"). Only created when Jobs is enabled.
 * Used by the forge when {@code crafter-source} is {@code jobs-plugin} in forge.yml: the crafter is the
 * Jobs job (e.g. {@code Weaponsmith}) instead of this plugin's own job.
 * <p>
 * Jobs Reborn is not published to a public Maven repository, so its API is called by reflection
 * (com.gamingmesh.jobs.Jobs#getPlayerManager → PlayerManager#getJobsPlayer(Player)
 * → JobsPlayer#getJobProgression() → JobProgression#getJob()/getLevel(), Job#getName()/getJobFullName()).
 */
public final class JobsRebornHook {

    private final Method getPlayerManager;
    private final Method getJobsPlayer;
    private final Method getJobProgression;
    private final Method progressionJob;
    private final Method progressionLevel;
    private final Method jobName;
    private final Method jobFullName;

    public JobsRebornHook() throws ReflectiveOperationException {
        Class<?> jobs = Class.forName("com.gamingmesh.jobs.Jobs");
        getPlayerManager = jobs.getMethod("getPlayerManager");
        getJobsPlayer = getPlayerManager.getReturnType().getMethod("getJobsPlayer", Player.class);
        getJobProgression = getJobsPlayer.getReturnType().getMethod("getJobProgression");
        Class<?> progression = Class.forName("com.gamingmesh.jobs.container.JobProgression");
        progressionJob = progression.getMethod("getJob");
        progressionLevel = progression.getMethod("getLevel");
        jobName = progressionJob.getReturnType().getMethod("getName");
        jobFullName = progressionJob.getReturnType().getMethod("getJobFullName");
    }

    /** Level of the player in the given Jobs job (config key or full name, any case); 0 when not joined. */
    public int level(Player player, String job) {
        String wanted = job.toLowerCase(Locale.ROOT);
        try {
            Object jp = getJobsPlayer.invoke(getPlayerManager.invoke(null), player);
            if (jp == null) {
                return 0;
            }
            for (Object prog : (List<?>) getJobProgression.invoke(jp)) {
                Object j = progressionJob.invoke(prog);
                if (j == null) {
                    continue;
                }
                Object name = jobName.invoke(j);
                Object full = jobFullName.invoke(j);
                if ((name != null && name.toString().toLowerCase(Locale.ROOT).equals(wanted))
                        || (full != null && full.toString().toLowerCase(Locale.ROOT).equals(wanted))) {
                    return (Integer) progressionLevel.invoke(prog);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Player not loaded by Jobs yet, or the API changed: treated as "not in this job"
        }
        return 0;
    }

    /** Highest Jobs level among {@code jobs}; -1 when the player is in none of them. */
    public int bestLevel(Player player, Collection<String> jobs) {
        int best = -1;
        for (String j : jobs) {
            int lv = level(player, j);
            if (lv > 0 && lv > best) {
                best = lv;
            }
        }
        return best;
    }
}
