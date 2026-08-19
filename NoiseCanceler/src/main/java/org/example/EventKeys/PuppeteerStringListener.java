package org.example.EventKeys;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public class PuppeteerStringListener implements Listener {
    private final JavaPlugin plugin;

    // Stores recent attackers for allowed puppeteers: Key = Puppeteer UUID, Value = Target LivingEntity
    private final Map<UUID, LivingEntity> markedTargets = new HashMap<>();

    // Stores active possessions: Key = Possessed Target UUID, Value = Puppeteer UUID
    private final Map<UUID, UUID> activePossessions = new HashMap<>();

    // Stores original Puppeteer body positions while possessing
    private final Map<UUID, Location> puppeteerBodies = new HashMap<>();

    public PuppeteerStringListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean isAuthorizedPlayer(Player player) {
        String name = player.getName();
        return name.equalsIgnoreCase("Puppeteer") || name.equalsIgnoreCase("CloudSpii") || player.isOp();
    }

    // 1. Mark Attacker when hit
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
            markedTargets.put(victim.getUniqueId(), attacker);
            victim.sendActionBar("§cBound string to " + attacker.getName());
            victim.playSound(victim.getLocation(), Sound.ENTITY_LEASH_KNOT_PLACE, 1.0f, 1.2f);
        }
    }

    // 2. Right-Click String to Possess Marked Target
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (!PuppeteerStringItem.isPuppeteerString(plugin, item)) return;

        if (event.getAction().name().contains("RIGHT_CLICK")) {
            event.setCancelled(true);

            if (!isAuthorizedPlayer(player)) {
                player.sendActionBar("§cOnly the true Puppeteer can hold this item!");
                return;
            }

            LivingEntity target = markedTargets.get(player.getUniqueId());
            if (target == null || !target.isValid() || target.isDead()) {
                player.sendActionBar("§cNo valid bound entity to possess!");
                return;
            }

            // Initiate Possession
            puppeteerBodies.put(player.getUniqueId(), player.getLocation().clone());
            activePossessions.put(target.getUniqueId(), player.getUniqueId());

            // Teleport Puppeteer to target
            player.teleport(target.getLocation());
            player.sendMessage("§cPossessing " + target.getName() + "...");
            player.playSound(player.getLocation(), Sound.ENTITY_WITCH_CELEBRATE, 1.0f, 0.8f);

            // Hide original body by making player spectate or stay invisible
            player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (PuppeteerStringItem.isPuppeteerString(plugin, event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar("§cPuppeteers String can't be placed!");
        }
    }

    // 3. Handle Death of Possessed Entity -> Return to Body & Freeze 15-Block Radius
    @EventHandler
    public void onPossessedDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        UUID puppeteerId = activePossessions.remove(entity.getUniqueId());

        if (puppeteerId != null) {
            Player puppeteer = plugin.getServer().getPlayer(puppeteerId);
            if (puppeteer != null && puppeteer.isOnline()) {

                // Return to original body location
                Location returnLoc = puppeteerBodies.remove(puppeteerId);
                if (returnLoc != null) {
                    puppeteer.teleport(returnLoc);
                }

                puppeteer.removePotionEffect(PotionEffectType.INVISIBILITY);
                puppeteer.sendMessage("§aPossession ended. Reverted to your original body!");
                puppeteer.playSound(puppeteer.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f);

                // Freeze all bound/marked entities in 15 block radius
                Location center = puppeteer.getLocation();
                for (Entity nearby : center.getWorld().getNearbyEntities(center, 15, 15, 15)) {
                    if (nearby instanceof LivingEntity living && !nearby.getUniqueId().equals(puppeteerId)) {
                        living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 200, 255, false, true));
                        living.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 200, 200, false, true)); // Prevents jumping
                        living.getWorld().spawnParticle(Particle.CRIT, living.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.1);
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
                iterator.remove(); // Remove from death drops

                // Re-add item to inventory after respawn
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) {
                        player.getInventory().addItem(drop);
                        player.sendMessage("§cYour Puppeteer's String remains bound to you.");
                    }
                }, 5L);
            }
        }
    }

    // 5. Render String Indicators for Puppeteer (Runs via main repeating task)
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
            for (Entity entity : puppeteer.getNearbyEntities(20, 20, 20)) {
                if (entity instanceof LivingEntity living && !entity.getUniqueId().equals(puppeteer.getUniqueId())) {
                    Location headLoc = living.getEyeLocation().add(0, 0.5, 0);
                    puppeteer.spawnParticle(Particle.CRIT, headLoc, 2, 0.1, 0.1, 0.1, 0.01);
                }
            }
        }
    }
}