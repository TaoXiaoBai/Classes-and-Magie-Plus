package fr.cykalos.cykclasses.config;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.ScalarNode;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Filter invalid entries before constructing either registry. No changes to files on disk. */
public final class ProgressionValidation {
    private final Consumer<String> warn;
    private final Predicate<String> icon;
    private final Predicate<String> executor;

    ProgressionValidation(Consumer<String> warn, Predicate<String> icon, Predicate<String> executor) {
        this.warn = warn;
        this.icon = icon;
        this.executor = executor;
    }

    public static YamlConfiguration load(JavaPlugin plugin, String file, Predicate<String> executor) {
        var path = ConfigFiles.file(plugin, file);
        ConfigFiles.saveDefault(plugin, ConfigFiles.resource(file), path);
        try {
            return new ProgressionValidation(s -> plugin.getLogger().warning(file + ": " + s), name -> {
                var material = Material.matchMaterial(name);
                return material != null && !material.isAir() && material.isItem();
            }, executor).parse(Files.readString(path.toPath()));
        } catch (IOException | InvalidConfigurationException | org.yaml.snakeyaml.error.YAMLException ex) {
            plugin.getLogger().severe("Cannot load " + path + ": " + ex.getMessage());
            return new YamlConfiguration();
        }
    }

    YamlConfiguration parse(String text) throws InvalidConfigurationException {
        // Bukkit flattens duplicate YAML keys. Inspect the original mapping tuples first, including flow maps.
        Node document = new Yaml().compose(new StringReader(text));
        var yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        if (document instanceof MappingNode root) {
            duplicates(yaml, root, "", "", new HashSet<>());
        }
        if (yaml.isConfigurationSection("classes")) classes(yaml.getConfigurationSection("classes"));
        var trees = entries(yaml.getConfigurationSection("trees"));
        Map<String, Integer> treeCounts = new HashMap<>();
        for (var tree : trees) treeCounts.merge(id(tree), 1, Integer::sum);
        for (var tree : trees) {
            if (treeCounts.get(id(tree)) > 1) disable(tree, "duplicate tree id " + id(tree));
            else validate(tree.getConfigurationSection("nodes"), false, Map.of(), Map.of());
        }
        return yaml;
    }

    private void duplicates(YamlConfiguration yaml, MappingNode map, String path, String owner, Set<Node> stack) {
        if (!stack.add(map)) return;
        Map<String, String> first = new HashMap<>();
        for (var tuple : map.getValue()) {
            if (!(tuple.getKeyNode() instanceof ScalarNode key)) continue;
            String name = key.getValue();
            String field = path.isEmpty() ? name : path + "." + name;
            String entry = path.matches("classes|trees|classes\\.[^.]+\\.subclasses|classes\\.[^.]+(?:\\.subclasses\\.[^.]+)?\\.skills|trees\\.[^.]+\\.nodes")
                    ? field : owner;
            String previous = first.putIfAbsent(name, field);
            if (previous != null) {
                String remove = entry.isEmpty() ? field : entry;
                warn.accept(field + " (line " + (key.getStartMark().getLine() + 1) + "): duplicate YAML key; disabled " + remove);
                yaml.set(remove, null);
            }
            if (tuple.getValueNode() instanceof MappingNode nested) duplicates(yaml, nested, field, entry, stack);
        }
        stack.remove(map);
    }

    private static String id(ConfigurationSection item) {
        return item.getName().toLowerCase(Locale.ROOT);
    }

    private void disable(ConfigurationSection item, String reason) {
        warn.accept(item.getCurrentPath() + ": " + reason + "; disabled");
        item.getParent().set(item.getName(), null);
    }

    private List<ConfigurationSection> entries(ConfigurationSection root) {
        List<ConfigurationSection> items = new ArrayList<>();
        if (root != null) {
            for (String key : root.getKeys(false)) {
                var section = root.getConfigurationSection(key);
                if (section == null) {
                    warn.accept(root.getCurrentPath() + "." + key + ": expected mapping; disabled");
                    root.set(key, null);
                } else items.add(section);
            }
        }
        return items;
    }

    private void classes(ConfigurationSection root) {
        List<ConfigurationSection> routes = new ArrayList<>();
        Map<String, Integer> classCounts = new HashMap<>();
        Map<String, Integer> skillCounts = new HashMap<>();
        for (var base : entries(root)) {
            routes.add(base);
            routes.addAll(entries(base.getConfigurationSection("subclasses")));
        }
        for (var route : routes) {
            classCounts.merge(id(route), 1, Integer::sum);
            for (var skill : entries(route.getConfigurationSection("skills"))) skillCounts.merge(id(skill), 1, Integer::sum);
        }
        Map<String, Map<String, Set<String>>> baseSkills = new HashMap<>();
        for (var route : routes) {
            if (classCounts.get(id(route)) > 1) {
                disable(route, "duplicate class id " + id(route));
                continue;
            }
            if (!icon.test(route.getString("icon", ""))) {
                disable(route, "missing or invalid icon");
                continue;
            }
            boolean base = route.getParent() == root;
            var inherited = base ? Map.<String, Set<String>>of() : baseSkills.getOrDefault(id(route.getParent().getParent()), Map.of());
            var valid = validate(route.getConfigurationSection("skills"), true, inherited, skillCounts);
            if (base) baseSkills.put(id(route), valid);
        }
    }

    /** Resolve in dependency order so invalid definitions also disable their dependants, never unrelated siblings. */
    private Map<String, Set<String>> validate(ConfigurationSection root, boolean skills, Map<String, Set<String>> inherited,
                                 Map<String, Integer> skillCounts) {
        var items = entries(root);
        String field = skills ? "requires-equipped" : "requires";
        Map<String, Integer> counts = new HashMap<>(skillCounts);
        Map<Integer, Integer> slots = new HashMap<>();
        if (!skills) for (var item : items) {
            counts.merge(id(item), 1, Integer::sum);
            int slot = slot(item);
            if (slot >= 0) slots.merge(slot, 1, Integer::sum);
        }
        Map<String, ConfigurationSection> pending = new LinkedHashMap<>();
        for (var item : items) {
            String type = item.getString("type", item.getName()).toUpperCase(Locale.ROOT);
            if (counts.get(id(item)) > 1) disable(item, "duplicate id " + id(item));
            else if (!icon.test(item.getString("icon", ""))) disable(item, "missing or invalid icon");
            else if (skills && !executor.test(type)) disable(item, "no executor for type " + type);
            else if (!skills && slot(item) < 0) disable(item, "invalid coordinates: x=0..8, y=0..4 required");
            else if (!skills && slots.get(slot(item)) > 1) disable(item, "overlapping slot " + slot(item));
            else if (item.contains(field) && (!item.isList(field) || item.getList(field).stream().anyMatch(v -> !(v instanceof String)))) {
                disable(item, field + " must be a list of IDs");
            } else {
                if (!skills) {
                    try { fr.cykalos.cykclasses.content.TreeUnlock.parse(item.get("unlocks")); }
                    catch (IllegalArgumentException bad) { disable(item, bad.getMessage()); continue; }
                }
                pending.put(id(item), item);
            }
        }
        Map<String, Set<String>> resolved = new HashMap<>(inherited);
        int before;
        do {
            before = pending.size();
            var iterator = pending.values().iterator();
            while (iterator.hasNext()) {
                var item = iterator.next();
                List<String> deps = item.getStringList(field).stream().map(v -> v.toLowerCase(Locale.ROOT)).toList();
                if (deps.stream().anyMatch(pending::containsKey)) continue;
                iterator.remove();
                if (!resolved.keySet().containsAll(deps)) {
                    disable(item, "missing or unavailable " + field + ": " + deps);
                    continue;
                }
                Set<String> closure = new HashSet<>();
                closure.add(id(item));
                for (String dep : deps) closure.addAll(resolved.get(dep));
                if (skills && closure.size() > 8) disable(item, "requires more than 8 equipped skills: " + closure);
                else resolved.put(id(item), closure);
            }
        } while (pending.size() < before);
        for (var item : pending.values()) disable(item, "cycle in " + field + " chain: " + item.getStringList(field));
        return resolved;
    }

    private static int slot(ConfigurationSection item) {
        int x = item.getInt("x", -1), y = item.getInt("y", -1);
        return item.isInt("x") && item.isInt("y") && x >= 0 && x <= 8 && y >= 0 && y <= 4 ? y * 9 + x : -1;
    }
}
