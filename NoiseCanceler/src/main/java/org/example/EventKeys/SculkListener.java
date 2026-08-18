package org.example.EventKeys;

import io.papermc.paper.event.entity.WardenAngerChangeEvent;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Warden;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;

public class SculkListener implements Listener {
    private final JavaPlugin plugin;

    public SculkListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean hasNoiseCanceler(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (NoiseCancelerItem.noiseIsCanceled(plugin, item)) {
                return true;
            }
        }
        return false;
    }

    // 1. Block Sculk Sensors / Shriekers / Warden vibrations
    @EventHandler
    public void onBlockReceiveGameEvent(BlockReceiveGameEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (hasNoiseCanceler(player)) {
                event.setCancelled(true);
            }
        }
    }

    // 2. Block Warden anger accumulation
    @EventHandler
    public void onWardenAnger(WardenAngerChangeEvent event) {
        if (event.getTarget() instanceof Player player) {
            if (hasNoiseCanceler(player)) {
                event.setCancelled(true);
            }
        }
    }

    // 3. Block Warden targeting
    @EventHandler
    public void onWardenTarget(EntityTargetLivingEntityEvent event) {
        if (event.getEntity() instanceof Warden && event.getTarget() instanceof Player player) {
            if (hasNoiseCanceler(player)) {
                event.setCancelled(true);
            }
        }
    }

    // 4. Block Warden damage
    @EventHandler
    public void onWardenAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Warden && event.getEntity() instanceof Player player) {
            if (hasNoiseCanceler(player)) {
                event.setCancelled(true);
            }
        }
    }

    // 5. Block Darkness effect
    @EventHandler
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (event.getNewEffect() != null && event.getNewEffect().getType().equals(PotionEffectType.DARKNESS)) {
                if (hasNoiseCanceler(player)) {
                    event.setCancelled(true);
                }
            }
        }
    }

    // 6. Shift + Right-Click Warden to Capture
    @EventHandler
    public void onCaptureWarden(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (!NoiseCancelerItem.noiseIsCanceled(plugin, item)) return;

        Entity clicked = event.getRightClicked();
        if (player.isSneaking() && clicked instanceof Warden warden) {
            event.setCancelled(true);

            if (NoiseCancelerItem.hasStoredWarden(plugin, item)) {
                player.sendActionBar("§cCan't capture another warden!");
                return;
            }

            ItemMeta meta = item.getItemMeta();
            NamespacedKey wardenKey = new NamespacedKey(plugin, "warden_data");
            meta.getPersistentDataContainer().set(wardenKey, PersistentDataType.STRING, "stored");
            item.setItemMeta(meta);

            NoiseCancelerItem.updateItemMeta(plugin, item, true);
            warden.remove();

            player.playSound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.5f);
            player.sendActionBar("§aCaptured Warden!");
        }
    }

    // 7. Shift + Right-Click Block to Release
    @EventHandler
    public void onReleaseWarden(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (!NoiseCancelerItem.hasStoredWarden(plugin, item)) return;

        if (player.isSneaking()) {
            event.setCancelled(true);

            Location spawnLoc = event.getClickedBlock().getLocation().add(0.5, 1.0, 0.5);
            spawnLoc.getWorld().spawnEntity(spawnLoc, EntityType.WARDEN);

            ItemMeta meta = item.getItemMeta();
            NamespacedKey wardenKey = new NamespacedKey(plugin, "warden_data");
            meta.getPersistentDataContainer().remove(wardenKey);
            item.setItemMeta(meta);

            NoiseCancelerItem.updateItemMeta(plugin, item, false);

            player.playSound(spawnLoc, Sound.ENTITY_WARDEN_EMERGE, 1.0f, 1.0f);
            player.sendActionBar("§cReleased Warden!");
        }
    }
}