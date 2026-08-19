package org.example.EventKeys;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AimSwapListener implements Listener {
    private final JavaPlugin plugin;
    private final Map<UUID, AnchorTarget> firstAnchors = new HashMap<>();

    public AimSwapListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private static class AnchorTarget {
        final Entity entity;
        final Location location;

        AnchorTarget(Entity entity, Location location) {
            this.entity = entity;
            this.location = location;
        }

        Location getCurrentLocation() {
            return (entity != null && entity.isValid()) ? entity.getLocation() : location;
        }
    }

    @EventHandler
    public void onBowShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!AimSwapItem.isAimSwap(plugin, event.getBow())) return;

        if (event.getProjectile() instanceof Projectile arrow) {
            NamespacedKey key = new NamespacedKey(plugin, "aim_swap");
            arrow.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.5f, 1.5f);
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Projectile arrow) {
            NamespacedKey key = new NamespacedKey(plugin, "aim_swap");
            if (arrow.getPersistentDataContainer().has(key, PersistentDataType.BYTE)) {
                event.setDamage(0.0);
            }
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile arrow = event.getEntity();
        NamespacedKey key = new NamespacedKey(plugin, "aim_swap");
        if (!arrow.getPersistentDataContainer().has(key, PersistentDataType.BYTE)) return;

        if (!(arrow.getShooter() instanceof Player shooter)) return;

        UUID shooterID = shooter.getUniqueId();
        Entity hitEntity = event.getHitEntity();
        Location hitLoc = (hitEntity != null) ? hitEntity.getLocation() : arrow.getLocation();

        AnchorTarget currentShot = new AnchorTarget(hitEntity, hitLoc);
        arrow.remove();

        if (!firstAnchors.containsKey(shooterID)) {
            firstAnchors.put(shooterID, currentShot);

            shooter.sendActionBar("§b1/2!");
            shooter.playSound(shooter.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
            hitLoc.getWorld().spawnParticle(Particle.REVERSE_PORTAL, hitLoc, 30, 0.3, 0.5, 0.3, 0.1);
        } else {
            AnchorTarget targetA = firstAnchors.remove(shooterID);
            AnchorTarget targetB = currentShot;

            Location locA = targetA.getCurrentLocation();
            Location locB = targetB.getCurrentLocation();

            if (locA == null || locB == null) return;

            swapTargets(targetA, locA, targetB, locB);

            playSwapEffects(locA);
            playSwapEffects(locB);

            shooter.sendActionBar("§a2/2");
            shooter.sendActionBar("§aSwapping!");
            shooter.playSound(shooter.getLocation(), Sound.ITEM_CHORUS_FRUIT_TELEPORT, 1.0f, 1.0f);
        }
    }

    private void swapTargets(AnchorTarget targetA, Location locA, AnchorTarget targetB, Location locB) {
        if (targetA.entity != null && targetB.entity != null) {
            targetA.entity.teleport(locB);
            targetB.entity.teleport(locA);
        } else if (targetA.entity != null) {
            targetA.entity.teleport(locB);
        } else if (targetB.entity != null) {
            targetB.entity.teleport(locA);
        }
    }

    private void playSwapEffects(Location loc) {
        if (loc.getWorld() == null) return;
        loc.getWorld().spawnParticle(Particle.PORTAL, loc.clone().add(0, 1, 0), 60, 0.5, 0.8, 0.5, 0.2);
        loc.getWorld().spawnParticle(Particle.END_ROD, loc.clone().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.05);
        loc.getWorld().playSound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
    }
}