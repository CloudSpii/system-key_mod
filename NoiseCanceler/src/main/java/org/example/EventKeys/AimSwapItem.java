package org.example.EventKeys;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public class AimSwapItem {

    public static ItemStack createAimSwap(JavaPlugin plugin) {
        ItemStack item = new ItemStack(Material.BOW);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.setDisplayName("§bAim Swap");
        meta.setEnchantmentGlintOverride(true);
        meta.setFireResistant(true);
        meta.setUnbreakable(true);

        NamespacedKey key = new NamespacedKey(plugin, "aim_swap");
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        List<String> lore = new ArrayList<>();
        lore.add("§4§kEvent-Key");
        lore.add("§3The bow of a hero.");
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    public static boolean isAimSwap(JavaPlugin plugin, ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        NamespacedKey key = new NamespacedKey(plugin, "aim_swap");
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }
}