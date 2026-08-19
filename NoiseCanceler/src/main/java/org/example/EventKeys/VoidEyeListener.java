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
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class VoidEyeListener implements Listener {
    private final JavaPlugin plugin;
    // Tracks active barrier locations for each player
    private static final Map<UUID, Set<Location>> activeBarriers = new HashMap<>();
    // Tracks active portal block per player
    private static final Map<UUID, Block> activePortals = new HashMap<>();
    // Tracks portal placement cooldowns (Player UUID -> Timestamp in ms)
    private static final Map<UUID, Long> portalCooldowns = new HashMap<>();

    public VoidEyeListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // Helper method to check if player holds or carries Void Eye
    private boolean hasVoidEye(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (VoidEyeItem.isVoidEye(plugin, item)) {
                return true;
            }
        }
        return false;
    }

    // Helper to safely close and remove an active portal
    private static void closeActivePortal(UUID playerId) {
        Block oldPortal = activePortals.remove(playerId);
        if (oldPortal != null && oldPortal.getType() == Material.END_PORTAL) {
            oldPortal.setType(Material.AIR);
            oldPortal.getWorld().spawnParticle(Particle.SMOKE, oldPortal.getLocation().add(0.5, 0.5, 0.5), 20, 0.2, 0.2, 0.2, 0.05);
        }
    }

    // 1. Right-Click: Summon Single End Portal (Closes old portal if present, 5-second cooldown)
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (!VoidEyeItem.isVoidEye(plugin, item)) return;

        if (event.getAction().name().contains("RIGHT_CLICK")) {
            event.setCancelled(true);

            // Cooldown Check (5 seconds = 5000ms)
            long currentTime = System.currentTimeMillis();
            long lastUsed = portalCooldowns.getOrDefault(player.getUniqueId(), 0L);
            long cooldownTime = 500L;

            if (currentTime - lastUsed < cooldownTime) {
                long secondsLeft = (cooldownTime - (currentTime - lastUsed)) / 1000L + 1;
                player.sendActionBar("§cPortal on cooldown! Wait " + secondsLeft + "s...");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.2f);
                return;
            }

            // Destroy previous portal before spawning a new one
            closeActivePortal(player.getUniqueId());

            Block targetBlock = player.getTargetBlockExact(5);
            Location spawnLoc = (targetBlock != null)
                    ? targetBlock.getRelative(event.getBlockFace()).getLocation()
                    : player.getLocation().add(player.getLocation().getDirection().multiply(2));

            Block portalBlock = spawnLoc.getBlock();
            if (portalBlock.getType() != Material.AIR) return;

            // Apply Cooldown Timestamp
            portalCooldowns.put(player.getUniqueId(), currentTime);

            portalBlock.setType(Material.END_PORTAL);
            activePortals.put(player.getUniqueId(), portalBlock);

            player.playSound(spawnLoc, Sound.BLOCK_END_PORTAL_SPAWN, 1.0f, 1.0f);
            spawnLoc.getWorld().spawnParticle(Particle.REVERSE_PORTAL, spawnLoc.clone().add(0.5, 0.5, 0.5), 50, 0.3, 0.3, 0.3, 0.1);
            player.sendActionBar("§3Opened Void Tear...");

            // Automatically clean up portal after 15 seconds if not used
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (activePortals.get(player.getUniqueId()) == portalBlock) {
                    closeActivePortal(player.getUniqueId());
                }
            }, 300L); // 15 seconds
        }
    }

    // 2. Intercept Portal Teleports & Close Portal On Use
    @EventHandler
    public void onPortal(PlayerPortalEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.END_PORTAL) {
            Player player = event.getPlayer();
            World currentWorld = event.getFrom().getWorld();
            if (currentWorld == null) return;

            // Close active portal immediately when passing through
            closeActivePortal(player.getUniqueId());

            if (currentWorld.getEnvironment() == World.Environment.NETHER || currentWorld.getEnvironment() == World.Environment.NORMAL) {
                World endWorld = Bukkit.getWorld("world_the_end");
                if (endWorld != null) {
                    event.setTo(endWorld.getSpawnLocation());
                }
            } else if (currentWorld.getEnvironment() == World.Environment.THE_END) {
                World overworld = Bukkit.getWorld("world");
                if (overworld != null) {
                    event.setTo(overworld.getSpawnLocation());
                }
            }
        }
    }

    // 3. Fall Damage Immunity Guard
    @EventHandler
    public void onFallDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            if (hasVoidEye(player)) {
                if (player.getLocation().getY() <= player.getWorld().getMinHeight() + 6) {
                    event.setCancelled(true);
                    player.setFallDistance(0);
                }
            }
        }
    }

    // 4. Real-Time Event-Driven 3x3 Barrier Platform
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        Set<Location> playerBarriers = activeBarriers.computeIfAbsent(uuid, k -> new HashSet<>());

        World world = player.getWorld();
        double minHeight = world.getMinHeight();
        double playerY = player.getLocation().getY();

        // Check if player carries Void Eye and approaches the void floor
        if (hasVoidEye(player) && playerY <= minHeight + 8) {
            double platformY = minHeight + 1;
            Location playerLoc = player.getLocation();
            Set<Location> newBarriers = new HashSet<>();

            // Generate 3x3 barrier floor around player's X/Z coordinates
            int centerBlockX = playerLoc.getBlockX();
            int centerBlockZ = playerLoc.getBlockZ();

            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    Location targetLoc = new Location(world, centerBlockX + x, platformY, centerBlockZ + z);
                    Block block = targetLoc.getBlock();

                    if (block.getType() == Material.AIR || block.getType() == Material.VOID_AIR || block.getType() == Material.BARRIER) {
                        block.setType(Material.BARRIER);
                        newBarriers.add(targetLoc);
                    }
                }
            }

            // Snap player safely onto top of the barrier if they fall past it
            if (playerY < platformY + 1.0) {
                Location safeStandLoc = new Location(world, playerLoc.getX(), platformY + 1.0, playerLoc.getZ(), playerLoc.getYaw(), playerLoc.getPitch());
                player.teleport(safeStandLoc);
                player.setVelocity(player.getVelocity().setY(0));
            }

            player.setFallDistance(0);

            // Clean up barriers left behind as the player moves
            Iterator<Location> iterator = playerBarriers.iterator();
            while (iterator.hasNext()) {
                Location oldLoc = iterator.next();
                if (!newBarriers.contains(oldLoc)) {
                    if (oldLoc.getBlock().getType() == Material.BARRIER) {
                        oldLoc.getBlock().setType(Material.AIR);
                    }
                    iterator.remove();
                }
            }

            playerBarriers.addAll(newBarriers);
            player.sendActionBar("§3The Abyss holds you above the void!");
            player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation(), 2, 0.2, 0.1, 0.2, 0.01);
        } else {
            // Remove barriers when player leaves the void height or drops the item
            if (!playerBarriers.isEmpty()) {
                for (Location loc : playerBarriers) {
                    if (loc.getBlock().getType() == Material.BARRIER) {
                        loc.getBlock().setType(Material.AIR);
                    }
                }
                playerBarriers.clear();
            }
        }
    }

    // Static cleanup method for external tasks or player disconnects
    public static void checkVoidProtection(JavaPlugin plugin, Player player) {
        // Handled automatically via onPlayerMove event
    }
}