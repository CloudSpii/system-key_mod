package org.example.EventKeys;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class AnvilListener implements Listener {

    private final JavaPlugin plugin;

    public AnvilListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onAnvilPrepare(PrepareAnvilEvent event) {
        // Get item in the first anvil slot
        ItemStack item = event.getInventory().getItem(0);

        // Check if item is the Tree Heart using your helper method
        if (TreeHeartItem.isTreeHeart(plugin, item)) {
            // Prevent output if player tries to change the name
            String renameText = event.getInventory().getRenameText();
            if (renameText != null && !renameText.isEmpty()) {
                event.setResult(null); // Clears output slot
            }
        }
    }
}