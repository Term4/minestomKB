package com.test.minestom.common.pvp.features.blocking;

import io.github.togar2.pvp.events.EntityKnockbackEvent;
import io.github.togar2.pvp.events.FinalDamageEvent;
import io.github.togar2.pvp.feature.knockback.KnockbackSettings;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.event.EventFilter;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.*;
import net.minestom.server.event.trait.EntityInstanceEvent;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.network.packet.client.play.ClientPlayerDiggingPacket;
import net.minestom.server.network.packet.client.play.ClientUseItemPacket;
import net.minestom.server.network.packet.server.play.EntityEquipmentPacket;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.sound.SoundEvent;
import net.minestom.server.tag.Tag;
import net.minestom.server.timer.Task;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.key.Key;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Complete blocking system with preferences and MinestomPvP integration
 * Works with BlockingCommand, BlockingConfigCommand, BlockingSettingsGUI, BlockingConfig, and BlockingPreferences
 */
public class BlockingFeature {
    // Core tags
    public static final Tag<Boolean> BLOCKING = Tag.Boolean("blocking").defaultValue(false);
    public static final Tag<ItemStack> ORIGINAL_OFFHAND = Tag.ItemStack("original_offhand");
    public static final Tag<BlockingPreferences> PREFERENCES = Tag.Transient("blocking_prefs");

    // Plugin message channels
    private static final String BLOCKING_CHANNEL = "pvp:blocking";
    private static final String PREFERENCE_CHANNEL = "pvp:preference";

    // Active states
    private final Map<Integer, Boolean> blockingPlayers = new ConcurrentHashMap<>();
    private final Map<Integer, Task> particleTasks = new ConcurrentHashMap<>();

    // Configuration
    private double damageReduction;
    private double knockbackHorizontalReduction;
    private double knockbackVerticalReduction;
    private boolean enabled = true;  // Global enable/disable
    private final BlockingConfig config; // Keep reference for live updates

    // Simple constructor for basic setup
    public BlockingFeature() {
        this(0.5, 0.4);  // Default: 50% damage reduction, 40% KB reduction
    }

    // Constructor with damage and uniform knockback reduction
    public BlockingFeature(double damageReduction, double knockbackReduction) {
        this.damageReduction = damageReduction;
        this.knockbackHorizontalReduction = knockbackReduction;
        this.knockbackVerticalReduction = knockbackReduction;
        this.config = null;
    }

    // Constructor that accepts BlockingConfig (for use with GUI/commands)
    public BlockingFeature(BlockingConfig config) {
        this.config = config;
        this.damageReduction = config.getDamageReduction();
        this.knockbackHorizontalReduction = 1.0 - config.getKnockbackHorizontalMultiplier();
        this.knockbackVerticalReduction = 1.0 - config.getKnockbackVerticalMultiplier();
    }

    /**
     * Create an event node for this feature (for easy registration)
     */
    public EventNode<EntityInstanceEvent> createNode() {
        EventNode<EntityInstanceEvent> node = EventNode.type("blocking-feature",
                EventFilter.from(EntityInstanceEvent.class, Entity.class, EntityInstanceEvent::getEntity));

        // Initialize all components
        init(node);
        initDamageReduction(node);
        initKnockbackReduction(node);

        return node;
    }

    /**
     * Initialize core blocking mechanics
     */
    public void init(EventNode<EntityInstanceEvent> node) {
        // Initialize preferences on spawn
        node.addListener(PlayerSpawnEvent.class, event -> {
            Player player = event.getPlayer();
            if (player.getTag(PREFERENCES) == null) {
                BlockingPreferences prefs = new BlockingPreferences();
                // Default preferences for testing
                prefs.showShieldOnSelf = true;
                prefs.showShieldOnOthers = true;
                prefs.showParticlesOnSelf = true;
                prefs.showParticlesOnOthers = false;
                prefs.showActionBarOnBlock = true;
                prefs.playSoundOnBlock = false;
                prefs.particleType = BlockingPreferences.ParticleType.CRIT;
                prefs.particleCount = 8;
                player.setTag(PREFERENCES, prefs);
            }
        });

        // Handle blocking start/stop via packets
        node.addListener(PlayerPacketEvent.class, event -> {
            if (!enabled) return;  // Check if globally enabled

            Player player = event.getPlayer();

            if (event.getPacket() instanceof ClientUseItemPacket) {
                ItemStack mainHand = player.getItemInMainHand();
                if (isSword(mainHand) && !isBlocking(player)) {
                    startBlocking(player);
                }
            } else if (event.getPacket() instanceof ClientPlayerDiggingPacket digging) {
                if (digging.status() == ClientPlayerDiggingPacket.Status.UPDATE_ITEM_STATE && isBlocking(player)) {
                    stopBlocking(player);
                }
            }
        });

        // Stop blocking on slot change
        node.addListener(PlayerChangeHeldSlotEvent.class, event -> {
            if (isBlocking(event.getPlayer())) {
                stopBlocking(event.getPlayer());
            }
        });

        // Keep animation active
        node.addListener(PlayerTickEvent.class, event -> {
            Player player = event.getPlayer();
            if (isBlocking(player)) {
                player.refreshActiveHand(true, false, false);
            }
        });

        // Cleanup on disconnect
        node.addListener(PlayerDisconnectEvent.class, event -> {
            stopBlocking(event.getPlayer());
            blockingPlayers.remove(event.getPlayer().getEntityId());
            stopParticleTask(event.getPlayer());
        });
    }

    /**
     * Initialize damage reduction with MinestomPvP
     */
    public void initDamageReduction(EventNode<EntityInstanceEvent> node) {
        node.addListener(FinalDamageEvent.class, event -> {
            if (!enabled) return;  // Check if globally enabled
            if (!(event.getEntity() instanceof Player victim)) return;

            if (isBlocking(victim)) {
                Damage damage = event.getDamage();
                float originalAmount = damage.getAmount();

                // Get current damage reduction from config if available
                double currentReduction = config != null ? config.getDamageReduction() : damageReduction;
                float reducedAmount = originalAmount * (float)(1.0 - currentReduction);

                // Apply damage reduction
                damage.setAmount(reducedAmount);

                // Feedback based on preferences
                BlockingPreferences prefs = victim.getTag(PREFERENCES);
                if (prefs != null) {
                    if (prefs.showActionBarOnBlock) {
                        victim.sendActionBar(Component.text(String.format("⛨ Blocked! %.1f → %.1f",
                                originalAmount, reducedAmount), NamedTextColor.GOLD));
                    }

                    // Play anvil sound if enabled and damage was actually reduced
                    if (prefs.playAnvilSoundOnSuccessfulBlock && originalAmount > reducedAmount) {
                        victim.playSound(
                                Sound.sound(SoundEvent.BLOCK_ANVIL_LAND.key(), Sound.Source.PLAYER, 1.0f, 1f),
                                victim.getPosition()
                        );
                    }
                }
            }
        });
    }

    /**
     * Initialize knockback reduction with MinestomPvP
     */
    public void initKnockbackReduction(EventNode<EntityInstanceEvent> node) {
        node.addListener(EntityKnockbackEvent.class, event -> {
            if (!enabled) return;  // Check if globally enabled
            if (!(event.getEntity() instanceof Player victim)) return;

            if (isBlocking(victim)) {
                var settings = event.getSettings();
                double tps = net.minestom.server.ServerFlag.SERVER_TICKS_PER_SECOND;

                // Get current reductions from config if available
                double hReduction = config != null ? (1.0 - config.getKnockbackHorizontalMultiplier()) : knockbackHorizontalReduction;
                double vReduction = config != null ? (1.0 - config.getKnockbackVerticalMultiplier()) : knockbackVerticalReduction;

                // Extract base values and apply separate reductions
                double horizontalMultiplier = 1.0 - hReduction;
                double verticalMultiplier = 1.0 - vReduction;

                var newSettings = KnockbackSettings.builder()
                        .horizontal((settings.horizontal() / tps) * horizontalMultiplier)
                        .vertical((settings.vertical() / tps) * verticalMultiplier)
                        .verticalLimit(settings.verticalLimit() / tps)
                        .extraHorizontal((settings.extraHorizontal() / tps) * horizontalMultiplier)
                        .extraVertical((settings.extraVertical() / tps) * verticalMultiplier)
                        .build();

                event.setSettings(newSettings);
            }
        });
    }

    private void startBlocking(Player player) {
        if (!enabled) return;  // Check if globally enabled
        if (isBlocking(player)) return;

        player.setTag(BLOCKING, true);
        blockingPlayers.put(player.getEntityId(), true);
        player.setTag(ORIGINAL_OFFHAND, player.getItemInOffHand());

        BlockingPreferences prefs = player.getTag(PREFERENCES);

        // Update visuals
        updateBlockingVisuals(player, true);

        // Notifications
        if (prefs != null) {
            if (prefs.showActionBarOnBlock) {
                player.sendActionBar(Component.text("⚔ Blocking ⚔", NamedTextColor.YELLOW));
            }

            if (prefs.playSoundOnBlock) {
                player.playSound(Sound.sound(
                        Key.key("minecraft:random.click"),
                        Sound.Source.PLAYER,
                        1.0f, 0.5f
                ), player.getPosition());
            }
        }

        // Start particles
        startParticleTask(player);
    }

    private void stopBlocking(Player player) {
        if (!isBlocking(player)) return;

        player.setTag(BLOCKING, false);
        blockingPlayers.remove(player.getEntityId());

        updateBlockingVisuals(player, false);
        stopParticleTask(player);

        BlockingPreferences prefs = player.getTag(PREFERENCES);
        if (prefs != null && prefs.showActionBarOnBlock) {
            player.sendActionBar(Component.empty());
        }

        player.removeTag(ORIGINAL_OFFHAND);
    }

    private void updateBlockingVisuals(Player blockingPlayer, boolean blocking) {
        BlockingPreferences selfPrefs = blockingPlayer.getTag(PREFERENCES);
        ItemStack original = blockingPlayer.getTag(ORIGINAL_OFFHAND);
        if (original == null) original = ItemStack.AIR;

        // Update for other viewers
        for (Player viewer : blockingPlayer.getViewers()) {
            BlockingPreferences viewerPrefs = viewer.getTag(PREFERENCES);

            ItemStack toShow = blocking && viewerPrefs != null && viewerPrefs.showShieldOnOthers
                    ? ItemStack.of(Material.SHIELD)
                    : original;

            viewer.sendPacket(new EntityEquipmentPacket(
                    blockingPlayer.getEntityId(),
                    Map.of(EquipmentSlot.OFF_HAND, toShow)
            ));
        }

        // Update for self
        ItemStack selfOffhand = blocking && selfPrefs != null && selfPrefs.showShieldOnSelf
                ? ItemStack.of(Material.SHIELD)
                : original;

        blockingPlayer.sendPacket(new EntityEquipmentPacket(
                blockingPlayer.getEntityId(),
                Map.of(EquipmentSlot.OFF_HAND, selfOffhand)
        ));
    }

    private void startParticleTask(Player blockingPlayer) {
        stopParticleTask(blockingPlayer);

        Task task = MinecraftServer.getSchedulerManager()
                .buildTask(() -> sendBlockingParticles(blockingPlayer))
                .repeat(Duration.ofMillis(100))
                .schedule();

        particleTasks.put(blockingPlayer.getEntityId(), task);
    }

    private void stopParticleTask(Player player) {
        Task task = particleTasks.remove(player.getEntityId());
        if (task != null) {
            task.cancel();
        }
    }

    private void sendBlockingParticles(Player blockingPlayer) {
        if (!enabled || !isBlocking(blockingPlayer)) return;

        Pos pos = blockingPlayer.getPosition();
        BlockingPreferences selfPrefs = blockingPlayer.getTag(PREFERENCES);

        // Send to other viewers
        for (Player viewer : blockingPlayer.getViewers()) {
            BlockingPreferences viewerPrefs = viewer.getTag(PREFERENCES);
            if (viewerPrefs != null && viewerPrefs.showParticlesOnOthers) {
                sendParticleCircle(viewer, pos, viewerPrefs);
            }
        }

        // Send to self
        if (selfPrefs != null && selfPrefs.showParticlesOnSelf) {
            sendParticleCircle(blockingPlayer, pos, selfPrefs);
        }
    }

    private void sendParticleCircle(Player viewer, Pos position, BlockingPreferences prefs) {
        for (int i = 0; i < prefs.particleCount; i++) {
            double angle = (2 * Math.PI * i) / prefs.particleCount;
            double x = position.x() + BlockingPreferences.PARTICLE_RADIUS * Math.cos(angle);
            double z = position.z() + BlockingPreferences.PARTICLE_RADIUS * Math.sin(angle);
            double y = position.y() + 1.0;

            ParticlePacket packet = createParticlePacket(prefs.particleType, x, y, z);
            viewer.sendPacket(packet);
        }
    }

    private ParticlePacket createParticlePacket(BlockingPreferences.ParticleType type, double x, double y, double z) {
        return switch (type) {
            case DUST -> new ParticlePacket(
                    Particle.DUST.withColor(new net.minestom.server.color.Color(255, 0, 0)),
                    x, y, z, 0, 0, 0, 0, 1
            );
            case BLOCK -> new ParticlePacket(
                    Particle.BLOCK.withBlock(net.minestom.server.instance.block.Block.STONE),
                    x, y, z, 0, 0, 0, 0, 1
            );
            case ITEM -> new ParticlePacket(
                    Particle.ITEM.withItem(ItemStack.of(Material.SLIME_BALL)),
                    x, y, z, 0, 0, 0, 0, 1
            );
            default -> new ParticlePacket(
                    type.particle,
                    x, y, z, 0, 0, 0, 0, 1
            );
        };
    }

    // ========== PUBLIC METHODS ==========

    /**
     * Check if a player is currently blocking
     */
    public boolean isBlocking(Player player) {
        return Boolean.TRUE.equals(blockingPlayers.get(player.getEntityId()));
    }

    /**
     * Enable or disable the blocking feature globally
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        // If disabling, stop all active blocks
        if (!enabled) {
            for (Player player : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (isBlocking(player)) {
                    stopBlocking(player);
                }
            }
        }
    }

    /**
     * Check if blocking is globally enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    // Configuration setters
    public void setDamageReduction(double reduction) {
        this.damageReduction = reduction;
        if (this.config != null) {
            this.config.setDamageReduction(reduction);
        }
    }

    public void setKnockbackHorizontalReduction(double reduction) {
        this.knockbackHorizontalReduction = reduction;
        if (this.config != null) {
            // Note: config stores multiplier, not reduction
            this.config.setKnockbackHorizontalMultiplier(1.0 - reduction);
        }
    }

    public void setKnockbackVerticalReduction(double reduction) {
        this.knockbackVerticalReduction = reduction;
        if (this.config != null) {
            // Note: config stores multiplier, not reduction
            this.config.setKnockbackVerticalMultiplier(1.0 - reduction);
        }
    }

    // Configuration getters
    public double getDamageReduction() {
        return config != null ? config.getDamageReduction() : damageReduction;
    }

    public double getKnockbackHorizontalReduction() {
        return config != null ? (1.0 - config.getKnockbackHorizontalMultiplier()) : knockbackHorizontalReduction;
    }

    public double getKnockbackVerticalReduction() {
        return config != null ? (1.0 - config.getKnockbackVerticalMultiplier()) : knockbackVerticalReduction;
    }

    // Utility method
    private boolean isSword(ItemStack stack) {
        return stack != null && stack.material().registry().key().value().contains("sword");
    }
}