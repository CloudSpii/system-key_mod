package org.example.EventKeys;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.type.Sapling;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Iterator;

public class TreeHeartListener implements Listener {
    private final JavaPlugin plugin;

    public TreeHeartListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // =========================================================================
    // MANUAL COORDINATES SETTING
    // =========================================================================
    public Location getTeleportTarget(Player player) {
        // Change these values to your desired coordinates:
        double x = -30;
        double y = 64.0;
        double z = -75;
        float yaw = 0.0f;   // Rotation angle (0 = South, 90 = West, 180 = North, 270 = East)
        float pitch = 0.0f; // Head tilt angle (-90 = Up, 90 = Down)

        // Target world name (e.g., "world", "world_nether", "world_the_end")
        // Uses player's current world as fallback if target world isn't found
        World targetWorld = Bukkit.getWorld("world");
        if (targetWorld == null) {
            targetWorld = player.getWorld();
        }

        return new Location(targetWorld, x, y, z, yaw, pitch);
    }
    // =========================================================================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLethalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        if (player.getHealth() - event.getFinalDamage() <= 0) {
            ItemStack offHandItem = player.getInventory().getItemInOffHand();

            if (TreeHeartItem.isTreeHeart(plugin, offHandItem)) {
                long worldTime = player.getWorld().getFullTime();

                if (TreeHeartItem.isTotemOnCooldown(plugin, offHandItem, worldTime)) {
                    player.sendActionBar("§cTree Heart Totem is on cooldown!");
                    return;
                }

                event.setCancelled(true);
                player.setHealth(4.0);
                player.clearActivePotionEffects();

                TreeHeartItem.setTotemCooldown(plugin, offHandItem, worldTime);

                Location destination = getTeleportTarget(player);
                player.teleport(destination);

                // Sound & particle FX at destination
                player.playSound(destination, Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
                player.playSound(destination, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.5f);
                destination.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, destination.clone().add(0, 1, 0), 50, 0.5, 0.5, 0.5, 0.1);

                player.sendActionBar("§6The world tree saved your life!");
            }
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (TreeHeartItem.isTreeHeart(plugin, event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar("§cThe Tree Heart cannot be planted!");
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Iterator<ItemStack> iterator = event.getDrops().iterator();

        while (iterator.hasNext()) {
            ItemStack drop = iterator.next();
            if (TreeHeartItem.isTreeHeart(plugin, drop)) {
                iterator.remove();

                Location targetLoc = getTeleportTarget(player);
                targetLoc.getWorld().dropItemNaturally(targetLoc, drop);
            }
        }
    }

    public static void growNearbyPlants(Player player) {
        Location center = player.getLocation();
        int radius = 10;

        for (int x = -radius; x <= radius; x++) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Block block = center.getBlock().getRelative(x, y, z);

                    if (block.getBlockData() instanceof Ageable crop) {
                        if (crop.getAge() < crop.getMaximumAge()) {
                            int newAge = Math.min(crop.getAge() + 1, crop.getMaximumAge());
                            crop.setAge(newAge);
                            block.setBlockData(crop);
                            block.getWorld().spawnParticle(Particle.WAX_ON, block.getLocation().add(0.5, 0.5, 0.5), 2);
                        }
                    }
                    else if (block.getBlockData() instanceof Sapling) {
                        block.applyBoneMeal(BlockFace.UP);
                        block.getWorld().spawnParticle(Particle.WAX_ON, block.getLocation().add(0.5, 0.5, 0.5), 3);
                    }
                }
            }
        }
    }
}