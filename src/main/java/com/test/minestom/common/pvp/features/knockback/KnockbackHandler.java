package com.test.minestom.common.pvp.features.knockback;

import com.test.minestom.common.pvp.features.knockback.sync.KnockbackSyncHandler;
import io.github.togar2.pvp.events.EntityKnockbackEvent;
import io.github.togar2.pvp.events.FinalDamageEvent;
import io.github.togar2.pvp.feature.knockback.KnockbackSettings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.ServerFlag;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.event.player.PlayerTickEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.server.ServerTickMonitorEvent;
import net.minestom.server.tag.Tag;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Advanced knockback velocity calculation and application system.
 * Handles all knockback calculations with configurable profiles and optional sync features.
 */
public class KnockbackHandler {

    private static KnockbackHandler instance;

    // Configuration
    private KnockbackProfile currentProfile = KnockbackProfile.VANILLA;
    private boolean noFallingKnockback = false;
    private boolean legacyMode = true;
    private boolean knockbackSyncEnabled = false;  // New sync toggle

    // Custom multipliers (override profile values when set)
    private Double customAirHorizontalMultiplier = null;
    private Double customAirVerticalMultiplier = null;
    private Double customLookWeight = null;  // New: custom look weight override

    // Player tracking
    private final Map<UUID, PlayerKnockbackData> playerDataMap = new ConcurrentHashMap<>();

    // Tags for ground state tracking
    private static final Tag<Long> LAST_GROUND_TIME = Tag.Long("last_ground_time").defaultValue(0L);
    private static final Tag<Boolean> KB_GROUNDED = Tag.Boolean("kb_grounded").defaultValue(true);
    private final Set<UUID> knockbackThisTick = new HashSet<>();

    /**
     * Player-specific knockback data
     */
    public static class PlayerKnockbackData {
        public final UUID uuid;
        public volatile long lastCombatTime = 0;
        public volatile double lastPing = 0;
        public volatile Vec lastKnockback = Vec.ZERO;
        public volatile long lastKnockbackTime = 0;

        public PlayerKnockbackData(UUID uuid) {
            this.uuid = uuid;
        }

        public boolean isInCombat() {
            return System.currentTimeMillis() - lastCombatTime < 5000;
        }
    }

    private KnockbackHandler() {}

    public static KnockbackHandler getInstance() {
        if (instance == null) {
            instance = new KnockbackHandler();
        }
        return instance;
    }

    /**
     * Initialize the knockback system and register all event handlers
     */
    public void initialize() {
        var globalHandler = MinecraftServer.getGlobalEventHandler();

        // Track player states
        globalHandler.addListener(PlayerTickEvent.class, this::handlePlayerTick);

        // Cancel default knockback to replace with our system
        globalHandler.addListener(EntityKnockbackEvent.class, event -> {
            event.setCancelled(true);
        });

        // Apply knockback on final damage
        globalHandler.addListener(FinalDamageEvent.class, this::handleFinalDamage);

        // In initialize(), add a tick event to clear the set
        globalHandler.addListener(ServerTickMonitorEvent.class, event -> {
            knockbackThisTick.clear();
        });

        // Cleanup on disconnect
        globalHandler.addListener(PlayerDisconnectEvent.class, event -> {
            removePlayerData(event.getPlayer());
            KnockbackSyncHandler.getInstance().removeSyncData(event.getPlayer());
        });

        // Initialize the sync handler
        KnockbackSyncHandler.getInstance().initialize();

        MinecraftServer.LOGGER.info("[KnockbackHandler] Initialized with profile: " + currentProfile.name());
    }

    /**
     * Handle player tick for ground state and sync tracking
     */
    private void handlePlayerTick(PlayerTickEvent event) {
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();

        // Track ground state for knockback calculations
        updateGroundState(player, now);

        // Update player data
        PlayerKnockbackData data = getOrCreatePlayerData(player);
        // Ping is now handled by KnockbackSyncHandler
        data.lastPing = KnockbackSyncHandler.getInstance().getPlayerPing(player);

    }

    /**
     * Update ground state tracking for a player
     */
    private void updateGroundState(Player player, long now) {
        if (player.isOnGround()) {
            player.setTag(LAST_GROUND_TIME, now);
            player.setTag(KB_GROUNDED, true);
        } else {
            Long lastGround = player.getTag(LAST_GROUND_TIME);
            if (lastGround != null && (now - lastGround) > 50) {
                player.setTag(KB_GROUNDED, false);
            }
        }
    }

    /**
     * Handle final damage event and apply knockback
     */

    private void handleFinalDamage(FinalDamageEvent event) {
        if (event.isCancelled()) return;

        LivingEntity victim = event.getEntity();
        Entity attacker = event.getDamage().getAttacker();

        if (attacker == null) return;

        // Only apply knockback once per tick per entity
        if (knockbackThisTick.contains(victim.getUuid())) {
            return;
        }

        knockbackThisTick.add(victim.getUuid());
        applyKnockback(victim, attacker, EntityKnockbackEvent.KnockbackType.DAMAGE);
    }

    /**
     * Main knockback calculation and application method
     */
    private void applyKnockback(LivingEntity victim, Entity attacker, EntityKnockbackEvent.KnockbackType type) {


        // Update combat state
        if (victim instanceof Player player) {
            PlayerKnockbackData data = getOrCreatePlayerData(player);
            data.lastCombatTime = System.currentTimeMillis();
        }

        // Calculate knockback direction
        Vec knockbackDirection = calculateKnockbackDirection(victim, attacker);

        // Calculate knockback strength
        KnockbackStrength strength = calculateKnockbackStrength(victim, attacker, type);

        // Apply velocity modifiers (air, falling, etc.)
        KnockbackStrength modifiedStrength = applyVelocityModifiers(victim, strength);

        // Convert strength to velocity
        double tps = ServerFlag.SERVER_TICKS_PER_SECOND;
        double horizontal = modifiedStrength.horizontal / tps;
        double vertical = modifiedStrength.vertical / tps;

        // Use REAL velocity, not Minestom's broken one
        Vec oldVelocity = MinestomVelocityFix.getRealVelocity(victim);

        // For knockback, we should use the actual velocity for X/Z
        // but for Y, we need to be careful about jumping
        if (victim.isOnGround()) {
            // On ground, Y should be near 0 unless jumping
            Vec minestomVel = victim.getVelocity();
            if (minestomVel.y() > 0.1) {
                // Probably jumping, keep the Y
                oldVelocity = oldVelocity.withY(minestomVel.y());
            } else {
                // Use real Y (should be ~0)
                oldVelocity = oldVelocity.withY(Math.max(oldVelocity.y(), 0));
            }
        }

        Vec newVelocity;

        if (!legacyMode && type == EntityKnockbackEvent.KnockbackType.DAMAGE) {
            newVelocity = oldVelocity.add(
                    knockbackDirection.x() * horizontal * tps,
                    vertical * tps,
                    knockbackDirection.z() * horizontal * tps
            );
        } else {
            double finalVertical = calculateFinalVertical(victim, oldVelocity, vertical, tps);
            newVelocity = new Vec(
                    oldVelocity.x() / 2.0 + knockbackDirection.x() * horizontal * tps,
                    finalVertical,
                    oldVelocity.z() / 2.0 + knockbackDirection.z() * horizontal * tps
            );
        }

        // Apply knockback sync compensation if enabled
        if (victim instanceof Player player && knockbackSyncEnabled) {
            newVelocity = KnockbackSyncHandler.getInstance()
                    .compensateKnockback(player, newVelocity, attacker, player.isOnGround());
        }

        victim.setVelocity(newVelocity);

        // Track knockback
        if (victim instanceof Player player) {
            KnockbackSyncHandler.getInstance().recordKnockback(player, newVelocity);

            PlayerKnockbackData data = getPlayerData(player);
            if (data != null) {
                data.lastKnockback = newVelocity;
                data.lastKnockbackTime = System.currentTimeMillis();
            }
        }
    }

    /**
     * Calculate the knockback direction vector
     */
    private Vec calculateKnockbackDirection(LivingEntity victim, Entity attacker) {
        // Vector from attacker to victim (away direction)
        double awayX = victim.getPosition().x() - attacker.getPosition().x();
        double awayZ = victim.getPosition().z() - attacker.getPosition().z();

        // Normalize away vector
        double awayDistance = Math.sqrt(awayX * awayX + awayZ * awayZ);
        if (awayDistance < 0.0001) {
            awayX = Math.random() * 0.02 - 0.01;
            awayZ = Math.random() * 0.02 - 0.01;
            awayDistance = Math.sqrt(awayX * awayX + awayZ * awayZ);
        }
        awayX /= awayDistance;
        awayZ /= awayDistance;

        // Attacker's look direction
        double yaw = Math.toRadians(attacker.getPosition().yaw());
        double lookX = -Math.sin(yaw);
        double lookZ = Math.cos(yaw);

        // Get look weight from profile or custom setting
        double lookWeight = getLookWeight();
        double awayWeight = 1.0 - lookWeight;

        // Combine vectors
        double dx = (awayX * awayWeight) + (lookX * lookWeight);
        double dz = (awayZ * awayWeight) + (lookZ * lookWeight);

        // Normalize final direction
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > 0.0001) {
            dx /= distance;
            dz /= distance;
        }

        return new Vec(dx, 0, dz);
    }

    /**
     * Calculate base knockback strength values
     */
    private KnockbackStrength calculateKnockbackStrength(LivingEntity victim, Entity attacker,
                                                         EntityKnockbackEvent.KnockbackType type) {
        KnockbackSettings settings = currentProfile.getSettings();

        double horizontal = settings.horizontal();
        double vertical = settings.vertical();

        // Sprint bonus
        if ((type == EntityKnockbackEvent.KnockbackType.ATTACK ||
                type == EntityKnockbackEvent.KnockbackType.DAMAGE) &&
                attacker instanceof Player p && p.isSprinting()) {
            horizontal += settings.extraHorizontal();
            vertical += settings.extraVertical();
            p.setSprinting(false);
        }

        // Sweeping reduction
        if (type == EntityKnockbackEvent.KnockbackType.SWEEPING) {
            horizontal *= 0.5;
            vertical *= 0.5;
        }

        return new KnockbackStrength(horizontal, vertical);
    }

    /**
     * Apply air and falling modifiers to knockback strength
     */
    private KnockbackStrength applyVelocityModifiers(LivingEntity victim, KnockbackStrength base) {
        double horizontal = base.horizontal;
        double vertical = base.vertical;

        Vec velocity = victim.getVelocity();
        boolean isInAir = !victim.isOnGround();
        boolean isFalling = isInAir && velocity.y() < -0.08;

        // Apply air multipliers
        if (isInAir) {
            horizontal *= getAirHorizontalMultiplier();
            vertical *= getAirVerticalMultiplier();
        }

        // Handle no falling knockback
        if (noFallingKnockback && isFalling) {
            vertical = Math.max(Math.abs(vertical), 0.2); // Force upward
        }

        // Apply knockback resistance
        double kbResistance = victim.getAttributeValue(Attribute.KNOCKBACK_RESISTANCE);
        horizontal *= (1 - kbResistance);
        vertical *= (1 - kbResistance);

        return new KnockbackStrength(horizontal, vertical);
    }

    /**
     * Apply the final calculated knockback to the victim
     */
    private void applyFinalKnockback(LivingEntity victim, Vec direction,
                                     KnockbackStrength strength,
                                     EntityKnockbackEvent.KnockbackType type) {
        if (strength.horizontal <= 0 && strength.vertical <= 0) return;

        // Convert to per-tick values
        double tps = ServerFlag.SERVER_TICKS_PER_SECOND;
        double horizontal = strength.horizontal / tps;
        double vertical = strength.vertical / tps;

        Vec oldVelocity = victim.getVelocity();
        Vec newVelocity;

        if (legacyMode && type == EntityKnockbackEvent.KnockbackType.ATTACK) {
            // Legacy sprint knockback
            newVelocity = oldVelocity.add(
                    direction.x() * horizontal,
                    vertical,
                    direction.z() * horizontal
            );
        } else {
            // Modern knockback
            double finalVertical = calculateFinalVertical(victim, oldVelocity, vertical, tps);

            newVelocity = new Vec(
                    oldVelocity.x() / 2.0 + direction.x() * horizontal * tps,
                    finalVertical,
                    oldVelocity.z() / 2.0 + direction.z() * horizontal * tps
            );
        }

        victim.setVelocity(newVelocity);

        // Track knockback for sync
        if (victim instanceof Player player) {
            KnockbackSyncHandler.getInstance().recordKnockback(player, newVelocity);

            PlayerKnockbackData data = getPlayerData(player);
            if (data != null) {
                data.lastKnockback = newVelocity;
                data.lastKnockbackTime = System.currentTimeMillis();
            }
        }
    }

    /**
     * Calculate final vertical velocity component
     */
    private double calculateFinalVertical(LivingEntity victim, Vec oldVelocity, double vertical, double tps) {
        boolean isInAir = !victim.isOnGround();
        boolean isFalling = isInAir && oldVelocity.y() < -0.08;

        if (victim.isOnGround() && !noFallingKnockback) {
            // Ground knockback with limit
            KnockbackSettings settings = currentProfile.getSettings();
            return Math.min(settings.verticalLimit(), oldVelocity.y() / 2.0 + vertical * tps);
        } else if (noFallingKnockback && isFalling) {
            // Force upward when falling
            return Math.min(vertical * tps, 10.0);
        } else {
            // Air knockback with cap
            return Math.min(oldVelocity.y() / 2.0 + vertical * tps, 10.0);
        }
    }

    // === Configuration Methods ===

    public void setProfile(KnockbackProfile profile) {
        this.currentProfile = profile;
        // Disable sync if profile doesn't support it
        if (!profile.isKnockbackSyncSupported()) {
            this.knockbackSyncEnabled = false;
        }
    }

    public KnockbackProfile getCurrentProfile() {
        return currentProfile;
    }

    public void setKnockbackSyncEnabled(boolean enabled) {
        if (enabled && !currentProfile.isKnockbackSyncSupported()) {
            MinecraftServer.LOGGER.warn("Cannot enable knockback sync for profile " +
                    currentProfile.name() + " - sync not supported");
            return;
        }
        this.knockbackSyncEnabled = enabled;
        KnockbackSyncHandler.getInstance().setEnabled(enabled);
    }

    public boolean isKnockbackSyncEnabled() {
        return knockbackSyncEnabled && currentProfile.isKnockbackSyncSupported();
    }

    public void setCustomAirMultipliers(double horizontal, double vertical) {
        this.customAirHorizontalMultiplier = horizontal;
        this.customAirVerticalMultiplier = vertical;
    }

    public void resetAirMultipliers() {
        this.customAirHorizontalMultiplier = null;
        this.customAirVerticalMultiplier = null;
    }

    public void setCustomLookWeight(double weight) {
        this.customLookWeight = Math.max(0.0, Math.min(1.0, weight));
    }

    public void resetLookWeight() {
        this.customLookWeight = null;
    }

    public double getAirHorizontalMultiplier() {
        return customAirHorizontalMultiplier != null ?
                customAirHorizontalMultiplier : currentProfile.getAirHorizontalMultiplier();
    }

    public double getAirVerticalMultiplier() {
        return customAirVerticalMultiplier != null ?
                customAirVerticalMultiplier : currentProfile.getAirVerticalMultiplier();
    }

    public double getLookWeight() {
        if (customLookWeight != null) return customLookWeight;
        return currentProfile.getLookWeight();
    }

    public void setNoFallingKnockback(boolean enabled) {
        this.noFallingKnockback = enabled;
    }

    public boolean isNoFallingKnockback() {
        return noFallingKnockback;
    }

    public void setLegacyMode(boolean legacy) {
        this.legacyMode = legacy;
    }

    public boolean isLegacyMode() {
        return legacyMode;
    }

    // === Player Data Management ===

    public PlayerKnockbackData getOrCreatePlayerData(Player player) {
        return playerDataMap.computeIfAbsent(player.getUuid(), PlayerKnockbackData::new);
    }

    public void removePlayerData(Player player) {
        playerDataMap.remove(player.getUuid());
    }

    public PlayerKnockbackData getPlayerData(Player player) {
        return playerDataMap.get(player.getUuid());
    }

    // === Debug Methods ===

    public void sendDebugInfo(Player player) {
        PlayerKnockbackData data = getPlayerData(player);

        player.sendMessage(Component.text("=== Knockback System Debug ===", NamedTextColor.GOLD));
        player.sendMessage(Component.text("Profile: " + currentProfile.name(), NamedTextColor.AQUA));
        player.sendMessage(Component.text("Sync: " + (isKnockbackSyncEnabled() ? "ENABLED" : "DISABLED"),
                isKnockbackSyncEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED));
        player.sendMessage(Component.text("No Falling KB: " + noFallingKnockback, NamedTextColor.AQUA));
        player.sendMessage(Component.text("Legacy Mode: " + legacyMode, NamedTextColor.AQUA));
        player.sendMessage(Component.text(String.format("Air Mult: H:%.2fx V:%.2fx",
                getAirHorizontalMultiplier(), getAirVerticalMultiplier()), NamedTextColor.AQUA));
        player.sendMessage(Component.text(String.format("Look Weight: %.2f", getLookWeight()), NamedTextColor.AQUA));

        if (data != null) {
            player.sendMessage(Component.text(String.format("Ping: %.2fms", data.lastPing), NamedTextColor.YELLOW));
            player.sendMessage(Component.text("In Combat: " + data.isInCombat(),
                    data.isInCombat() ? NamedTextColor.RED : NamedTextColor.GREEN));
        }

        player.sendMessage(Component.text("On Ground: " + player.isOnGround(),
                player.isOnGround() ? NamedTextColor.GREEN : NamedTextColor.YELLOW));

        Vec vel = player.getVelocity();
        player.sendMessage(Component.text(String.format("Velocity: X:%.3f Y:%.3f Z:%.3f",
                        vel.x(), vel.y(), vel.z()),
                vel.y() < -0.08 ? NamedTextColor.RED : NamedTextColor.GRAY));
    }

    /**
     * Helper class for knockback strength values
     */
    private static class KnockbackStrength {
        public final double horizontal;
        public final double vertical;

        public KnockbackStrength(double horizontal, double vertical) {
            this.horizontal = horizontal;
            this.vertical = vertical;
        }
    }
}