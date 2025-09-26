package com.test.minestom.common.pvp.features.knockback.sync;

import com.test.minestom.common.pvp.features.knockback.KnockbackHandler;
import com.test.minestom.common.pvp.features.knockback.KnockbackProfile;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerMoveEvent;
import net.minestom.server.timer.TaskSchedule;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Advanced knockback synchronization with position rewinding and lag compensation.
 * This system tracks position history and rewinds to calculate accurate knockback
 * based on where players actually were when hits occurred client-side.
 */
public class KnockbackSyncHandler {

    private static KnockbackSyncHandler instance;

    // Configuration
    private boolean enabled = false;
    private boolean offGroundSyncEnabled = true;
    private long maxRewindTime = 500; // Max ms to rewind
    private int positionHistorySize = 30; // ~1.5 seconds at 20 TPS

    // Player data
    private final Map<UUID, PlayerSyncData> syncDataMap = new ConcurrentHashMap<>();
    private final Map<UUID, PingTracker> pingTrackers = new ConcurrentHashMap<>();

    /**
     * Player synchronization data with position history
     */
    public static class PlayerSyncData {
        public final UUID uuid;
        public final LinkedList<PositionSnapshot> positionHistory = new LinkedList<>();
        public final LinkedList<VelocitySnapshot> velocityHistory = new LinkedList<>();

        public volatile double averagePing = 0;
        public volatile double jitter = 0;
        public volatile boolean syncEnabled = true;

        // Current state
        public volatile Pos currentPosition = Pos.ZERO;
        public volatile Vec currentVelocity = Vec.ZERO;
        public volatile boolean wasOnGround = true;

        public PlayerSyncData(UUID uuid) {
            this.uuid = uuid;
        }

        /**
         * Add position snapshot to history
         */
        public void addPositionSnapshot(Pos position, boolean onGround) {
            long now = System.currentTimeMillis();
            positionHistory.add(new PositionSnapshot(position, onGround, now));

            // Limit history size
            while (positionHistory.size() > 30) {
                positionHistory.removeFirst();
            }

            currentPosition = position;
            wasOnGround = onGround;
        }

        /**
         * Add velocity snapshot to history
         */
        public void addVelocitySnapshot(Vec velocity) {
            long now = System.currentTimeMillis();
            velocityHistory.add(new VelocitySnapshot(velocity, now));

            // Limit history size
            while (velocityHistory.size() > 30) {
                velocityHistory.removeFirst();
            }

            currentVelocity = velocity;
        }

        /**
         * Get position at a specific time in the past (for rewinding)
         */
        public PositionSnapshot getPositionAt(long timestampMs) {
            if (positionHistory.isEmpty()) {
                return new PositionSnapshot(currentPosition, wasOnGround, System.currentTimeMillis());
            }

            // Find closest position to target time
            PositionSnapshot closest = positionHistory.getLast();
            long targetTime = System.currentTimeMillis() - timestampMs;

            for (PositionSnapshot snapshot : positionHistory) {
                if (snapshot.timestamp >= targetTime) {
                    return snapshot;
                }
                closest = snapshot;
            }

            return closest;
        }

        /**
         * Interpolate position between two snapshots
         */
        public Pos interpolatePosition(long rewindMs) {
            if (positionHistory.size() < 2) {
                return currentPosition;
            }

            long targetTime = System.currentTimeMillis() - rewindMs;
            PositionSnapshot before = null;
            PositionSnapshot after = null;

            for (int i = 0; i < positionHistory.size() - 1; i++) {
                if (positionHistory.get(i).timestamp <= targetTime &&
                        positionHistory.get(i + 1).timestamp >= targetTime) {
                    before = positionHistory.get(i);
                    after = positionHistory.get(i + 1);
                    break;
                }
            }

            if (before == null || after == null) {
                return getPositionAt(rewindMs).position;
            }

            // Linear interpolation
            double t = (targetTime - before.timestamp) /
                    (double)(after.timestamp - before.timestamp);

            // Manual lerp calculation
            double x = before.position.x() + (after.position.x() - before.position.x()) * t;
            double y = before.position.y() + (after.position.y() - before.position.y()) * t;
            double z = before.position.z() + (after.position.z() - before.position.z()) * t;

            // Keep the yaw and pitch from the 'after' position for simplicity
            return new Pos(x, y, z, after.position.yaw(), after.position.pitch());
        }
    }

    /**
     * Position snapshot for history tracking
     */
    public static class PositionSnapshot {
        public final Pos position;
        public final boolean onGround;
        public final long timestamp;

        public PositionSnapshot(Pos position, boolean onGround, long timestamp) {
            this.position = position;
            this.onGround = onGround;
            this.timestamp = timestamp;
        }
    }

    /**
     * Velocity snapshot for history tracking
     */
    public static class VelocitySnapshot {
        public final Vec velocity;
        public final long timestamp;

        public VelocitySnapshot(Vec velocity, long timestamp) {
            this.velocity = velocity;
            this.timestamp = timestamp;
        }
    }

    /**
     * Ping tracking
     */
    public static class PingTracker {
        private final LinkedList<Long> recentPings = new LinkedList<>();

        public void recordPing(long pingMs) {
            recentPings.add(pingMs);
            while (recentPings.size() > 10) {
                recentPings.removeFirst();
            }
        }

        public double getAveragePing() {
            if (recentPings.isEmpty()) return 0;
            return recentPings.stream().mapToLong(Long::longValue).average().orElse(0);
        }

        public double getJitter() {
            if (recentPings.size() < 2) return 0;

            double avg = getAveragePing();
            double variance = recentPings.stream()
                    .mapToDouble(ping -> Math.pow(ping - avg, 2))
                    .average().orElse(0);

            return Math.sqrt(variance);
        }
    }

    private KnockbackSyncHandler() {}

    public static KnockbackSyncHandler getInstance() {
        if (instance == null) {
            instance = new KnockbackSyncHandler();
        }
        return instance;
    }

    /**
     * Initialize the sync handler
     */
    public void initialize() {
        var globalHandler = MinecraftServer.getGlobalEventHandler();

        // Track player movement for position history
        globalHandler.addListener(PlayerMoveEvent.class, event -> {
            Player player = event.getPlayer();
            PlayerSyncData data = getOrCreateSyncData(player);
            data.addPositionSnapshot(event.getNewPosition(), player.isOnGround());
            data.addVelocitySnapshot(player.getVelocity());
        });

        // Update ping data periodically
        MinecraftServer.getSchedulerManager().buildTask(() -> {
                    for (Player player : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                        updatePlayerPing(player);
                    }
                })
                .delay(TaskSchedule.seconds(1))
                .repeat(TaskSchedule.seconds(1))
                .schedule();

        MinecraftServer.LOGGER.info("[KnockbackSync] Handler initialized with position tracking");
    }

    /**
     * Update player ping data
     */
    private void updatePlayerPing(Player player) {
        PingTracker tracker = pingTrackers.computeIfAbsent(player.getUuid(), k -> new PingTracker());

        // Get latency from Minestom or estimate
        long ping = player.getLatency();
        if (ping == 0) {
            ping = 50; // Default fallback
        }

        tracker.recordPing(ping);

        PlayerSyncData syncData = getOrCreateSyncData(player);
        syncData.averagePing = tracker.getAveragePing();
        syncData.jitter = tracker.getJitter();

        // Update knockback handler
        KnockbackHandler.PlayerKnockbackData kbData = KnockbackHandler.getInstance().getPlayerData(player);
        if (kbData != null) {
            kbData.lastPing = tracker.getAveragePing();
        }
    }

    /**
     * Calculate compensated knockback with position rewinding
     */
    public Vec compensateKnockback(Player victim, Vec baseKnockback, Entity attacker, boolean isGrounded) {
        if (!enabled || !shouldSyncPlayer(victim)) {
            return baseKnockback;
        }

        PlayerSyncData victimData = getSyncData(victim);
        if (victimData == null || victimData.averagePing < 30) {
            return baseKnockback; // No compensation needed for low ping
        }

        // Don't sync if off-ground sync is disabled and player is airborne
        if (!offGroundSyncEnabled && !isGrounded) {
            return baseKnockback;
        }

        // Calculate rewind time based on attacker's ping (if player)
        long rewindTime = 0;
        if (attacker instanceof Player attackerPlayer) {
            PlayerSyncData attackerData = getSyncData(attackerPlayer);
            if (attackerData != null) {
                // Rewind to when the attacker saw the hit
                rewindTime = (long)(attackerData.averagePing / 2); // Half RTT
            }
        }

        // Get rewound positions
        Pos victimRewindPos = victimData.interpolatePosition(rewindTime);
        Pos attackerPos = attacker.getPosition();

        if (attacker instanceof Player attackerPlayer) {
            PlayerSyncData attackerData = getSyncData(attackerPlayer);
            if (attackerData != null) {
                // Also rewind attacker position
                attackerPos = attackerData.interpolatePosition(rewindTime);
            }
        }

        // Recalculate knockback direction based on rewound positions
        Vec correctedDirection = calculateCorrectedDirection(victimRewindPos, attackerPos, attacker);

        // Apply the corrected direction to knockback
        double horizontalMagnitude = Math.sqrt(baseKnockback.x() * baseKnockback.x() +
                baseKnockback.z() * baseKnockback.z());

        Vec correctedKnockback = new Vec(
                correctedDirection.x() * horizontalMagnitude,
                baseKnockback.y(), // Keep vertical unchanged
                correctedDirection.z() * horizontalMagnitude
        );

        // Apply additional compensation for victim's ping
        double victimCompensation = calculateVictimCompensation(victimData);

        return correctedKnockback.mul(victimCompensation, 1.0, victimCompensation);
    }

    /**
     * Calculate corrected knockback direction based on rewound positions
     */
    private Vec calculateCorrectedDirection(Pos victimPos, Pos attackerPos, Entity attacker) {
        // Get direction from attacker to victim at the rewound time
        double dx = victimPos.x() - attackerPos.x();
        double dz = victimPos.z() - attackerPos.z();

        // Normalize
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 0.0001) {
            // Fallback to attacker's look direction
            double yaw = Math.toRadians(attackerPos.yaw());
            dx = -Math.sin(yaw);
            dz = Math.cos(yaw);
        } else {
            dx /= distance;
            dz /= distance;
        }

        // Blend with attacker's look direction (from KnockbackHandler's lookWeight)
        double lookWeight = KnockbackHandler.getInstance().getLookWeight();
        if (lookWeight > 0) {
            double yaw = Math.toRadians(attackerPos.yaw());
            double lookX = -Math.sin(yaw);
            double lookZ = Math.cos(yaw);

            dx = dx * (1 - lookWeight) + lookX * lookWeight;
            dz = dz * (1 - lookWeight) + lookZ * lookWeight;

            // Renormalize
            distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > 0.0001) {
                dx /= distance;
                dz /= distance;
            }
        }

        return new Vec(dx, 0, dz);
    }

    /**
     * Calculate victim-side compensation factor
     */
    private double calculateVictimCompensation(PlayerSyncData victimData) {
        // Less aggressive compensation - only slight adjustments
        double pingFactor = Math.min(1.0, victimData.averagePing / 200.0);
        double jitterPenalty = Math.min(0.1, victimData.jitter / 100.0);

        // Range from 0.95 to 1.1 (instead of massive multipliers)
        return 1.0 + (pingFactor * 0.15) - jitterPenalty;
    }

    /**
     * Check if a player should have sync applied
     */
    private boolean shouldSyncPlayer(Player player) {
        PlayerSyncData syncData = getSyncData(player);
        if (syncData == null || !syncData.syncEnabled) {
            return false;
        }

        KnockbackProfile profile = KnockbackHandler.getInstance().getCurrentProfile();
        return profile.isKnockbackSyncSupported();
    }

    /**
     * Record knockback event
     */
    public void recordKnockback(Player player, Vec velocity) {
        PlayerSyncData syncData = getOrCreateSyncData(player);
        syncData.addVelocitySnapshot(velocity);
    }

    // === Data Management ===

    public PlayerSyncData getOrCreateSyncData(Player player) {
        return syncDataMap.computeIfAbsent(player.getUuid(), PlayerSyncData::new);
    }

    public PlayerSyncData getSyncData(Player player) {
        return syncDataMap.get(player.getUuid());
    }

    public void removeSyncData(Player player) {
        syncDataMap.remove(player.getUuid());
        pingTrackers.remove(player.getUuid());
    }

    public double getPlayerPing(Player player) {
        PingTracker tracker = pingTrackers.get(player.getUuid());
        return tracker != null ? tracker.getAveragePing() : 0;
    }

    // === Configuration ===

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        MinecraftServer.LOGGER.info("[KnockbackSync] " + (enabled ? "Enabled" : "Disabled"));
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setOffGroundSyncEnabled(boolean enabled) {
        this.offGroundSyncEnabled = enabled;
    }

    public boolean isOffGroundSyncEnabled() {
        return offGroundSyncEnabled;
    }

    public void setMaxRewindTime(long ms) {
        this.maxRewindTime = Math.max(50, Math.min(1000, ms));
    }

    /**
     * Get debug information
     */
    public String getDebugInfo(Player player) {
        PlayerSyncData syncData = getSyncData(player);
        PingTracker pingTracker = pingTrackers.get(player.getUuid());

        if (syncData == null || pingTracker == null) {
            return "No sync data";
        }

        return String.format(
                "Ping: %.2fms | Jitter: %.2fms | History: %d pos, %d vel",
                pingTracker.getAveragePing(),
                pingTracker.getJitter(),
                syncData.positionHistory.size(),
                syncData.velocityHistory.size()
        );
    }
}