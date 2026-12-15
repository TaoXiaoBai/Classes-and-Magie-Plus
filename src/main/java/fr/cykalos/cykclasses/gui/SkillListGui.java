package fr.cykalos.cykclasses.gui;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.model.SkillDefinition;
import fr.cykalos.cykclasses.skill.SkillService;
import fr.cykalos.cykclasses.util.ItemBuilder;
import fr.cykalos.cykclasses.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Shared read-only skill details and navigation. The equipped slot is not the library index. */
abstract class SkillListGui extends Gui {
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    protected int page;

    SkillListGui(CykClasses plugin, Player viewer, Component title, int page) {
        super(plugin, viewer, 6, title);
        this.page = page;
    }

    @Override
    public void open() {
        var profile = plugin.profiles().getIfLoaded(viewer.getUniqueId());
        if (profile == null || plugin.classes().effective(profile) == null) {
            viewer.closeInventory();
            plugin.messages().send(viewer, "no-class");
            return;
        }
        super.open();
    }

    protected int equippedSlot(PlayerProfile p, String id) { return plugin.loadout().slot(p, id); }

    @Override
    protected final void build() {
        PlayerProfile p = plugin.profiles().get(viewer);
        // Sort a copy, preserving registry order for equal levels and the original PAPI numbering.
        List<SkillDefinition> skills = new ArrayList<>(plugin.skills().skillsOf(p));
        skills.sort(Comparator.comparingInt(s -> s.unlockLevel));
        int pages = Math.max(1, Math.ceilDiv(skills.size(), SLOTS.length));
        page = Math.clamp(page, 0, pages - 1);
        int first = page * SLOTS.length;
        for (int i = 0; i < SLOTS.length && first + i < skills.size(); i++) {
            SkillDefinition s = skills.get(first + i);
            boolean unlocked = p.getLevel() >= s.unlockLevel;
            int equipped = equippedSlot(p, s.id);
            var mod = plugin.stats().skillMod(p, s.id);
            ItemBuilder item = new ItemBuilder(unlocked ? s.icon : Material.GRAY_DYE)
                    .name(s.name).glow(equipped >= 0);
            if (s.role != null && !s.role.isBlank()) item.lore("<gold>" + s.role);
            item.lore(Text.itemLore(s.description)).lore("");
            if (s.manaCost > 0) {
                item.lore(plugin.messages().item("gui.skill-mana", Text.ph("mana", Text.format(SkillService.manaCost(s, mod)))));
            }
            if (s.healthCost > 0) {
                item.lore(plugin.messages().item("gui.skill-health", Text.ph("health", Text.format(s.healthCost / 2) + "❤")));
            }
            item.lore(plugin.messages().item("gui.skill-cooldown", Text.ph("cooldown", Text.format(SkillService.cooldownMillis(s, mod) / 1000.0))));
            long left = plugin.skills().cooldownEnd(p, s) - System.currentTimeMillis();
            if (left > 0) item.lore(plugin.messages().item("bar-ui.remaining", Text.ph("seconds", Math.ceilDiv(left, 1000L))));
            if (s.cooldownGroup != null && !s.cooldownGroup.isBlank()) item.lore(plugin.messages().item("bar-ui.shared"));
            for (String id : s.requiresEquipped) {
                var required = plugin.skills().find(p, id);
                boolean present = equippedSlot(p, id) >= 0;
                item.lore(plugin.messages().item(present ? "bar-ui.required" : "bar-ui.missing",
                        Text.ph("skill", required == null ? id : Text.plain(required.name))));
            }
            item.lore(plugin.messages().item(unlocked ? "gui.skill-unlock" : "gui.skill-locked", Text.ph("level", s.unlockLevel)));
            if (equipped >= 0) item.lore(plugin.messages().item("bar-ui.equipped", Text.ph("slot", equipped + 1)));
            else if (unlocked) item.lore(plugin.messages().item("bar-ui.unequipped"));
            skill(SLOTS[i], item, s, unlocked);
        }
        set(4, new ItemBuilder(Material.BOOK).name(plugin.messages().item("bar-ui.page",
                Text.ph("page", page + 1), Text.ph("pages", pages))).build(), null);
        if (page > 0) set(47, new ItemBuilder(Material.ARROW).name(plugin.messages().item("bar-ui.previous")).build(),
                e -> { page--; open(); });
        if (page + 1 < pages) set(51, new ItemBuilder(Material.SPECTRAL_ARROW).name(plugin.messages().item("bar-ui.next")).build(),
                e -> { page++; open(); });
        set(53, new ItemBuilder(Material.BARRIER).name(plugin.messages().item("gui.close")).build(), e -> viewer.closeInventory());
        controls(p, skills);
        frame();
    }

    protected abstract void skill(int pos, ItemBuilder item, SkillDefinition skill, boolean unlocked);
    protected abstract void controls(PlayerProfile p, List<SkillDefinition> skills);
}
