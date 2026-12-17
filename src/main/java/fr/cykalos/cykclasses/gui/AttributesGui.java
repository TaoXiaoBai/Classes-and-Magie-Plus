package fr.cykalos.cykclasses.gui;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.content.AttributeDef;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.model.ClassStats;
import fr.cykalos.cykclasses.util.ItemBuilder;
import fr.cykalos.cykclasses.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Attribute point allocation. Click = +1, Shift + click = +5. */
public final class AttributesGui extends Gui {

    @Override
    protected boolean moduleEnabled() {
        return plugin.modules().attributes();
    }

    public AttributesGui(CykClasses plugin, Player viewer) {
        super(plugin, viewer, 4, plugin.messages().get("attributes.gui-title"));
    }

    @Override
    protected void build() {
        PlayerProfile p = plugin.profiles().get(viewer);
        List<AttributeDef> attrs = new ArrayList<>(plugin.content().attributes());
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        for (int i = 0; i < attrs.size() && i < slots.length; i++) {
            AttributeDef a = attrs.get(i);
            int value = p.getAttribute(a.id());
            ItemBuilder b = new ItemBuilder(a.icon())
                    .name(a.name() + " <gray>[<white>" + value + "</white>/" + a.max() + "]")
                    .lore(Text.itemLore(a.description()))
                    .lore("")
                    .lore(plugin.messages().raw("attributes.per-point"));
            a.perPoint().describe().forEach(l -> b.lore("<gray>• " + l));
            b.lore("").lore(plugin.messages().raw("attributes.click"));
            b.glow(value > 0);
            set(slots[i], b.build(), e -> {
                plugin.character().addAttribute(viewer, a, e.isShiftClick() ? 5 : 1);
                open();
            });
        }
        Summary s = new Summary(plugin.stats().stats(p), p.getLevel());
        ItemBuilder summary = new ItemBuilder(Material.BOOK)
                .name(plugin.messages().raw("attributes.points").replace("<points>", String.valueOf(plugin.stats().availableAttributePoints(p))))
                .lore(plugin.messages().raw("attributes.points-desc")
                        .replace("<per_level>", String.valueOf(plugin.getConfig().getInt("progression.attribute-points-per-level", 2))))
                .lore("")
                .lore(plugin.messages().raw("gui.stats-header"))
                .lore("<gray>• " + L("labels.max-health") + ": <white>" + s.maxHealth())
                .lore("<gray>• " + L("labels.max-mana") + ": <aqua>" + s.maxMana() + " <gray>(+" + s.regen() + "/" + L("ui.second") + ")")
                .lore("<gray>• " + L("labels.melee") + " <white>" + s.melee() + "</white> · " + L("labels.ranged") + " <white>" + s.ranged()
                        + "</white> · " + L("labels.magic") + " <white>" + s.magic())
                .lore("<gray>• " + L("labels.damage-taken") + " <white>" + s.taken() + "</white> · " + L("labels.crit") + " <white>"
                        + s.crit() + " <gray>(x" + s.multiplier() + ")")
                .lore("<gray>• " + L("labels.armor") + " <white>+" + s.armor() + "</white> · " + L("labels.speed") + " <white>" + s.speed());
        set(31, summary.build(), null);
        set(27, new ItemBuilder(Material.ARROW).name(plugin.messages().raw("gui.back")).build(), e -> new ClassSelectGui(plugin, viewer).open());
        set(29, new ItemBuilder(Material.TNT).name(plugin.messages().raw("attributes.reset-button"))
                .lore(plugin.messages().raw("tree.reset-desc")
                        .replace("<hours>", String.valueOf(plugin.getConfig().getLong("progression.attribute-reset-cooldown-hours", 24))))
                .build(), e -> {
            if (e.isShiftClick()) {
                plugin.character().resetAttributes(viewer, false);
                open();
            }
        });
        set(35, new ItemBuilder(Material.BARRIER).name(plugin.messages().raw("gui.close")).build(), e -> viewer.closeInventory());
        frame();
    }

    /** Formatted book values shared with PlaceholderAPI. */
    public record Summary(ClassStats s, int level) {
        public String maxHealth() { return Text.format(Math.ceil(20 + s.bonusHealth(level))); }
        public String maxMana() { return Text.format(Math.round(s.maxMana(level))); }
        public String regen() { return Text.format(s.regen(level)); }
        public String melee() { return Text.percent(s.meleeDamage); }
        public String ranged() { return Text.percent(s.rangedDamage); }
        public String magic() { return Text.percent(s.magicDamage); }
        public String taken() { return Text.percent(s.damageTaken); }
        public String crit() { return Math.round(s.critChance * 100) + "%"; }
        public String multiplier() { return Text.format(s.critMultiplier); }
        public String armor() { return Text.format(s.armor); }
        public String speed() { return Text.percent(1 + s.speed); }
    }

    private static String L(String key) {
        return fr.cykalos.cykclasses.config.Messages.text(key);
    }
}
