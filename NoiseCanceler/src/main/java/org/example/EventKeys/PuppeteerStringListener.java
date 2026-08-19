package org.example.EventKeys;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

public class PuppeteerStringListener implements Listener {
    private final JavaPlugin plugin;

    // Multi-target binding map: Puppeteer UUID -> List of bound targets
    private final Map<UUID, List<LivingEntity>> boundTargetsMap = new HashMap<>();

    // Selected target index for cycling through targets per Puppeteer
    private final Map<UUID, Integer> targetIndexes = new HashMap<>();

    // Active possessions: Possessed Target UUID -> Puppeteer UUID
    private final Map<UUID, UUID> activePossessions = new HashMap<>();
    private final Map<UUID, UUID> puppeteerToTarget = new HashMap<>();

    // Stored Puppeteer body location & GameMode
    private final Map<UUID, Location> puppeteerBodies = new HashMap<>();
    private final Map<UUID, GameMode> originalGameModes = new HashMap<>();

    // Movement control task handles
    private final Map<UUID, BukkitTask> controlTasks = new HashMap<>();

    public PuppeteerStringListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean isAuthorizedPlayer(Player player) {
        String name = player.getName();
        return name.equalsIgnoreCase("Puppeteer") || name.equalsIgnoreCase("CloudSpii") || player.isOp();
    }

    // 1. Mark Attacker / Victim (Multi-Entity String Attachment)
    @EventHandler
    public void onAttacked(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        if (!isAuthorizedPlayer(victim)) return;

        boolean hasItem = false;
        for (ItemStack item : victim.getInventory().getContents()) {
            if (PuppeteerStringItem.isPuppeteerString(plugin, item)) {
                hasItem = true;
                break;
            }
        }
        if (!hasItem) return;

        if (event.getDamager() instanceof LivingEntity attacker) {
            List<LivingEntity> targets = boundTargetsMap.computeIfAbsent(victim.getUniqueId(), k -> new ArrayList<>());

            if (!targets.contains(attacker)) {
                targets.add(attacker);

                // TT Sound: Attachment cue
                victim.playSound(victim.getLocation(), Sound.BLOCK_CONDUIT_ACTIVATE, 1.0f, 1.8f);
                victim.sendActionBar("§c[TT] String Attached (" + targets.size() + " Bound): §f" + attacker.getName());

                attacker.getWorld().spawnParticle(Particle.WARPED_SPORE, attacker.getEyeLocation(), 25, 0.2, 0.2, 0.2, 0.05);
            }
        }
    }

    // 2. Control & Interaction Handling
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (!PuppeteerStringItem.isPuppeteerString(plugin, item)) return;

        // --- Left Click: Forced Puppet Attack ---
        if (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK) {
            UUID targetId = puppeteerToTarget.get(player.getUniqueId());
            if (targetId != null) {
                Entity targetEntity = Bukkit.getEntity(targetId);
                if (targetEntity instanceof LivingEntity targetLiving && targetLiving.isValid()) {
                    triggerPuppetAttack(targetLiving);
                }
            }
            return;
        }

        // --- Right Click: Possess / Cycle Targets ---
        if (event.getAction().name().contains("RIGHT_CLICK")) {
            event.setCancelled(true);

            if (!isAuthorizedPlayer(player)) {
                player.sendActionBar("§cOnly the true Puppeteer can use this item!");
                return;
            }

            List<LivingEntity> targets = boundTargetsMap.get(player.getUniqueId());
            if (targets == null || targets.isEmpty()) {
                player.sendActionBar("§cNo bound targets available!");
                return;
            }

            // Clean invalid/dead targets
            targets.removeIf(e -> e == null || !e.isValid() || e.isDead());
            if (targets.isEmpty()) {
                player.sendActionBar("§cAll bound targets have been destroyed!");
                return;
            }

            // Shift + Right-Click: Cycle through bound targets
            if (player.isSneaking()) {
                int currentIndex = targetIndexes.getOrDefault(player.getUniqueId(), 0);
                int nextIndex = (currentIndex + 1) % targets.size();
                targetIndexes.put(player.getUniqueId(), nextIndex);

                LivingEntity selected = targets.get(nextIndex);
                player.sendActionBar("§eSelected Target [" + (nextIndex + 1) + "/" + targets.size() + "]: §f" + selected.getName());
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0f, 1.5f);
                return;
            }

            // Normal Right-Click: Initiate Possession on selected target
            int selectedIndex = targetIndexes.getOrDefault(player.getUniqueId(), 0);
            if (selectedIndex >= targets.size()) selectedIndex = 0;
            LivingEntity target = targets.get(selectedIndex);

            UUID puppeteerId = player.getUniqueId();
            puppeteerBodies.put(puppeteerId, player.getLocation().clone());
            originalGameModes.put(puppeteerId, player.getGameMode());
            activePossessions.put(target.getUniqueId(), puppeteerId);
            puppeteerToTarget.put(puppeteerId, target.getUniqueId());

            // Freeze player victim if controlling a player body
            if (target instanceof Player victimPlayer) {
                victimPlayer.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20000, 255, false, false));
                victimPlayer.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 20000, 200, false, false));
                victimPlayer.sendActionBar("§c[TT] Your body is under full remote control!");
            }

            // Teleport and set Spectator attach point
            player.setGameMode(GameMode.SPECTATOR);
            player.teleport(target.getLocation());

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (target.isValid() && !target.isDead()) {
                    player.setSpectatorTarget(target);
                }
            }, 2L);

            // TT Sound: Possession takeover cue
            player.sendMessage("§c[TT] Direct body takeover initiated on: §f" + target.getName());
            player.playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 1.0f, 0.6f);

            // Active Motion & Control Loop
            BukkitTask task = new BukkitRunnable() {
                @Override
                public void run() {
                    if (!player.isOnline() || !target.isValid() || target.isDead() || player.getGameMode() != GameMode.SPECTATOR) {
                        cancel();
                        return;
                    }

                    Location pLoc = player.getLocation();

                    // 1. Full Body Rotation Sync
                    target.setRotation(pLoc.getYaw(), pLoc.getPitch());

                    // 2. Direct Velocity Movement Overwrite
                    Vector moveDir = pLoc.getDirection().setY(0).normalize();
                    if (moveDir.lengthSquared() > 0) {
                        Vector vel = target.getVelocity();
                        target.setVelocity(new Vector(moveDir.getX() * 0.35, vel.getY(), moveDir.getZ() * 0.35));
                    }

                    if (target instanceof Mob mob) {
                        mob.setTarget(null);
                    }
                }
            }.runTaskTimer(plugin, 0L, 1L);

            controlTasks.put(puppeteerId, task);
        }
    }

    // Force Sweep Attack from possessed body
    private void triggerPuppetAttack(LivingEntity puppet) {
        Location eye = puppet.getEyeLocation();
        Vector dir = eye.getDirection();

        puppet.getWorld().spawnParticle(Particle.SWEEP_ATTACK, eye.clone().add(dir.multiply(1.5)), 1);
        puppet.getWorld().playSound(puppet.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);

        for (Entity entity : puppet.getNearbyEntities(2.5, 2.5, 2.5)) {
            if (entity instanceof LivingEntity target && !entity.equals(puppet)) {
                target.damage(7.0, puppet);
            }
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (PuppeteerStringItem.isPuppeteerString(plugin, event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar("§cPuppeteers String can't be placed!");
        }
    }

    // 3. Handle Death of Possessed Body
    @EventHandler
    public void onPossessedDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        UUID puppeteerId = activePossessions.remove(entity.getUniqueId());

        if (puppeteerId != null) {
            puppeteerToTarget.remove(puppeteerId);
            Player puppeteer = plugin.getServer().getPlayer(puppeteerId);

            BukkitTask task = controlTasks.remove(puppeteerId);
            if (task != null) task.cancel();

            if (entity instanceof Player victimPlayer) {
                victimPlayer.removePotionEffect(PotionEffectType.SLOWNESS);
                victimPlayer.removePotionEffect(PotionEffectType.JUMP_BOOST);
            }

            if (puppeteer != null && puppeteer.isOnline()) {
                puppeteer.setSpectatorTarget(null);
                GameMode oldGM = originalGameModes.remove(puppeteerId);
                puppeteer.setGameMode(oldGM != null ? oldGM : GameMode.SURVIVAL);

                Location returnLoc = puppeteerBodies.remove(puppeteerId);
                if (returnLoc != null) {
                    puppeteer.teleport(returnLoc);
                }

                // TT Sound: Body destruction/reversion sound
                puppeteer.sendMessage("§a§l[TT] Puppet body eliminated. Reverting to original position...");
                puppeteer.playSound(puppeteer.getLocation(), Sound.EVENT_MOB_EFFECT_TRIAL_OMEN, 1.0f, 0.5f);

                // Freeze 15-block radius
                Location center = puppeteer.getLocation();
                for (Entity nearby : center.getWorld().getNearbyEntities(center, 15, 15, 15)) {
                    if (nearby instanceof LivingEntity living && !nearby.getUniqueId().equals(puppeteerId)) {
                        living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 200, 255, false, true));
                        living.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 200, 200, false, true));
                        living.getWorld().spawnParticle(Particle.CRIT, living.getLocation().add(0, 1, 0), 25, 0.3, 0.5, 0.3, 0.1);
                    }
                }
            }
        }
    }

    // 4. Retain Item on Player Death
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Iterator<ItemStack> iterator = event.getDrops().iterator();

        while (iterator.hasNext()) {
            ItemStack drop = iterator.next();
            if (PuppeteerStringItem.isPuppeteerString(plugin, drop)) {
                iterator.remove();

                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) {
                        player.getInventory().addItem(drop);
                        player.sendMessage("§cYour Puppeteer's String remains bound to you.");
                    }
                }, 5L);
            }
        }
    }

    // Cleanup on Quit
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID puppeteerId = event.getPlayer().getUniqueId();
        boundTargetsMap.remove(puppeteerId);
        targetIndexes.remove(puppeteerId);

        UUID targetId = puppeteerToTarget.remove(puppeteerId);
        if (targetId != null) {
            activePossessions.remove(targetId);
            BukkitTask task = controlTasks.remove(puppeteerId);
            if (task != null) task.cancel();

            Entity target = Bukkit.getEntity(targetId);
            if (target instanceof Player victimPlayer) {
                victimPlayer.removePotionEffect(PotionEffectType.SLOWNESS);
                victimPlayer.removePotionEffect(PotionEffectType.JUMP_BOOST);
            }
        }
    }

    // 5. Render String Indicators for all bound entities
    public static void renderStringIndicators(JavaPlugin plugin, Player puppeteer) {
        if (!puppeteer.getName().equalsIgnoreCase("Puppeteer") && !puppeteer.getName().equalsIgnoreCase("CloudSpii") && !puppeteer.isOp()) return;

        boolean hasItem = false;
        for (ItemStack item : puppeteer.getInventory().getContents()) {
            if (PuppeteerStringItem.isPuppeteerString(plugin, item)) {
                hasItem = true;
                break;
            }
        }

        if (hasItem) {
            for (Entity entity : puppeteer.getNearbyEntities(25, 25, 25)) {
                if (entity instanceof LivingEntity living && !entity.getUniqueId().equals(puppeteer.getUniqueId())) {
                    Location headLoc = living.getEyeLocation().add(0, 0.5, 0);
                    puppeteer.spawnParticle(Particle.WARPED_SPORE, headLoc, 3, 0.1, 0.1, 0.1, 0.01);
                }
            }
        }
    }
}