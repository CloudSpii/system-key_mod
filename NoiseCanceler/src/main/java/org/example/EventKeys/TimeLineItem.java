package org.example.EventKeys;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public class TimeLineItem {

    public enum TimeMode {
        FREEZE("§bFREEZE", "§7Stops Time."),
        SPEED("§aSPEED", "§Speed up Time."),
        SLOW("§eSLOW", "§7Slow down Time."),
        REWIND("§dREWIND", "§7Turn back Time.");

        public final String displayName;
        public final String description;

        TimeMode(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public TimeMode next() {
            TimeMode[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }

        public TimeMode previous() {
            TimeMode[] values = values();
            return values[(this.ordinal() - 1 + values.length) % values.length];
        }
    }

    public static ItemStack createTimeLine(JavaPlugin plugin) {
        ItemStack item = new ItemStack(Material.CLOCK);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.setDisplayName("§6Time Line");
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        meta.setUnbreakable(true);
        meta.setFireResistant(true);

        NamespacedKey key = new NamespacedKey(plugin, "timeline");
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        setMode(plugin, meta, TimeMode.FREEZE);

        item.setItemMeta(meta);
        return item;
    }

    public static boolean isTimeLine(JavaPlugin plugin, ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        NamespacedKey key = new NamespacedKey(plugin, "timeline");
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public static TimeMode getMode(JavaPlugin plugin, ItemStack item) {
        if (!isTimeLine(plugin, item)) return TimeMode.FREEZE;
        NamespacedKey key = new NamespacedKey(plugin, "timeline_mode");
        String modeStr = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (modeStr == null) return TimeMode.FREEZE;
        try {
            return TimeMode.valueOf(modeStr);
        } catch (IllegalArgumentException e) {
            return TimeMode.FREEZE;
        }
    }

    public static void setMode(JavaPlugin plugin, ItemMeta meta, TimeMode mode) {
        NamespacedKey key = new NamespacedKey(plugin, "timeline_mode");
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, mode.name());

        List<String> lore = new ArrayList<>();
        lore.add("§4§kEvent-Key");
        lore.add("§8The remains ot the Time Keeper.");
        lore.add("§7Mode: " + mode.displayName);
        lore.add("§7" + mode.description);
        meta.setLore(lore);
    }

    public static boolean isOnCooldown(JavaPlugin plugin, Player player) {
        return player.hasCooldown(Material.CLOCK);
    }

    public static void setCooldown(Player player) {
        player.setCooldown(Material.CLOCK, 400); // 20 seconds = 400 ticks
    }
}