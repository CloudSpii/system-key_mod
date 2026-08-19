package org.example.EventKeys;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class VoidEyeListener implements Listener {
    private final JavaPlugin plugin;

    public VoidEyeListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // 1. Right-Click: Summon Temporary 1-Block Frameless End Portal
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (!VoidEyeItem.isVoidEye(plugin, item)) return;

        if (event.getAction().name().contains("RIGHT_CLICK")) {
            event.setCancelled(true);

            Block targetBlock = player.getTargetBlockExact(5);
            Location spawnLoc = (targetBlock != null)
                    ? targetBlock.getRelative(event.getBlockFace()).getLocation()
                    : player.getLocation().add(player.getLocation().getDirection().multiply(2));

            Block portalBlock = spawnLoc.getBlock();
            if (portalBlock.getType() != Material.AIR) return;

            // Place single frameless portal block
            portalBlock.setType(Material.END_PORTAL);

            player.playSound(spawnLoc, Sound.BLOCK_END_PORTAL_SPAWN, 1.0f, 1.0f);
            spawnLoc.getWorld().spawnParticle(Particle.REVERSE_PORTAL, spawnLoc.add(0.5, 0.5, 0.5), 50, 0.3, 0.3, 0.3, 0.1);
            player.sendActionBar("§3Opened Void Tear...");

            // Automatically clean up the portal block after 15 seconds
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (portalBlock.getType() == Material.END_PORTAL) {
                    portalBlock.setType(Material.AIR);
                    portalBlock.getWorld().spawnParticle(Particle.SMOKE, portalBlock.getLocation().add(0.5, 0.5, 0.5), 20, 0.2, 0.2, 0.2, 0.05);
                }
            }, 300L); // 300 ticks = 15 seconds
        }
    }

    // 2. Intercept Portal Teleports to Handle Nether -> End and End -> Overworld
    @EventHandler
    public void onPortal(PlayerPortalEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.END_PORTAL) {
            World currentWorld = event.getFrom().getWorld();
            if (currentWorld == null) return;

            // From Nether or Overworld -> Send to End
            if (currentWorld.getEnvironment() == World.Environment.NETHER || currentWorld.getEnvironment() == World.Environment.NORMAL) {
                World endWorld = Bukkit.getWorld("world_the_end");
                if (endWorld != null) {
                    event.setTo(endWorld.getSpawnLocation());
                }
            }
            // From End -> Send to Overworld Spawn
            else if (currentWorld.getEnvironment() == World.Environment.THE_END) {
                World overworld = Bukkit.getWorld("world");
                if (overworld != null) {
                    event.setTo(overworld.getSpawnLocation());
                }
            }
        }
    }

    // ORIGINAL VOID PROTECTION: Temporary Barrier Block Below Player
    public static void checkVoidProtection(JavaPlugin plugin, Player player) {
        boolean hasEye = false;
        for (ItemStack item : player.getInventory().getContents()) {
            if (VoidEyeItem.isVoidEye(plugin, item)) {
                hasEye = true;
                break;
            }
        }

        if (!hasEye) return;

        World world = player.getWorld();
        double minHeight = world.getMinHeight(); // Minimum world Y (-64 in overworld, 0 in Nether/End)

        // Trigger if player falls near or below the world min height
        if (player.getLocation().getY() <= minHeight + 2) {
            Location safeLoc = player.getLocation().clone();
            safeLoc.setY(minHeight + 1);

            // Set a temporary solid barrier underneath the player so they can walk
            Block floorBlock = safeLoc.getBlock();
            if (floorBlock.getType() == Material.AIR || floorBlock.getType() == Material.VOID_AIR) {
                floorBlock.setType(Material.BARRIER);

                // Teleport player safely 1 block above damage zone
                Location playerStandLoc = safeLoc.clone().add(0, 1, 0);
                playerStandLoc.setYaw(player.getLocation().getYaw());
                playerStandLoc.setPitch(player.getLocation().getPitch());
                player.teleport(playerStandLoc);

                player.setVelocity(player.getVelocity().setY(0));
                player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation(), 15, 0.3, 0.1, 0.3, 0.02);
                player.sendActionBar("§3The Abyss holds you above the void!");

                // Remove the barrier block after 3 seconds
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (floorBlock.getType() == Material.BARRIER) {
                        floorBlock.setType(Material.AIR);
                    }
                }, 60L);
            }
        }
    }
}