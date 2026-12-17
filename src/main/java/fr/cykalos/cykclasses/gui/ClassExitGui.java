package fr.cykalos.cykclasses.gui;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.util.ItemBuilder;
import fr.cykalos.cykclasses.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/** Confirmation belongs to this open inventory, not a reusable chat command. */
public final class ClassExitGui extends Gui {
    private ClassExitGui(CykClasses plugin, Player viewer) {
        super(plugin, viewer, 3, plugin.messages().get("class-exit.title"));
    }

    public static void request(CykClasses plugin, Player viewer) {
        if (plugin.classService().canReset(viewer)) new ClassExitGui(plugin, viewer).open();
    }

    static ItemStack button(CykClasses plugin, boolean confirm) {
        var msg = plugin.messages();
        var config = plugin.getConfig();
        ItemBuilder item = new ItemBuilder(confirm ? Material.RED_DYE : Material.OAK_DOOR)
                .name(msg.item(confirm ? "class-exit.confirm" : "class-exit.button"))
                .lore(msg.item(config.getBoolean("reset.keep-level", false) ? "class-exit.keep" : "class-exit.clear"))
                .lore(msg.item("class-exit.points"))
                .lore(msg.item("class-exit.skills"));
        item.lore(msg.item(config.getBoolean("reset.keep-race", true) ? "class-exit.keep-race" : "class-exit.race"));
        long minutes = config.getLong("reset.cooldown-minutes", 60);
        if (minutes > 0) item.lore(msg.item("class-exit.cooldown", Text.ph("time", Long.toString(minutes))));
        return item.lore(msg.item(confirm ? "class-exit.warning" : "class-exit.preview")).build();
    }

    @Override
    protected void build() {
        var current = plugin.classes().effective(plugin.profiles().get(viewer));
        if (current != null) set(13, new ItemBuilder(current.icon).name(current.name).build(), null);
        set(11, new ItemBuilder(Material.LIME_DYE).name(plugin.messages().item("class-exit.cancel")).build(),
                e -> viewer.closeInventory());
        set(15, button(plugin, true), e -> {
            if (e.getClick() != ClickType.LEFT || e.getWhoClicked() != viewer) return;
            viewer.closeInventory();
            if (current != plugin.classes().effective(plugin.profiles().get(viewer))) {
                plugin.messages().send(viewer, "class-exit.blocked");
                return;
            }
            plugin.classService().reset(viewer, false);
        });
        frame();
    }
}
