package org.example.EventKeys;

import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public class MimicMaskListener implements Listener {
    private final JavaPlugin plugin;
    // Map tracking player identity indices
    private final Map<UUID, Integer> mimicIndices = new HashMap<>();

    public MimicMaskListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack helmet = player.getInventory().getHelmet();
        ItemStack heldItem = player.getInventory().getItemInMainHand();

        // Check if holding or wearing mask
        boolean wearingMask = MimicMaskItem.isMimicMask(plugin, helmet);
        boolean holdingMask = MimicMaskItem.isMimicMask(plugin, heldItem);

        if (!wearingMask && !holdingMask) return;

        if (event.getAction().name().contains("RIGHT_CLICK")) {
            // 1. Shift + Right Click: Toggle Invisibility
            if (player.isSneaking()) {
                event.setCancelled(true);
                if (player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                    player.removePotionEffect(PotionEffectType.INVISIBILITY);
                    player.sendActionBar("§cInvisibility Disabled");
                    player.playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.0f, 0.8f);
                } else {
                    // Apply infinite duration, ambient=true, particles=false
                    player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
                    player.sendActionBar("§aInvisibility Enabled");
                    player.playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.0f, 1.2f);
                }
                return;
            }

            // 2. Regular Right Click: Cycle Online Player Skins & Names
            List<Player> onlinePlayers = new ArrayList<>(Bukkit.getOnlinePlayers());
            if (onlinePlayers.size() <= 1) {
                player.sendActionBar("§cNo other players online to mimic!");
                return;
            }

            event.setCancelled(true);

            int currentIndex = mimicIndices.getOrDefault(player.getUniqueId(), -1);
            currentIndex = (currentIndex + 1) % onlinePlayers.size();

            Player target = onlinePlayers.get(currentIndex);
            // Don't target self
            if (target.getUniqueId().equals(player.getUniqueId())) {
                currentIndex = (currentIndex + 1) % onlinePlayers.size();
                target = onlinePlayers.get(currentIndex);
            }

            mimicIndices.put(player.getUniqueId(), currentIndex);

            // Swap Skin and Display Name
            PlayerProfile targetProfile = target.getPlayerProfile();
            PlayerProfile myProfile = player.getPlayerProfile();

            // Copies skin/textures to current player
            myProfile.setProperties(targetProfile.getProperties());
            player.setPlayerProfile(myProfile);

            // Update Tab List and Overhead Display Name
            player.setDisplayName(target.getName());
            player.setCustomName(target.getName());
            player.setCustomNameVisible(true);

            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 0.5f);
            player.sendActionBar("§dMimicking identity of: §f" + target.getName());
        }
    }

    // Reset skin on disconnect
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        mimicIndices.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (MimicMaskItem.isMimicMask(plugin, event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar("§cMimics Mask can't be placed!");
        }
    }
}