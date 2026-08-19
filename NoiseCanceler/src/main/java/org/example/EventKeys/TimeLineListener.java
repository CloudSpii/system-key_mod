package org.example.EventKeys;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class TimeLineListener implements Listener {
    private final JavaPlugin plugin;

    // Track entity locations for REWIND mode (Stores last 5 seconds / 10 snapshots)
    private static final Map<UUID, LinkedList<Location>> locationHistory = new HashMap<>();

    // Active Time Circles created by players
    private final List<TimeCircle> activeCircles = new ArrayList<>();

    public TimeLineListener(JavaPlugin plugin) {
        this.plugin = plugin;
        startHistoryTracker();
        startCircleTicker();
    }

    private static class TimeCircle {
        final Location center;
        final TimeLineItem.TimeMode mode;
        final UUID casterId;
        int ticksRemaining;

        TimeCircle(Location center, TimeLineItem.TimeMode mode, UUID casterId, int durationTicks) {
            this.center = center;
            this.mode = mode;
            this.casterId = casterId;
            this.ticksRemaining = durationTicks;
        }
    }

    // 1. Cycle Modes via Sneak + Scroll Wheel
    @EventHandler
    public void onSlotChange(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        if (!player.isSneaking()) return;

        ItemStack currentItem = player.getInventory().getItem(event.getPreviousSlot());
        if (!TimeLineItem.isTimeLine(plugin, currentItem)) return;

        event.setCancelled(true); // Prevent hotbar slot from changing

        int previousSlot = event.getPreviousSlot();
        int newSlot = event.getNewSlot();

        TimeLineItem.TimeMode currentMode = TimeLineItem.getMode(plugin, currentItem);
        TimeLineItem.TimeMode nextMode;

        // Determine scroll direction
        if ((newSlot > previousSlot && !(previousSlot == 0 && newSlot == 8)) || (previousSlot == 8 && newSlot == 0)) {
            nextMode = currentMode.next();
        } else {
            nextMode = currentMode.previous();
        }

        ItemMeta meta = currentItem.getItemMeta();
        TimeLineItem.setMode(plugin, meta, nextMode);
        currentItem.setItemMeta(meta);

        player.sendActionBar("§7Time Line Mode: " + nextMode.displayName);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.5f);
    }

    // 2. Right-Click Activations (Mobile Effect or Zone Circle)
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (!TimeLineItem.isTimeLine(plugin, item)) return;

        if (event.getAction().name().contains("RIGHT_CLICK")) {
            event.setCancelled(true);

            if (TimeLineItem.isOnCooldown(plugin, player)) {
                player.sendActionBar("§cTime Line is on cooldown!");
                return;
            }

            TimeLineItem.TimeMode mode = TimeLineItem.getMode(plugin, item);

            // Shift + Right-Click: Spawn stationary Zone Circle (10 Seconds)
            if (player.isSneaking()) {
                Location circleLoc = player.getLocation().clone();
                activeCircles.add(new TimeCircle(circleLoc, mode, player.getUniqueId(), 200));

                player.sendMessage("§aCreated a " + mode.displayName + " §aTime Zone Circle!");
                player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.2f);
            }
            // Regular Right-Click: Immediate AoE pulse around player
            else {
                applyTimeEffect(player.getLocation(), mode, player.getUniqueId());
                player.sendActionBar("§aActivated " + mode.displayName + " §aTime Wave!");
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 0.5f);
            }

            TimeLineItem.setCooldown(player);
        }
    }

    // Apply temporal effect in 10 block radius
    private void applyTimeEffect(Location origin, TimeLineItem.TimeMode mode, UUID wielderId) {
        double radius = 10.0;

        for (Entity entity : origin.getWorld().getNearbyEntities(origin, radius, radius, radius)) {
            // The wielder is immune to the item's effects
            if (entity.getUniqueId().equals(wielderId)) continue;

            if (entity instanceof LivingEntity living) {
                switch (mode) {
                    case FREEZE -> {
                        living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 255, false, false));
                        living.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 100, 200, false, false));
                    }
                    case SLOW -> {
                        living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 4, false, false));
                        living.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 100, 3, false, false));
                    }
                    case SPEED -> {
                        living.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 3, false, false));
                        living.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 100, 3, false, false));
                    }
                    case REWIND -> {
                        LinkedList<Location> history = locationHistory.get(living.getUniqueId());
                        if (history != null && !history.isEmpty()) {
                            Location pastLoc = history.peekFirst(); // Location from 5s ago
                            if (pastLoc != null) {
                                living.teleport(pastLoc);
                                living.getWorld().spawnParticle(Particle.REVERSE_PORTAL, pastLoc, 30, 0.3, 0.5, 0.3, 0.1);
                            }
                        }
                    }
                }
            }
        }

        // Speed up crop growth in radius if in SPEED mode
        if (mode == TimeLineItem.TimeMode.SPEED && origin.getWorld() != null) {
            Player wielder = origin.getWorld().getPlayers().stream().filter(p -> p.getUniqueId().equals(wielderId)).findFirst().orElse(null);
            if (wielder != null) {
                TreeHeartListener.growNearbyPlants(wielder);
            }
        }
    }

    // Task 1: Continuously track entity locations every 10 ticks (0.5s) for Rewind
    private void startHistoryTracker() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    for (Entity entity : player.getNearbyEntities(30, 30, 30)) {
                        UUID id = entity.getUniqueId();
                        locationHistory.putIfAbsent(id, new LinkedList<>());
                        LinkedList<Location> history = locationHistory.get(id);

                        history.addLast(entity.getLocation().clone());
                        if (history.size() > 10) { // Keep last 10 snapshots (5 seconds)
                            history.removeFirst();
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    // Task 2: Ticks active Time Circles and spawns visual ring particles
    private void startCircleTicker() {
        new BukkitRunnable() {
            @Override
            public void run() {
                Iterator<TimeCircle> iterator = activeCircles.iterator();
                while (iterator.hasNext()) {
                    TimeCircle circle = iterator.next();
                    if (circle.ticksRemaining <= 0) {
                        iterator.remove();
                        continue;
                    }

                    // Apply effect every second
                    if (circle.ticksRemaining % 20 == 0) {
                        applyTimeEffect(circle.center, circle.mode, circle.casterId);
                    }

                    // Spawn visual circle particles
                    spawnCircleParticles(circle.center, 10.0);
                    circle.ticksRemaining -= 5;
                }
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }

    private void spawnCircleParticles(Location center, double radius) {
        for (int i = 0; i < 360; i += 20) {
            double radians = Math.toRadians(i);
            double x = center.getX() + (radius * Math.cos(radians));
            double z = center.getZ() + (radius * Math.sin(radians));
            Location particleLoc = new Location(center.getWorld(), x, center.getY() + 0.2, z);

            center.getWorld().spawnParticle(Particle.END_ROD, particleLoc, 1, 0, 0, 0, 0.01);
        }
    }
}