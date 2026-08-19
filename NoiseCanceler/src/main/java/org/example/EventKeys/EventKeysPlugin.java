package org.example.EventKeys;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;

public class EventKeysPlugin extends JavaPlugin implements CommandExecutor {

    @Override
    public void onEnable() {
        // Register listeners
        getServer().getPluginManager().registerEvents(new SculkListener(this), this);
        getServer().getPluginManager().registerEvents(new TreeHeartListener(this), this);
        getServer().getPluginManager().registerEvents(new AnvilListener(this), this);
        getServer().getPluginManager().registerEvents(new MimicMaskListener(this), this);
        getServer().getPluginManager().registerEvents(new AimSwapListener(this), this);
        getServer().getPluginManager().registerEvents(new TimeLineListener(this), this);
        getServer().getPluginManager().registerEvents(new VoidEyeListener(this), this);
        getServer().getPluginManager().registerEvents(new PuppeteerStringListener(this), this);

        // Register commands
        if (getCommand("givenoisecanceler") != null) {
            getCommand("givenoisecanceler").setExecutor(this);
        }
        if (getCommand("givetreeheart") != null) {
            getCommand("givetreeheart").setExecutor(this);
        }
        if (getCommand("givemimicsmask") != null) {
            getCommand("givemimicsmask").setExecutor(this);
        }
        if (getCommand("giveaimswap") != null) {
            getCommand("giveaimswap").setExecutor(this);
        }
        if (getCommand("givetimeline") != null) {
            getCommand("givetimeline").setExecutor(this);
        }
        if (getCommand("givevoideye") != null) {
            getCommand("givevoideye").setExecutor(this);
        }
        if (getCommand("givepuppeteerstring") != null) {
            getCommand("givepuppeteerstring").setExecutor(this);
        }

        // Repeating Task (Runs every 1 second / 20 ticks)
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                // 1. Darkness immunity task
                if (player.hasPotionEffect(PotionEffectType.DARKNESS)) {
                    for (var item : player.getInventory().getContents()) {
                        if (NoiseCancelerItem.noiseIsCanceled(this, item)) {
                            player.removePotionEffect(PotionEffectType.DARKNESS);
                            break;
                        }
                    }
                }

                // 2. Tree Heart Main-Hand Passive Task
                if (TreeHeartItem.isTreeHeart(this, player.getInventory().getItemInMainHand())) {
                    // Subtle Heartbeat Sound
                    player.playSound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 0.3f, 0.8f);

                    // World Tree Ambient Particles (Very lightweight: only 5-8 particles)
                    player.getWorld().spawnParticle(
                            Particle.WAX_ON,
                            player.getLocation().add(0, 1.2, 0),
                            8, 0.8, 0.8, 0.8, 0.01
                    );
                    player.getWorld().spawnParticle(
                            Particle.WAX_ON,
                            player.getLocation().add(0, 1.0, 0),
                            3, 0.5, 0.5, 0.5, 0.05
                    );

                    // Regeneration & Saturation in 10-block radius
                    for (Entity entity : player.getNearbyEntities(10, 10, 10)) {
                        if (entity instanceof Player nearbyPlayer) {
                            nearbyPlayer.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 40, 0, true, false));
                            nearbyPlayer.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, 40, 0, true, false));
                        }
                    }
                    player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 40, 0, true, false));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, 40, 0, true, false));

                    // Accelerate crops and saplings
                    TreeHeartListener.growNearbyPlants(player);
                }

                // Void Eye Handling
                VoidEyeListener.checkVoidProtection(this, player);

                // Mimic Mask Handling
                boolean wearingMask = MimicMaskItem.isMimicMask(this, player.getInventory().getHelmet());
                if (wearingMask) {
                    // Suppress all potion effect particles by re-applying active effects with particles = false
                    List<PotionEffect> activeEffects = new ArrayList<>(player.getActivePotionEffects());
                    for (PotionEffect effect : activeEffects) {
                        if (effect.hasParticles()) {
                            player.removePotionEffect(effect.getType());
                            player.addPotionEffect(new PotionEffect(
                                    effect.getType(),
                                    effect.getDuration(),
                                    effect.getAmplifier(),
                                    effect.isAmbient(),
                                    false, // Hide particles
                                    effect.hasIcon()
                            ));
                        }
                    }
                }
            }
        }, 0L, 20L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be executed in-game.");
            return true;
        }

        if (command.getName().equalsIgnoreCase("givenoisecanceler")) {
            player.getInventory().addItem(NoiseCancelerItem.cancelNoise(this));
            player.sendActionBar("§aYou now hold the Noise Canceler!");
            return true;
        } else if (command.getName().equalsIgnoreCase("givetreeheart")) {
            player.getInventory().addItem(TreeHeartItem.createTreeHeart(this));
            player.sendActionBar("§aYou were blessed by the world tree!");
            return true;
        }  else if (command.getName().equalsIgnoreCase("givemimicsmask")) {
            player.getInventory().addItem(MimicMaskItem.createMimicMask(this));
            player.sendActionBar("§aYou now poses the Mimics power!");
            return true;
        }  else if (command.getName().equalsIgnoreCase("giveaimswap")) {
            player.getInventory().addItem(AimSwapItem.createAimSwap(this));
            player.sendActionBar("§aYou inherited the Legacy of a Hero!");
            return true;
        }  else if (command.getName().equalsIgnoreCase("givetimeline")) {
            player.getInventory().addItem(TimeLineItem.createTimeLine(this));
            player.sendActionBar("§aYou now walk the path of the Time Keeper!");
            return true;
        }  else if (command.getName().equalsIgnoreCase("givevoideye")) {
            player.getInventory().addItem(VoidEyeItem.createVoidEye(this));
            player.sendActionBar("§aThe Abyss now supports you!");
            return true;
        }  else if (command.getName().equalsIgnoreCase("givepuppeteerstring")) {
            player.getInventory().addItem(PuppeteerStringItem.createPuppeteerString(this));
            player.sendActionBar("§aYou are the Puppeteer!");
            return true;
        }

        return false;
    }
}