package fr.cykalos.cykclasses.gui;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.model.RpgClass;
import fr.cykalos.cykclasses.model.SkillDefinition;
import fr.cykalos.cykclasses.util.ItemBuilder;
import fr.cykalos.cykclasses.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Skill library: navigation only, never casts or changes the loadout. */
public final class SkillsGui extends SkillListGui {
    public SkillsGui(CykClasses plugin, Player viewer) {
        this(plugin, viewer, 0);
    }

    SkillsGui(CykClasses plugin, Player viewer, int page) {
        super(plugin, viewer, title(plugin, viewer), page);
    }

    private static net.kyori.adventure.text.Component title(CykClasses plugin, Player viewer) {
        var p = plugin.profiles().getIfLoaded(viewer.getUniqueId());
        RpgClass rc = p == null ? null : plugin.classes().effective(p);
        return plugin.messages().get("gui.skills-title", Text.ph("class", rc == null ? "?" : Text.plain(rc.name)));
    }

    @Override
    protected void skill(int pos, ItemBuilder item, SkillDefinition skill, boolean unlocked) {
        set(pos, item.build(), null);
    }

    @Override
    protected void controls(PlayerProfile p, List<SkillDefinition> skills) {
        set(45, new ItemBuilder(Material.ARROW).name(plugin.messages().item("gui.back")).build(),
                e -> new ClassSelectGui(plugin, viewer).open());
        set(49, new ItemBuilder(Material.WRITABLE_BOOK).name(plugin.messages().item("bar-ui.title"))
                .lore(plugin.messages().item("bar-ui.hint")).build(), e -> new BarGui(plugin, viewer, page).open());
    }
}
