package org.example.EventKeys;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public class PuppeteerStringItem {

    public static ItemStack createPuppeteerString(JavaPlugin plugin) {
        ItemStack item = new ItemStack(Material.STRING);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.setDisplayName("§cPuppeteer's String");
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        meta.setFireResistant(true);
        meta.setUnbreakable(true);

        NamespacedKey key = new NamespacedKey(plugin, "puppeteer_string");
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        List<String> lore = new ArrayList<>();
        lore.add("§4§kEvent-Key");
        lore.add("§6A thread binding souls to your command.");
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    public static boolean isPuppeteerString(JavaPlugin plugin, ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        NamespacedKey key = new NamespacedKey(plugin, "puppeteer_string");
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }
}