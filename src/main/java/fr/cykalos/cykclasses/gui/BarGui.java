package fr.cykalos.cykclasses.gui;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.model.SkillDefinition;
import fr.cykalos.cykclasses.skill.LoadoutService;
import fr.cykalos.cykclasses.util.ItemBuilder;
import fr.cykalos.cykclasses.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.List;

/** Select a destination first. Only LoadoutService may change the equipped skills. */
public final class BarGui extends SkillListGui {
    private int selected = -1;
    private final List<String> draft;
    private List<String> original;

    public BarGui(CykClasses plugin, Player viewer) {
        this(plugin, viewer, 0);
    }

    BarGui(CykClasses plugin, Player viewer, int page) {
        super(plugin, viewer, plugin.messages().get("bar-ui.title"), page);
        original = List.copyOf(plugin.profiles().get(viewer).bar());
        draft = new java.util.ArrayList<>(original);
    }

    @Override
    protected int equippedSlot(PlayerProfile p, String id) { return draft.indexOf(id); }

    @Override
    protected void skill(int pos, ItemBuilder item, SkillDefinition skill, boolean unlocked) {
        if (!unlocked || selected < 0) {
            if (unlocked) item.lore(plugin.messages().item("bar-ui.select"));
            set(pos, item.build(), null);
            return;
        }
        int target = selected;
        item.lore(plugin.messages().item("bar-ui.assign", Text.ph("slot", target + 1)));
        set(pos, item.build(), e -> {
            if (e.getClick() != ClickType.LEFT) return;
            int previous = draft.indexOf(skill.id);
            if (previous >= 0) draft.set(previous, draft.get(target));
            draft.set(target, skill.id);
            selected = -1;
            open();
        });
    }

    @Override
    protected void controls(PlayerProfile p, List<SkillDefinition> skills) {
        for (int i = 0; i < LoadoutService.SIZE; i++) {
            int index = i;
            String id = draft.get(index);
            var equipped = skills.stream().filter(s -> s.id.equals(id)).findFirst().orElse(null);
            var item = new ItemBuilder(equipped == null ? Material.LIGHT_GRAY_STAINED_GLASS_PANE : equipped.icon)
                    .name(plugin.messages().item("bar-ui.slot", Text.ph("slot", index + 1),
                            Text.ph("skill", equipped == null ? plugin.messages().raw("bar-ui.empty") : equipped.name)))
                    .glow(selected == index)
                    .lore(plugin.messages().item(selected == index ? "bar-ui.selected" : "bar-ui.pick"));
            if (equipped != null) item.lore(plugin.messages().item("bar-ui.clear"));
            set(36 + index, item.build(), e -> {
                if (e.getClick() == ClickType.LEFT) {
                    selected = selected == index ? -1 : index;
                } else if (e.getClick() == ClickType.RIGHT && equipped != null) {
                    draft.set(index, "");
                    selected = -1;
                } else return;
                open();
            });
        }
        set(45, new ItemBuilder(Material.ARROW).name(plugin.messages().item("gui.back")).build(),
                e -> new SkillsGui(plugin, viewer, page).open());
        String reason = plugin.loadout().reason(viewer);
        var guide = new ItemBuilder(Material.PAPER).name(plugin.messages().item("bar-ui.hint"))
                .lore(plugin.messages().item("bar-ui.swap"));
        if (!reason.isBlank()) guide.lore("<red>" + reason);
        set(49, guide.build(), null);
        set(44, new ItemBuilder(Material.LIME_DYE).name(plugin.messages().item("loadout.apply"))
                .lore(plugin.messages().item("loadout.draft")).glow(!draft.equals(original)).build(), e -> {
            if (e.getClick() != ClickType.LEFT) return;
            var live = plugin.profiles().getIfLoaded(viewer.getUniqueId());
            if (live == null || !original.equals(live.bar())) {
                plugin.messages().send(viewer, "loadout.stale");
                viewer.closeInventory();
                return;
            }
            if (plugin.loadout().submit(viewer, draft)) {
                original = List.copyOf(draft);
                selected = -1;
            }
            open();
        });
    }
}
