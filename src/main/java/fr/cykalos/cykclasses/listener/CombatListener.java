package fr.cykalos.cykclasses.listener;

import fr.cykalos.cykclasses.CykClasses;
import fr.cykalos.cykclasses.data.PlayerProfile;
import fr.cykalos.cykclasses.model.ClassStats;
import fr.cykalos.cykclasses.model.Flaw;
import fr.cykalos.cykclasses.model.RpgClass;
import fr.cykalos.cykclasses.service.CombatService;
import fr.cykalos.cykclasses.service.CombatService.DamageKind;
import fr.cykalos.cykclasses.skill.impl.ArcherSkills;
import fr.cykalos.cykclasses.util.Fx;
import fr.cykalos.cykclasses.util.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Applies stats, weaknesses and temporary states to damage.
 */
public final class CombatListener implements Listener {

    private final CykClasses plugin;
    private final NamespacedKey explosiveKey;
    private final Map<UUID, Long> penaltyMessage = new HashMap<>();

    public CombatListener(CykClasses plugin) {
        this.plugin = plugin;
        this.explosiveKey = new NamespacedKey(plugin, ArcherSkills.EXPLOSIVE_KEY);
    }

    // ------------------------------------------------------------ Attaquant

    /** A stunned entity (Shadow step…) can neither attack nor target. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onStunnedAttack(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        if (plugin.combat().isStunned(damager)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onStunnedTarget(org.bukkit.event.entity.EntityTargetLivingEntityEvent event) {
        if (event.getTarget() != null && plugin.combat().isStunned(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        Player attacker = null;
        DamageKind kind = DamageKind.MELEE;
        if (damager instanceof Player p) {
            attacker = p;
        } else if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
            kind = DamageKind.RANGED;
        }

        // Party without friendly fire: no hits between members.
        if (attacker != null && event.getEntity() instanceof Player victimPlayer
                && plugin.parties().isProtectedAlly(attacker, victimPlayer)) {
            event.setCancelled(true);
            return;
        }

        double damage = event.getDamage();

        // Hunter's mark: bonus whoever the attacker is.
        CombatService.Mark mark = plugin.combat().markOf(event.getEntity());
        if (mark != null) {
            damage *= 1 + mark.bonus();
        }

        if (attacker != null) {
            PlayerProfile profile = plugin.profiles().get(attacker);
            RpgClass rc = plugin.classes().effective(profile);
            profile.touchCombat();
            if (rc != null) {
                boolean skill = plugin.combat().isDealingSkillDamage(attacker.getUniqueId());
                CombatService.Status st = plugin.combat().statusIfPresent(attacker.getUniqueId());
                long now = System.currentTimeMillis();
                if (!skill) {
                    ClassStats s = plugin.stats().stats(profile);
                    damage *= kind == DamageKind.MELEE ? s.meleeDamage : s.rangedDamage;
                    damage *= weaponPenalty(attacker, rc);
                    if (kind == DamageKind.MELEE && s.critChance > 0 && ThreadLocalRandom.current().nextDouble() < s.critChance) {
                        damage *= s.critMultiplier;
                        plugin.hud().markCritical(event.getEntity());
                        Fx.particle(event.getEntity().getLocation().add(0, 1, 0), Particle.CRIT, 12, 0.3, 0.2);
                    }
                    if (st != null && kind == DamageKind.MELEE) {
                        if (st.empoweredUntil > now) {
                            damage *= st.empoweredMultiplier;
                            st.empoweredUntil = 0;
                            Fx.particle(event.getEntity().getLocation().add(0, 1, 0), Particle.EXPLOSION, 1, 0, 0);
                            attacker.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.6f, 1.6f));
                        }
                        if (st.poisonCharges > 0 && event.getEntity() instanceof LivingEntity victim) {
                            st.poisonCharges--;
                            fr.cykalos.cykclasses.skill.impl.MidSkills.poison(plugin, attacker, victim,
                                    new PotionEffect(PotionEffectType.POISON, st.poisonTicks, st.poisonAmplifier, false, true, true));
                        }
                    }
                }
                if (st != null && st.rageUntil > now) {
                    damage *= 1 + st.rageBonus;
                    double heal = damage * st.rageLifesteal;
                    var max = attacker.getAttribute(Attribute.MAX_HEALTH);
                    if (max != null && !fr.cykalos.cykclasses.skill.impl.WarriorRoutes.deferDraught(plugin, attacker, event, heal)) {
                        attacker.setHealth(Math.min(max.getValue(), attacker.getHealth() + heal));
                    }
                }
                Flaw.Kind flawKind = skill ? Flaw.Kind.SKILL : kind == DamageKind.RANGED ? Flaw.Kind.RANGED : Flaw.Kind.MELEE;
                String[] targetNames = entityNames(event.getEntity());
                for (Flaw f : plugin.stats().flaws(profile)) {
                    if (f.type == Flaw.Type.DAMAGE_DEALT && (f.kinds.isEmpty() || f.kinds.contains(flawKind))
                            && Flaw.matchesName(f.targets, targetNames) && f.active(attacker)) {
                        damage *= f.multiplier;
                    }
                }
                if (!skill) {
                    profile.addCounter("damage_dealt", damage);
                }
            }
        }
        event.setDamage(Math.max(0, damage));
    }

    private double weaponPenalty(Player attacker, RpgClass rc) {
        ItemStack hand = attacker.getInventory().getItemInMainHand();
        double mult = 1.0;
        for (Flaw f : plugin.stats().flaws(plugin.profiles().get(attacker))) {
            if (f.type == Flaw.Type.WEAPON_PENALTY && f.matches(hand.getType()) && f.active(attacker)) {
                mult *= f.multiplier;
            }
        }
        if (mult < 1.0) {
            long now = System.currentTimeMillis();
            Long last = penaltyMessage.get(attacker.getUniqueId());
            if (last == null || now - last > 30_000) {
                penaltyMessage.put(attacker.getUniqueId(), now);
                plugin.messages().send(attacker, "flaw-weapon-penalty", Text.ph("penalty", Text.percent(mult)));
            }
        }
        return mult;
    }

    // ------------------------------------------------------------ Victime

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        PlayerProfile profile = plugin.profiles().getIfLoaded(victim.getUniqueId());
        if (profile == null) {
            return;
        }
        RpgClass rc = plugin.classes().effective(profile);
        if (rc == null) {
            return;
        }
        long now = System.currentTimeMillis();
        CombatService.Status st = plugin.combat().statusIfPresent(victim.getUniqueId());

        // Parade
        if (st != null && st.parryUntil > now && event instanceof EntityDamageByEntityEvent byEntity) {
            LivingEntity source = null;
            if (byEntity.getDamager() instanceof LivingEntity le) {
                source = le;
            } else if (byEntity.getDamager() instanceof Projectile proj && proj.getShooter() instanceof LivingEntity le) {
                source = le;
            }
            st.parryUntil = 0;
            event.setCancelled(true);
            victim.playSound(Sound.sound(Key.key("item.shield.block"), Sound.Source.PLAYER, 1f, 1.8f));
            Fx.particle(victim.getLocation().add(0, 1, 0), Particle.ENCHANTED_HIT, 20, 0.4, 0.2);
            if (source != null && plugin.combat().isValidTarget(victim, source)) {
                fr.cykalos.cykclasses.skill.impl.AssassinRoutes.parried(plugin, victim, source, byEntity);
                plugin.combat().damage(victim, source, st.parryCounter, DamageKind.MELEE);
            }
            return;
        }

        String cause = event.getCause().name();
        double damage = event.getDamage() * plugin.stats().stats(profile).damageTaken;
        Entity source = null;
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            source = byEntity.getDamager();
            if (source instanceof Projectile proj && proj.getShooter() instanceof Entity shooter) {
                source = shooter;
            }
        }
        String[] sourceNames = entityNames(source);
        for (Flaw f : plugin.stats().flaws(profile)) {
            if (f.type == Flaw.Type.DAMAGE_TAKEN && f.matchesCause(cause)
                    && (f.damagers.isEmpty() || (source != null && Flaw.matchesName(f.damagers, sourceNames)))
                    && f.active(victim)) {
                damage *= f.multiplier;
            }
        }

        // Mana shield: part of the damage is paid with mana (1 damage = 2 mana).
        if (st != null && st.manaShieldUntil > now && damage > 0) {
            double absorbed = damage * st.manaShieldRatio;
            double cost = absorbed * 2;
            if (profile.getMana() < cost) {
                absorbed = profile.getMana() / 2;
                cost = profile.getMana();
            }
            profile.setMana(profile.getMana() - cost);
            damage -= absorbed;
            if (absorbed > 0) {
                Fx.particle(victim.getLocation().add(0, 1, 0), Particle.ENCHANT, 15, 0.4, 0.5);
            }
        }

        event.setDamage(Math.max(0, damage));
        profile.addCounter("damage_taken", damage);
        if (event instanceof EntityDamageByEntityEvent) {
            profile.touchCombat();
        }
    }

    /** Names usable in damagers / targets: entity type and "MYTHIC:Name" for MythicMobs mobs. */
    private String[] entityNames(Entity entity) {
        if (entity == null) {
            return new String[0];
        }
        String mythic = plugin.mythic() == null ? null
                : plugin.mythic().info(entity).map(i -> "MYTHIC:" + i.internalName()).orElse(null);
        return new String[]{entity.getType().name(), mythic};
    }

    // ------------------------------------------------------------ Divers

    /**
     * Arrow shot with a bow by a player: like skill arrows, it hits even if the target has just
     * taken damage (otherwise it bounces off, for example on a zombie burning in the sun).
     * config.yml → combat.bow-ignores-hit-delay. Crossbows are not affected (Multishot).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBowShot(org.bukkit.event.entity.EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player && event.getBow() != null
                && event.getBow().getType() == org.bukkit.Material.BOW
                && event.getProjectile() instanceof AbstractArrow arrow
                && plugin.getConfig().getBoolean("combat.bow-ignores-hit-delay", true)) {
            arrow.getPersistentDataContainer().set(ArcherSkills.SKILL_ARROW_KEY, PersistentDataType.BYTE, (byte) 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof AbstractArrow arrow)) {
            return;
        }
        // Skill arrow: the target must not be protected by its short invulnerability delay
        // (otherwise the arrow bounces off without damage right after another hit)
        if (arrow.getPersistentDataContainer().has(ArcherSkills.SKILL_ARROW_KEY)
                && event.getHitEntity() instanceof LivingEntity target) {
            target.setNoDamageTicks(0);
        }
        Double power = arrow.getPersistentDataContainer().get(explosiveKey, PersistentDataType.DOUBLE);
        if (power == null) {
            return;
        }
        Entity shooter = arrow.getShooter() instanceof Entity e ? e : null;
        arrow.getWorld().createExplosion(arrow.getLocation(), power.floatValue(), false, false, shooter);
        arrow.remove();
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        var prof = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (prof == null || !prof.hasClass()) {
            return;
        }
        for (Flaw f : plugin.stats().flaws(prof)) {
            if (f.type == Flaw.Type.HEALING_REDUCTION && f.active(player)) {
                event.setAmount(event.getAmount() * f.multiplier);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExhaustion(EntityExhaustionEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        var prof = plugin.profiles().getIfLoaded(player.getUniqueId());
        if (prof == null || !prof.hasClass()) {
            return;
        }
        for (Flaw f : plugin.stats().flaws(prof)) {
            if (f.type == Flaw.Type.HUNGER && f.active(player)) {
                event.setExhaustion(event.getExhaustion() * (float) f.multiplier);
            }
        }
    }
}
