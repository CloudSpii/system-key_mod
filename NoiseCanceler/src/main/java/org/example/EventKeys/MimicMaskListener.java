package org.example.EventKeys;

import com.destroystokyo.paper.profile.PlayerProfile;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;

public class MimicMaskListener implements Listener {
    private final JavaPlugin plugin;
    private static final String MENU_TITLE = "§5Select Identity to Mimic";

    private static final Map<UUID, PlayerProfile> originalProfiles = new HashMap<>();
    private static final Map<UUID, String> originalNames = new HashMap<>();

    public MimicMaskListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // Lock mask to head ONLY while disguised
    @EventHandler
    public void onHelmetRemove(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        boolean isDisguised = originalProfiles.containsKey(player.getUniqueId());
        if (!isDisguised) return;

        if (event.getSlotType() == InventoryType.SlotType.ARMOR && event.getRawSlot() == 5) {
            ItemStack currentHelmet = player.getInventory().getHelmet();
            if (MimicMaskItem.isMimicMask(plugin, currentHelmet)) {
                event.setCancelled(true);
                player.sendActionBar("§cYou cannot remove the mask while disguised!");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                return;
            }
        }

        if (event.isShiftClick()) {
            ItemStack clickedItem = event.getCurrentItem();
            if (MimicMaskItem.isMimicMask(plugin, clickedItem) && event.getSlotType() == InventoryType.SlotType.ARMOR) {
                event.setCancelled(true);
                player.sendActionBar("§cYou cannot remove the mask while disguised!");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            }
        }
    }

    // Interaction Logic: Sneak + Right Click = Open GUI | Sneak + Left Click = Toggle Invisibility
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack helmet = player.getInventory().getHelmet();
        if (!MimicMaskItem.isMimicMask(plugin, helmet)) return;

        Action action = event.getAction();

        // 1. Sneak + Left Click (Air or Block): Toggle Invisibility
        if (player.isSneaking() && (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK)) {
            event.setCancelled(true);

            if (player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                player.removePotionEffect(PotionEffectType.INVISIBILITY);
                player.sendActionBar("§cInvisibility Disabled");
                player.playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.0f, 0.8f);
            } else {
                player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
                player.sendActionBar("§aInvisibility Enabled");
                player.playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.0f, 1.2f);
            }
            return;
        }

        // 2. Sneak + Right Click (Air or Block): Open Mimic GUI
        if (player.isSneaking() && (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK)) {
            event.setCancelled(true);
            openMimicGUI(player);
        }
    }

    private void openMimicGUI(Player player) {
        List<Player> onlinePlayers = new ArrayList<>(Bukkit.getOnlinePlayers());
        int slots = Math.max(9, (((onlinePlayers.size() + 1) / 9) + 1) * 9);
        Inventory gui = Bukkit.createInventory(null, Math.min(slots, 54), MENU_TITLE);

        // Slot 0: Revert to self
        ItemStack revertHead = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta revertMeta = (SkullMeta) revertHead.getItemMeta();
        if (revertMeta != null) {
            revertMeta.setOwningPlayer(player);
            revertMeta.setDisplayName("§aRevert to Original Form");
            revertHead.setItemMeta(revertMeta);
        }
        gui.setItem(0, revertHead);

        for (Player target : onlinePlayers) {
            if (target.getUniqueId().equals(player.getUniqueId())) continue;

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            if (meta != null) {
                meta.setOwningPlayer(target);
                meta.setDisplayName("§d" + target.getName());
                head.setItemMeta(meta);
            }
            gui.addItem(head);
        }

        player.openInventory(gui);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!event.getView().getTitle().equals(MENU_TITLE)) return;
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() != Material.PLAYER_HEAD) return;

        SkullMeta meta = (SkullMeta) clickedItem.getItemMeta();
        if (meta == null || meta.getOwningPlayer() == null) return;

        UUID targetUUID = meta.getOwningPlayer().getUniqueId();

        // Backup original state
        originalProfiles.putIfAbsent(player.getUniqueId(), player.getPlayerProfile());
        originalNames.putIfAbsent(player.getUniqueId(), player.getName());

        if (targetUUID.equals(player.getUniqueId())) {
            revertPlayerIdentity(player);
            player.sendMessage("§aReverted to your true form!");
            player.closeInventory();
            return;
        }

        Player target = Bukkit.getPlayer(targetUUID);
        if (target == null) {
            player.sendActionBar("§cPlayer is no longer online!");
            player.closeInventory();
            return;
        }

        // 1. Copy GameProfile Textures & Skin Payload
        PlayerProfile targetProfile = target.getPlayerProfile();
        PlayerProfile myProfile = player.getPlayerProfile();
        myProfile.setProperties(targetProfile.getProperties());
        player.setPlayerProfile(myProfile);

        // 2. Set Tab List Name
        String mimicName = target.getName();
        player.setDisplayName(mimicName);

        // 3. Update Mask Helmet Texture safely if worn
        ItemStack helmet = player.getInventory().getHelmet();
        if (helmet != null && MimicMaskItem.isMimicMask(plugin, helmet)) {
            SkullMeta helmetMeta = (SkullMeta) helmet.getItemMeta();
            if (helmetMeta != null) {
                helmetMeta.setOwningPlayer(target);
                helmetMeta.setDisplayName("§5The Mimic's Mask §7(" + mimicName + ")");
                helmet.setItemMeta(helmetMeta);
            }
        }

        // 4. Force Overhead Name Tag Change
        setOverheadName(player, mimicName);

        // 5. Force packet redraw across the server
        refreshPlayerEntity(player);

        player.closeInventory();
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 0.5f);
        player.sendActionBar("§dNow mimicking: §f" + mimicName);
    }

    public static void handleMaskWornEffects(JavaPlugin plugin, Player player) {
        ItemStack helmet = player.getInventory().getHelmet();
        boolean wearingMask = MimicMaskItem.isMimicMask(plugin, helmet);

        if (wearingMask) {
            SkullMeta helmetMeta = (SkullMeta) helmet.getItemMeta();
            if (helmetMeta != null && helmetMeta.getOwningPlayer() == null) {
                helmetMeta.setOwningPlayer(player);
                helmet.setItemMeta(helmetMeta);
            }

            // Suppress Potion Particles
            List<PotionEffect> activeEffects = new ArrayList<>(player.getActivePotionEffects());
            for (PotionEffect effect : activeEffects) {
                if (effect.hasParticles()) {
                    player.removePotionEffect(effect.getType());
                    player.addPotionEffect(new PotionEffect(
                            effect.getType(),
                            effect.getDuration(),
                            effect.getAmplifier(),
                            effect.isAmbient(),
                            false,
                            effect.hasIcon()
                    ));
                }
            }
        } else {
            // Revert identity when mask is no longer equipped in the helmet slot
            if (originalProfiles.containsKey(player.getUniqueId())) {
                if (player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                    player.removePotionEffect(PotionEffectType.INVISIBILITY);
                }
                revertPlayerIdentity(player);
            }
        }
    }

    private static void revertPlayerIdentity(Player player) {
        PlayerProfile originalProfile = originalProfiles.remove(player.getUniqueId());
        String originalName = originalNames.remove(player.getUniqueId());

        if (originalProfile != null) {
            player.setPlayerProfile(originalProfile);
        }
        if (originalName != null) {
            player.setDisplayName(originalName);
        }

        // Reset helmet item texture and title back to original owner
        EventKeysPlugin mainPlugin = JavaPlugin.getPlugin(EventKeysPlugin.class);
        ItemStack helmet = player.getInventory().getHelmet();
        if (helmet != null && MimicMaskItem.isMimicMask(mainPlugin, helmet)) {
            SkullMeta helmetMeta = (SkullMeta) helmet.getItemMeta();
            if (helmetMeta != null) {
                helmetMeta.setOwningPlayer(player);
                helmetMeta.setDisplayName("§5The Mimic's Mask");
                helmet.setItemMeta(helmetMeta);
            }
        }

        // Clean up any unequipped mask items stored in inventory
        for (ItemStack item : player.getInventory().getContents()) {
            if (MimicMaskItem.isMimicMask(mainPlugin, item)) {
                SkullMeta meta = (SkullMeta) item.getItemMeta();
                if (meta != null) {
                    meta.setOwningPlayer(player);
                    meta.setDisplayName("§5The Mimic's Mask");
                    item.setItemMeta(meta);
                }
            }
        }

        removeOverheadTeam(player);
        refreshPlayerEntity(player);
    }

    private static void setOverheadName(Player player, String fakeName) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = "mm_" + player.getUniqueId().toString().substring(0, 8);
        Team team = board.getTeam(teamName);

        if (team == null) {
            team = board.registerNewTeam(teamName);
        }

        team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);

        if (!team.hasEntry(player.getName())) {
            team.addEntry(player.getName());
        }

        player.customName(Component.text("§f" + fakeName));
        player.setCustomNameVisible(true);
    }

    private static void removeOverheadTeam(Player player) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = "mm_" + player.getUniqueId().toString().substring(0, 8);
        Team team = board.getTeam(teamName);
        if (team != null) {
            team.unregister();
        }

        player.customName(null);
        player.setCustomNameVisible(false);
    }

    private static void refreshPlayerEntity(Player player) {
        EventKeysPlugin mainPlugin = JavaPlugin.getPlugin(EventKeysPlugin.class);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(player)) continue;
            other.hidePlayer(mainPlugin, player);
            other.showPlayer(mainPlugin, player);
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        JavaPlugin mainPlugin = JavaPlugin.getPlugin(EventKeysPlugin.class);
        if (MimicMaskItem.isMimicMask(mainPlugin, event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar("§cThe Mimic's Mask cannot be placed!");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        revertPlayerIdentity(event.getPlayer());
    }
}