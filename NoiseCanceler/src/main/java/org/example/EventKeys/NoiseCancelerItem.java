package org.example.EventKeys;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public class NoiseCancelerItem {

    public static ItemStack cancelNoise(JavaPlugin plugin) {
        ItemStack item = new ItemStack(Material.ECHO_SHARD);
        updateItemMeta(plugin, item, false);
        return item;
    }

    public static boolean noiseIsCanceled(JavaPlugin plugin, ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        NamespacedKey key = new NamespacedKey(plugin, "noisecanceler");
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public static boolean hasStoredWarden(JavaPlugin plugin, ItemStack item) {
        if (!noiseIsCanceled(plugin, item)) return false;
        NamespacedKey key = new NamespacedKey(plugin, "warden_data");
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.STRING);
    }

    public static void updateItemMeta(JavaPlugin plugin, ItemStack item, boolean containsWarden) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        // Using standard cyan (§b) and bold dark blue (§1) formatting codes
        meta.setDisplayName("§1Noise Canceler");
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        meta.setFireResistant(true);
        meta.setUnbreakable(true);

        NamespacedKey key = new NamespacedKey(plugin, "noisecanceler");
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        List<String> lore = new ArrayList<>();
        lore.add("§4§kEvent-Key");
        lore.add("§1Keeper of silence and knowledge");
        if (containsWarden) {
            lore.add("§9Contains Warden");
        }
        meta.setLore(lore);

        item.setItemMeta(meta);
    }
}