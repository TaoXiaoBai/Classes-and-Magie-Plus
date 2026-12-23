package fr.cykalos.cykclasses.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent data of a player. {@code transient} fields are never saved.
 */
public final class PlayerProfile {

    private UUID uuid;
    private String name;
    private String classId;
    private String subclassId;
    private int level = 1;
    private double xp;
    private double mana;
    private long lastReset;
    private Map<String, Integer> kills = new HashMap<>();
    private Map<String, Integer> skillUses = new HashMap<>();
    private Map<String, Double> counters = new HashMap<>();
    private String raceId;
    private List<String> traits = new ArrayList<>();
    private boolean traitsRolled;
    private int rerollsUsed;
    private boolean traitsConfirmed;
    private boolean weaknessesConfirmed;
    private List<String> weaknesses = new ArrayList<>();
    private boolean weaknessesRolled;
    private int weaknessRerollsUsed;
    private String jobId;
    private long jobChangedAt;
    private boolean jobPromptDone;
    /** Points invested per attribute. */
    private Map<String, Integer> attributes = new HashMap<>();
    /** Skill tree node ranks, key "tree:node". */
    private Map<String, Integer> treeNodes = new HashMap<>();
    private int bonusSkillPoints;
    private int bonusAttributePoints;
    private long lastTreeReset;
    private long lastAttributeReset;
    private List<String> kitsReceived = new ArrayList<>();
    /** Level and XP per job (kept if the player changes job). */
    private Map<String, Integer> jobLevels = new HashMap<>();
    private Map<String, Double> jobXp = new HashMap<>();
    /** Specialization chosen per job. */
    private Map<String, String> jobSpecs = new HashMap<>();
    // Quests: current stage, progress ("id#objective"), completed (date), completion count, tracked
    private Map<String, Integer> questStages = new HashMap<>();
    private Map<String, Double> questProgress = new HashMap<>();
    private Map<String, Long> questsCompleted = new HashMap<>();
    private Map<String, Integer> questCounts = new HashMap<>();
    private List<String> questsTracked = new ArrayList<>();
    private List<String> questsAbandoned = new ArrayList<>();
    private List<String> questsOffered = new ArrayList<>();
    private boolean tutorialOffered;
    private boolean questTrackerHidden;
    // Titles: unlocked (date), equipped title, progress ("id#objective")
    private Map<String, Long> titles = new HashMap<>();
    private String equippedTitle;
    private Map<String, Double> titleProgress = new HashMap<>();

    private List<String> bar = List.of();
    private List<String> knownSkills = List.of();
    private Map<String, Long> cooldowns = new HashMap<>();
    private transient boolean castMode;
    private transient long lastCastActivity;
    private transient volatile long lastCombat;
    private transient boolean dirty;
    private transient boolean partyChat;

    /** Required by Gson. */
    @SuppressWarnings("unused")
    private PlayerProfile() {
    }

    public PlayerProfile(UUID uuid) {
        this.uuid = uuid;
    }

    /** Re-initialises transient fields after Gson deserialisation. */
    public PlayerProfile normalize() {
        if (kills == null) kills = new HashMap<>();
        if (skillUses == null) skillUses = new HashMap<>();
        if (counters == null) counters = new HashMap<>();
        if (bar == null) bar = List.of();
        if (knownSkills == null) knownSkills = List.of();
        if (cooldowns == null) cooldowns = new HashMap<>();
        if (traits == null) traits = new ArrayList<>();
        if (weaknesses == null) weaknesses = new ArrayList<>();
        if (attributes == null) attributes = new HashMap<>();
        if (treeNodes == null) treeNodes = new HashMap<>();
        if (kitsReceived == null) kitsReceived = new ArrayList<>();
        if (jobLevels == null) jobLevels = new HashMap<>();
        if (jobXp == null) jobXp = new HashMap<>();
        if (jobSpecs == null) jobSpecs = new HashMap<>();
        if (questStages == null) questStages = new HashMap<>();
        if (questProgress == null) questProgress = new HashMap<>();
        if (questsCompleted == null) questsCompleted = new HashMap<>();
        if (questCounts == null) questCounts = new HashMap<>();
        if (questsTracked == null) questsTracked = new ArrayList<>();
        if (questsAbandoned == null) questsAbandoned = new ArrayList<>();
        if (questsOffered == null) questsOffered = new ArrayList<>();
        if (titles == null) titles = new HashMap<>();
        if (titleProgress == null) titleProgress = new HashMap<>();
        if (level < 1) level = 1;
        return this;
    }

    public UUID getUuid() { return uuid; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getClassId() { return classId; }
    public void setClassId(String classId) { this.classId = classId; markDirty(); }
    public String getSubclassId() { return subclassId; }
    public void setSubclassId(String subclassId) { this.subclassId = subclassId; markDirty(); }
    public boolean hasClass() { return classId != null; }

    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = Math.max(1, level); markDirty(); }
    public double getXp() { return xp; }
    public void setXp(double xp) { this.xp = Math.max(0, xp); markDirty(); }

    public double getMana() { return mana; }
    public void setMana(double mana) { this.mana = Math.max(0, mana); }

    public long getLastReset() { return lastReset; }
    public void setLastReset(long lastReset) { this.lastReset = lastReset; markDirty(); }

    public int getKills(String type) { return kills.getOrDefault(type.toLowerCase(Locale.ROOT), 0); }
    public void addKill(String type) { kills.merge(type.toLowerCase(Locale.ROOT), 1, Integer::sum); markDirty(); }
    public int totalKills() { return kills.entrySet().stream().filter(e -> !e.getKey().equals("player") && !e.getKey().startsWith("mythic:")).mapToInt(Map.Entry::getValue).sum(); }
    public Map<String, Integer> kills() { return kills; }

    public int getSkillUses(String id) { return skillUses.getOrDefault(id.toLowerCase(Locale.ROOT), 0); }
    public void addSkillUse(String id) { skillUses.merge(id.toLowerCase(Locale.ROOT), 1, Integer::sum); markDirty(); }
    public int totalSkillUses() { return skillUses.values().stream().mapToInt(Integer::intValue).sum(); }
    public Map<String, Integer> skillUses() { return skillUses; }

    public double getCounter(String key) { return counters.getOrDefault(key.toLowerCase(Locale.ROOT), 0.0); }
    public void addCounter(String key, double amount) { counters.merge(key.toLowerCase(Locale.ROOT), amount, Double::sum); markDirty(); }
    public Map<String, Double> counters() { return counters; }

    private static final String TRIAL_PREFIX = "town_trial_";
    private transient volatile java.util.concurrent.CompletableFuture<Void> trialWrite;

    public boolean trialPassed() {
        var write = trialWrite;
        return (write == null || write.isDone() && !write.isCompletedExceptionally())
                && classId != null && subclassId == null && getCounter(TRIAL_PREFIX + classId) >= 1;
    }

    void awaitTrialWrite(java.util.concurrent.CompletableFuture<Void> write) { trialWrite = write; }

    /** Exactly one non-transferable choice; never erase unrelated statistics. */
    public void setTrialPassed(boolean passed) {
        if (passed && (classId == null || subclassId != null || level < 20)) {
            throw new IllegalStateException("Ineligible trial grant");
        }
        trialWrite = null;
        counters.keySet().removeIf(key -> key.startsWith(TRIAL_PREFIX));
        if (passed) counters.put(TRIAL_PREFIX + classId.toLowerCase(Locale.ROOT), 1.0);
        markDirty();
    }

    public String getRaceId() { return raceId; }
    public void setRaceId(String raceId) { this.raceId = raceId; markDirty(); }
    public List<String> getTraits() { return traits; }
    public void setTraits(List<String> traits) { this.traits = new ArrayList<>(traits); markDirty(); }
    public boolean isTraitsRolled() { return traitsRolled; }
    public void setTraitsRolled(boolean rolled) { this.traitsRolled = rolled; markDirty(); }
    public boolean isTraitsConfirmed() { return traitsConfirmed; }
    public void setTraitsConfirmed(boolean v) { this.traitsConfirmed = v; markDirty(); }
    public boolean isWeaknessesConfirmed() { return weaknessesConfirmed; }
    public void setWeaknessesConfirmed(boolean v) { this.weaknessesConfirmed = v; markDirty(); }
    public List<String> getWeaknesses() { return weaknesses; }
    public void setWeaknesses(List<String> ids) { this.weaknesses = new ArrayList<>(ids); markDirty(); }
    public boolean isWeaknessesRolled() { return weaknessesRolled; }
    public void setWeaknessesRolled(boolean rolled) { this.weaknessesRolled = rolled; markDirty(); }
    public int getWeaknessRerollsUsed() { return weaknessRerollsUsed; }
    public void setWeaknessRerollsUsed(int used) { this.weaknessRerollsUsed = Math.max(0, used); markDirty(); }
    public int getRerollsUsed() { return rerollsUsed; }
    public void setRerollsUsed(int used) { this.rerollsUsed = Math.max(0, used); markDirty(); }
    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; this.jobChangedAt = System.currentTimeMillis(); markDirty(); }
    public long getJobChangedAt() { return jobChangedAt; }
    public boolean isJobPromptDone() { return jobPromptDone; }
    public void setJobPromptDone(boolean done) { this.jobPromptDone = done; markDirty(); }

    public int getAttribute(String id) { return attributes.getOrDefault(id.toLowerCase(Locale.ROOT), 0); }
    public void setAttribute(String id, int value) { attributes.put(id.toLowerCase(Locale.ROOT), Math.max(0, value)); markDirty(); }
    public Map<String, Integer> attributes() { return attributes; }
    public int spentAttributePoints() { return attributes.values().stream().mapToInt(Integer::intValue).sum(); }
    public void clearAttributes() { attributes.clear(); markDirty(); }

    public int getNodeRank(String key) { return treeNodes.getOrDefault(key.toLowerCase(Locale.ROOT), 0); }
    public void setNodeRank(String key, int rank) { treeNodes.put(key.toLowerCase(Locale.ROOT), Math.max(0, rank)); markDirty(); }
    public Map<String, Integer> treeNodes() { return treeNodes; }
    public void clearTree() { treeNodes.clear(); markDirty(); }

    public int getBonusSkillPoints() { return bonusSkillPoints; }
    public void setBonusSkillPoints(int v) { this.bonusSkillPoints = v; markDirty(); }
    public int getBonusAttributePoints() { return bonusAttributePoints; }
    public void setBonusAttributePoints(int v) { this.bonusAttributePoints = v; markDirty(); }
    public long getLastTreeReset() { return lastTreeReset; }
    public void setLastTreeReset(long t) { this.lastTreeReset = t; markDirty(); }
    public long getLastAttributeReset() { return lastAttributeReset; }
    public void setLastAttributeReset(long t) { this.lastAttributeReset = t; markDirty(); }
    public boolean hasReceivedKit(String id) { return kitsReceived.contains(id.toLowerCase(Locale.ROOT)); }
    public List<String> kitsReceived() { return kitsReceived; }
    public void addReceivedKit(String id) { kitsReceived.add(id.toLowerCase(Locale.ROOT)); markDirty(); }

    public int getJobLevel(String job) { return job == null ? 0 : jobLevels.getOrDefault(job, 1); }
    public void setJobLevel(String job, int level) { jobLevels.put(job, Math.max(1, level)); markDirty(); }
    public double getJobXp(String job) { return job == null ? 0 : jobXp.getOrDefault(job, 0.0); }
    public void setJobXp(String job, double xp) { jobXp.put(job, Math.max(0, xp)); markDirty(); }

    public String getJobSpec(String job) { return job == null ? null : jobSpecs.get(job); }
    public void setJobSpec(String job, String spec) {
        if (spec == null) jobSpecs.remove(job); else jobSpecs.put(job, spec);
        markDirty();
    }

    // --- Quests ---
    public Map<String, Integer> questStages() { return questStages; }
    public boolean isQuestActive(String id) { return questStages.containsKey(id); }
    public int getQuestStage(String id) { return questStages.getOrDefault(id, -1); }
    public void setQuestStage(String id, int stage) { questStages.put(id, stage); clearQuestProgress(id); markDirty(); }
    public void removeActiveQuest(String id) { questStages.remove(id); clearQuestProgress(id); questsTracked.remove(id); markDirty(); }
    public double getQuestProgress(String id, int objective) { return questProgress.getOrDefault(id + "#" + objective, 0.0); }
    public void setQuestProgress(String id, int objective, double value) { questProgress.put(id + "#" + objective, value); markDirty(); }
    private void clearQuestProgress(String id) { questProgress.keySet().removeIf(k -> k.startsWith(id + "#")); }
    public Map<String, Long> questsCompleted() { return questsCompleted; }
    public boolean hasCompletedQuest(String id) { return questsCompleted.containsKey(id); }
    public long getQuestCompletedAt(String id) { return questsCompleted.getOrDefault(id, 0L); }
    public int getQuestCount(String id) { return questCounts.getOrDefault(id, 0); }
    public void completeQuest(String id) {
        questStages.remove(id);
        clearQuestProgress(id);
        questsTracked.remove(id);
        questsCompleted.put(id, System.currentTimeMillis());
        questCounts.merge(id, 1, Integer::sum);
        markDirty();
    }
    public void resetQuest(String id) {
        removeActiveQuest(id);
        questsAbandoned.remove(id);
        questsOffered.remove(id);
        questsCompleted.remove(id);
        questCounts.remove(id);
        markDirty();
    }
    public List<String> questsTracked() { return questsTracked; }
    public boolean isQuestAbandoned(String id) { return questsAbandoned.contains(id); }
    public boolean isQuestOffered(String id) { return questsOffered.contains(id); }
    public void setQuestOffered(String id) { if (!questsOffered.contains(id)) { questsOffered.add(id); markDirty(); } }
    public void setQuestAbandoned(String id, boolean abandoned) {
        questsAbandoned.remove(id);
        if (abandoned) {
            questsAbandoned.add(id);
        }
        markDirty();
    }
    public boolean isTutorialOffered() { return tutorialOffered; }
    public void setTutorialOffered(boolean v) { this.tutorialOffered = v; markDirty(); }
    public boolean isQuestTrackerHidden() { return questTrackerHidden; }
    public void setQuestTrackerHidden(boolean v) { this.questTrackerHidden = v; markDirty(); }

    // --- Titles ---
    public Map<String, Long> titles() { return titles; }
    public boolean hasTitle(String id) { return titles.containsKey(id.toLowerCase(Locale.ROOT)); }
    public void addTitle(String id) { titles.putIfAbsent(id.toLowerCase(Locale.ROOT), System.currentTimeMillis()); markDirty(); }
    public void removeTitle(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        titles.remove(key);
        titleProgress.keySet().removeIf(k -> k.startsWith(key + "#"));
        if (key.equals(equippedTitle)) {
            equippedTitle = null;
        }
        markDirty();
    }
    public String getEquippedTitle() { return equippedTitle; }
    public void setEquippedTitle(String id) { this.equippedTitle = id == null ? null : id.toLowerCase(Locale.ROOT); markDirty(); }
    public double getTitleProgress(String id, int objective) { return titleProgress.getOrDefault(id + "#" + objective, 0.0); }
    public void setTitleProgress(String id, int objective, double value) { titleProgress.put(id + "#" + objective, value); markDirty(); }

    public boolean isPartyChat() { return partyChat; }
    public void setPartyChat(boolean partyChat) { this.partyChat = partyChat; }

    public List<String> bar() { return java.util.Collections.unmodifiableList(bar); }
    public List<String> knownSkills() { return java.util.Collections.unmodifiableList(knownSkills); }
    public void saveBar(List<String> slots, List<String> learned) {
        if (bar.equals(slots) && knownSkills.equals(learned)) return;
        bar = List.copyOf(slots);
        knownSkills = List.copyOf(learned);
        markDirty();
    }

    public long getCooldownEnd(String skill) { return cooldowns.getOrDefault(skill, 0L); }
    public void setCooldownEnd(String skill, long end) { cooldowns.put(skill, end); markDirty(); }
    public void clearCooldowns() { cooldowns.clear(); markDirty(); }

    public boolean isCastMode() { return castMode; }
    public void setCastMode(boolean castMode) { this.castMode = castMode; this.lastCastActivity = System.currentTimeMillis(); }
    public long getLastCastActivity() { return lastCastActivity; }
    public void touchCastActivity() { this.lastCastActivity = System.currentTimeMillis(); }

    public long getLastCombat() { return lastCombat; }
    public void touchCombat() { this.lastCombat = System.currentTimeMillis(); }

    public boolean isDirty() { return dirty; }
    public void markDirty() { this.dirty = true; }
    public void clearDirty() { this.dirty = false; }

    /** Resets class progression. */
    public void resetClass(boolean keepLevel) {
        setTrialPassed(false);
        classId = null;
        subclassId = null;
        if (!keepLevel) {
            level = 1;
            xp = 0;
        }
        mana = 0;
        cooldowns.clear();
        castMode = false;
        treeNodes.clear();
        bar = List.of();
        knownSkills = List.of();
        attributes.clear();
        markDirty();
    }

    // --- YAML serialisation (Map) ---

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("uuid", uuid.toString());
        map.put("bar", new ArrayList<>(bar));
        map.put("known-skills", new ArrayList<>(knownSkills));
        long now = System.currentTimeMillis();
        Map<String, Long> active = new HashMap<>();
        cooldowns.forEach((id, end) -> { if (end > now) active.put(id, end); });
        map.put("cooldowns", active);
        map.put("name", name);
        map.put("class", classId);
        map.put("subclass", subclassId);
        map.put("level", level);
        map.put("xp", xp);
        map.put("mana", mana);
        map.put("last-reset", lastReset);
        map.put("kills", new HashMap<>(kills));
        map.put("skill-uses", new HashMap<>(skillUses));
        map.put("counters", new HashMap<>(counters));
        map.put("race", raceId);
        map.put("traits", new ArrayList<>(traits));
        map.put("traits-rolled", traitsRolled);
        map.put("rerolls-used", rerollsUsed);
        map.put("weaknesses", new ArrayList<>(weaknesses));
        map.put("weaknesses-rolled", weaknessesRolled);
        map.put("traits-confirmed", traitsConfirmed);
        map.put("weaknesses-confirmed", weaknessesConfirmed);
        map.put("weakness-rerolls-used", weaknessRerollsUsed);
        map.put("job", jobId);
        map.put("job-changed-at", jobChangedAt);
        map.put("job-prompt-done", jobPromptDone);
        map.put("attributes", new HashMap<>(attributes));
        map.put("tree", new HashMap<>(treeNodes));
        map.put("bonus-skill-points", bonusSkillPoints);
        map.put("bonus-attribute-points", bonusAttributePoints);
        map.put("last-tree-reset", lastTreeReset);
        map.put("last-attribute-reset", lastAttributeReset);
        map.put("kits-received", new ArrayList<>(kitsReceived));
        map.put("job-levels", new HashMap<>(jobLevels));
        map.put("job-xp", new HashMap<>(jobXp));
        map.put("job-specs", new HashMap<>(jobSpecs));
        map.put("quest-stages", new HashMap<>(questStages));
        map.put("quest-progress", new HashMap<>(questProgress));
        map.put("quests-completed", new HashMap<>(questsCompleted));
        map.put("quest-counts", new HashMap<>(questCounts));
        map.put("quests-tracked", new ArrayList<>(questsTracked));
        map.put("quests-abandoned", new ArrayList<>(questsAbandoned));
        map.put("quests-offered", new ArrayList<>(questsOffered));
        map.put("tutorial-offered", tutorialOffered);
        map.put("quest-tracker-hidden", questTrackerHidden);
        map.put("titles", new HashMap<>(titles));
        map.put("equipped-title", equippedTitle);
        map.put("title-progress", new HashMap<>(titleProgress));
        return map;
    }

    public static PlayerProfile fromMap(UUID uuid, Map<String, Object> map) {
        PlayerProfile p = new PlayerProfile(uuid);
        p.name = (String) map.get("name");
        if (map.get("bar") instanceof List<?> l) p.bar = l.stream().map(String::valueOf).toList();
        if (map.get("known-skills") instanceof List<?> l) p.knownSkills = l.stream().map(String::valueOf).toList();
        if (map.get("cooldowns") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.cooldowns.put(String.valueOf(k), n.longValue()); });
        }
        p.classId = (String) map.get("class");
        p.subclassId = (String) map.get("subclass");
        p.level = map.get("level") instanceof Number n ? n.intValue() : 1;
        p.xp = map.get("xp") instanceof Number n ? n.doubleValue() : 0;
        p.mana = map.get("mana") instanceof Number n ? n.doubleValue() : 0;
        p.lastReset = map.get("last-reset") instanceof Number n ? n.longValue() : 0;
        if (map.get("kills") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.kills.put(String.valueOf(k), n.intValue()); });
        }
        if (map.get("skill-uses") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.skillUses.put(String.valueOf(k), n.intValue()); });
        }
        if (map.get("counters") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.counters.put(String.valueOf(k), n.doubleValue()); });
        }
        p.raceId = (String) map.get("race");
        if (map.get("traits") instanceof List<?> l) {
            l.forEach(o -> p.traits.add(String.valueOf(o)));
        }
        p.traitsRolled = Boolean.TRUE.equals(map.get("traits-rolled"));
        p.rerollsUsed = map.get("rerolls-used") instanceof Number n ? n.intValue() : 0;
        if (map.get("weaknesses") instanceof List<?> wl) {
            wl.forEach(o -> p.weaknesses.add(String.valueOf(o)));
        }
        p.weaknessesRolled = Boolean.TRUE.equals(map.get("weaknesses-rolled"));
        // Old saves (without these fields): roll already done = already confirmed
        p.traitsConfirmed = map.containsKey("traits-confirmed") ? Boolean.TRUE.equals(map.get("traits-confirmed")) : p.traitsRolled;
        p.weaknessesConfirmed = map.containsKey("weaknesses-confirmed") ? Boolean.TRUE.equals(map.get("weaknesses-confirmed")) : p.weaknessesRolled;
        p.weaknessRerollsUsed = map.get("weakness-rerolls-used") instanceof Number n ? n.intValue() : 0;
        p.jobId = (String) map.get("job");
        p.jobChangedAt = map.get("job-changed-at") instanceof Number n ? n.longValue() : 0;
        p.jobPromptDone = Boolean.TRUE.equals(map.get("job-prompt-done"));
        if (map.get("attributes") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.attributes.put(String.valueOf(k), n.intValue()); });
        }
        if (map.get("tree") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.treeNodes.put(String.valueOf(k), n.intValue()); });
        }
        p.bonusSkillPoints = map.get("bonus-skill-points") instanceof Number n ? n.intValue() : 0;
        p.bonusAttributePoints = map.get("bonus-attribute-points") instanceof Number n ? n.intValue() : 0;
        p.lastTreeReset = map.get("last-tree-reset") instanceof Number n ? n.longValue() : 0;
        p.lastAttributeReset = map.get("last-attribute-reset") instanceof Number n ? n.longValue() : 0;
        if (map.get("kits-received") instanceof List<?> l) {
            l.forEach(o -> p.kitsReceived.add(String.valueOf(o)));
        }
        if (map.get("job-levels") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.jobLevels.put(String.valueOf(k), n.intValue()); });
        }
        if (map.get("job-xp") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.jobXp.put(String.valueOf(k), n.doubleValue()); });
        }
        if (map.get("job-specs") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v != null) p.jobSpecs.put(String.valueOf(k), String.valueOf(v)); });
        }
        if (map.get("quest-stages") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.questStages.put(String.valueOf(k), n.intValue()); });
        }
        if (map.get("quest-progress") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.questProgress.put(String.valueOf(k), n.doubleValue()); });
        }
        if (map.get("quests-completed") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.questsCompleted.put(String.valueOf(k), n.longValue()); });
        }
        if (map.get("quest-counts") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.questCounts.put(String.valueOf(k), n.intValue()); });
        }
        if (map.get("quests-tracked") instanceof List<?> l) {
            l.forEach(o -> p.questsTracked.add(String.valueOf(o)));
        }
        if (map.get("quests-abandoned") instanceof List<?> l) {
            l.forEach(o -> p.questsAbandoned.add(String.valueOf(o)));
        }
        if (map.get("quests-offered") instanceof List<?> l) {
            l.forEach(o -> p.questsOffered.add(String.valueOf(o)));
        }
        p.tutorialOffered = Boolean.TRUE.equals(map.get("tutorial-offered"));
        p.questTrackerHidden = Boolean.TRUE.equals(map.get("quest-tracker-hidden"));
        if (map.get("titles") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.titles.put(String.valueOf(k), n.longValue()); });
        }
        p.equippedTitle = map.get("equipped-title") == null ? null : String.valueOf(map.get("equipped-title"));
        if (map.get("title-progress") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> { if (v instanceof Number n) p.titleProgress.put(String.valueOf(k), n.doubleValue()); });
        }
        return p.normalize();
    }
}
