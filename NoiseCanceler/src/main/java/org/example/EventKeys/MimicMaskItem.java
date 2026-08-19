package org.example.EventKeys;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public class MimicMaskItem {

    public static ItemStack createMimicMask(JavaPlugin plugin) {
        ItemStack item = new ItemStack(Material.CARVED_PUMPKIN);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.setDisplayName("§5The Mimic's Mask");
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        meta.setFireResistant(true);
        meta.setUnbreakable(true);

        NamespacedKey key = new NamespacedKey(plugin, "mimic_mask");
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        List<String> lore = new ArrayList<>();
        lore.add("§4§kEvent-Key");
        lore.add("§dA sinister mask that steals identities.");
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    public static boolean isMimicMask(JavaPlugin plugin, ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        NamespacedKey key = new NamespacedKey(plugin, "mimic_mask");
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }
}