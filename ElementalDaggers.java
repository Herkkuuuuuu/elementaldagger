package com.example.daggers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class ElementalDaggers extends JavaPlugin implements Listener {

    private NamespacedKey daggerKey;
    private final Map<String, Map<UUID, Long>> cooldowns = new HashMap<>();
    private static final long COOLDOWN_MS = 5 * 60 * 1000L; // 5 minutes

    @Override
    public void onEnable() {
        daggerKey = new NamespacedKey(this, "dagger_type");
        for (String type : List.of("fire", "frost", "water", "earth")) {
            cooldowns.put(type, new HashMap<>());
        }

        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("givedagger")).setExecutor(this);

        // Passive loop running every 1 second (20 ticks)
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    String type = getDaggerType(player.getInventory().getItemInMainHand());
                    if (type == null) {
                        type = getDaggerType(player.getInventory().getItemInOffHand());
                    }
                    if (type == null) continue;

                    switch (type) {
                        case "fire" -> player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 45, 0, true, false));
                        case "frost" -> player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 45, 0, true, false));
                        case "water" -> player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 45, 0, true, false));
                        case "earth" -> player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 45, 1, true, false));
                    }
                }
            }
        }.runTaskTimer(this, 0L, 20L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (args.length != 1) {
            player.sendMessage(Component.text("Usage: /givedagger <fire|frost|water|earth>", NamedTextColor.RED));
            return true;
        }

        String type = args[0].toLowerCase();
        ItemStack dagger = createDagger(type);
        if (dagger == null) {
            player.sendMessage(Component.text("Invalid dagger type. Use: fire, frost, water, or earth.", NamedTextColor.RED));
            return true;
        }

        player.getInventory().addItem(dagger);
        player.sendMessage(Component.text("Received the " + type.toUpperCase() + " Dagger!", NamedTextColor.GREEN));
        return true;
    }

    private ItemStack createDagger(String type) {
        Material mat;
        String name;
        NamedTextColor color;
        String passiveDesc;
        String ultDesc;

        switch (type) {
            case "fire" -> {
                mat = Material.GOLDEN_SWORD;
                name = "Fire Dagger";
                color = NamedTextColor.GOLD;
                passiveDesc = "Passive: Permanent Fire Resistance";
                ultDesc = "Ultimate (Right-Click): Strips Fire Resistance from enemies (8 block radius)";
            }
            case "frost" -> {
                mat = Material.IRON_SWORD;
                name = "Frost Dagger";
                color = NamedTextColor.AQUA;
                passiveDesc = "Passive: Permanent Speed I";
                ultDesc = "Ultimate (Right-Click): Freezes target in powdered snow for 10s";
            }
            case "water" -> {
                mat = Material.DIAMOND_SWORD;
                name = "Water Dagger";
                color = NamedTextColor.BLUE;
                passiveDesc = "Passive: Permanent Dolphin's Grace";
                ultDesc = "Ultimate (Right-Click): Drowns target on dry land for 10s";
            }
            case "earth" -> {
                mat = Material.NETHERITE_SWORD;
                name = "Earth Dagger";
                color = NamedTextColor.DARK_GREEN;
                passiveDesc = "Passive: Permanent Haste II";
                ultDesc = "Ultimate (Right-Click): Grants Strength III for 20s";
            }
            default -> {
                return null;
            }
        }

        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;

        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false).decorate(TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Fast Attack Speed | Low Damage", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.empty(),
                Component.text(passiveDesc, NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false),
                Component.text(ultDesc, NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false),
                Component.text("Cooldown: 5 Minutes", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
        ));

        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ATTRIBUTES);

        // Base player attack damage is 1.0 (+3.0 = 4.0 total damage)
        // Base player attack speed is 4.0 (-1.2 = 2.8 attack speed, much faster than a sword's 1.6)
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                new NamespacedKey(this, "dagger_damage"), 3.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                new NamespacedKey(this, "dagger_speed"), -1.2, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));

        meta.getPersistentDataContainer().set(daggerKey, PersistentDataType.STRING, type);
        item.setItemMeta(meta);
        return item;
    }

    private String getDaggerType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(daggerKey, PersistentDataType.STRING);
    }

    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        String type = getDaggerType(event.getItem());
        if (type == null) return;

        Map<UUID, Long> typeCooldowns = cooldowns.get(type);
        long now = System.currentTimeMillis();
        if (typeCooldowns.containsKey(player.getUniqueId())) {
            long timeLeft = (typeCooldowns.get(player.getUniqueId()) + COOLDOWN_MS) - now;
            if (timeLeft > 0) {
                long seconds = timeLeft / 1000;
                player.sendMessage(Component.text("Ultimate on cooldown! " + (seconds / 60) + "m " + (seconds % 60) + "s remaining.", NamedTextColor.RED));
                return;
            }
        }

        boolean activated = false;

        switch (type) {
            case "fire" -> {
                activated = true;
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.0f, 1.0f);
                player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, 1, 0), 50, 3, 1, 3, 0.05);
                for (Entity entity : player.getNearbyEntities(8, 8, 8)) {
                    if (entity instanceof LivingEntity target && !target.equals(player)) {
                        target.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
                        target.setFireTicks(100);
                        if (target instanceof Player pTarget) {
                            pTarget.sendMessage(Component.text("Your Fire Resistance was stripped by a Fire Dagger!", NamedTextColor.RED));
                        }
                    }
                }
                player.sendMessage(Component.text("Fire Ultimate activated! Nearby enemies lost Fire Resistance.", NamedTextColor.GOLD));
            }
            case "frost" -> {
                LivingEntity target = getTargetEntity(player, 10);
                if (target == null) {
                    player.sendMessage(Component.text("Look at a target within 10 blocks to use Frost Ultimate!", NamedTextColor.RED));
                    return;
                }
                activated = true;
                player.getWorld().playSound(target.getLocation(), Sound.BLOCK_POWDER_SNOW_STEP, 1.5f, 0.8f);
                player.sendMessage(Component.text("Froze " + target.getName() + " for 10 seconds!", NamedTextColor.AQUA));

                // 10 seconds (200 ticks) of powdered snow freeze ticks + slowness
                new BukkitRunnable() {
                    int ticks = 0;

                    @Override
                    public void run() {
                        if (ticks >= 200 || target.isDead()) {
                            cancel();
                            return;
                        }
                        target.setFreezeTicks(target.getMaxFreezeTicks() + 40);
                        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 15, 2, false, false));
                        target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 5, 0.3, 0.5, 0.3, 0.01);
                        ticks += 5;
                    }
                }.runTaskTimer(this, 0L, 5L);
            }
            case "water" -> {
                LivingEntity target = getTargetEntity(player, 10);
                if (target == null) {
                    player.sendMessage(Component.text("Look at a target within 10 blocks to use Water Ultimate!", NamedTextColor.RED));
                    return;
                }
                activated = true;
                player.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_SPLASH, 1.0f, 0.7f);
                player.sendMessage(Component.text("Drowning " + target.getName() + " for 10 seconds!", NamedTextColor.BLUE));

                // 10 seconds (200 ticks) of forced drowning on dry land
                target.setRemainingAir(0);
                new BukkitRunnable() {
                    int ticks = 0;

                    @Override
                    public void run() {
                        if (ticks >= 200 || target.isDead()) {
                            cancel();
                            return;
                        }
                        target.setRemainingAir(0);
                        target.getWorld().spawnParticle(Particle.BUBBLE, target.getLocation().add(0, 1.5, 0), 8, 0.3, 0.3, 0.3, 0.02);
                        // Deal 2 drowning damage every 20 ticks (1 second)
                        if (ticks % 20 == 0) {
                            target.damage(2.0, player);
                        }
                        ticks += 5;
                    }
                }.runTaskTimer(this, 0L, 5L);
            }
            case "earth" -> {
                activated = true;
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_REPAIR, 1.0f, 0.6f);
                player.getWorld().spawnParticle(Particle.BLOCK, player.getLocation().add(0, 1, 0), 40, 0.5, 0.5, 0.5, Material.DIRT.createBlockData());
                // Strength III (amplifier 2) for 20 seconds (400 ticks)
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 400, 2));
                player.sendMessage(Component.text("Earth Ultimate activated! Strength III for 20 seconds.", NamedTextColor.DARK_GREEN));
            }
        }

        if (activated) {
            typeCooldowns.put(player.getUniqueId(), now);
        }
    }

    private LivingEntity getTargetEntity(Player player, int range) {
        var result = player.getWorld().rayTraceEntities(
                player.getEyeLocation(),
                player.getEyeLocation().getDirection(),
                range,
                entity -> entity instanceof LivingEntity && !entity.equals(player)
        );
        return (result != null && result.getHitEntity() instanceof LivingEntity living) ? living : null;
    }
}
