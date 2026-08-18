package org.example.EventKeys;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public class TreeHeartItem {

    public static ItemStack createTreeHeart(JavaPlugin plugin) {
        ItemStack item = new ItemStack(Material.OAK_SAPLING);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.setDisplayName("§6Tree Heart");
        meta.setItemName("Tree Heart");
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        meta.setFireResistant(true);
        meta.setUnbreakable(true);

        NamespacedKey key = new NamespacedKey(plugin, "tree_heart");
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        List<String> lore = new ArrayList<>();
        lore.add("§4§kEvent-Key");
        lore.add("§eThe heart of the world tree.");;
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    public static boolean isTreeHeart(JavaPlugin plugin, ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        NamespacedKey key = new NamespacedKey(plugin, "tree_heart");
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    // Cooldown check (1 MC Day = 24000 ticks)
    public static boolean isTotemOnCooldown(JavaPlugin plugin, ItemStack item, long currentWorldTime) {
        if (!isTreeHeart(plugin, item)) return true;
        NamespacedKey key = new NamespacedKey(plugin, "tree_heart_cooldown");
        Long lastUsedTime = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.LONG);
        if (lastUsedTime == null) return false;
        return (currentWorldTime - lastUsedTime) < 24000L;
    }

    public static void setTotemCooldown(JavaPlugin plugin, ItemStack item, long currentWorldTime) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        NamespacedKey key = new NamespacedKey(plugin, "tree_heart_cooldown");
        meta.getPersistentDataContainer().set(key, PersistentDataType.LONG, currentWorldTime);
        item.setItemMeta(meta);
    }
}