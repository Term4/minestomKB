package com.test.minestom.setup;

import com.test.minestom.common.commands.global.KnockbackCommand;
import com.test.minestom.common.pvp.features.knockback.KnockbackHandler;
import com.test.minestom.common.pvp.features.knockback.KnockbackProfile;
import io.github.togar2.pvp.MinestomPvP;
import io.github.togar2.pvp.feature.CombatFeatures;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Example setup for TestPvP with the standalone knockback system
 */
public class TestPvPSetup {

    private static KnockbackHandler knockbackSystem;

    /**
     * Initialize the complete PvP system
     */
    public static void initialize() {
        // ========================================
        // STEP 1: Initialize MinestomPvP
        // ========================================
        MinestomPvP.init();

        // ========================================
        // STEP 2: Set up combat features (legacy/modern)
        // ========================================
        var combatFeatures = CombatFeatures.legacyVanilla(); // Use legacy for 1.8 style
        var eventNode = combatFeatures.createNode();
        MinecraftServer.getGlobalEventHandler().addChild(eventNode);

        // ========================================
        // STEP 3: Initialize custom knockback system
        // ========================================
        knockbackSystem = KnockbackHandler.getInstance();
        knockbackSystem.initialize();

        // Configure defaults
        knockbackSystem.setProfile(KnockbackProfile.MINEMEN);  // Set default profile
        knockbackSystem.setNoFallingKnockback(true);          // 1.8 style (no falling KB)
        knockbackSystem.setLegacyMode(true);                  // Legacy combat mode

        // ========================================
        // STEP 4: Register commands
        // ========================================
        var commandManager = MinecraftServer.getCommandManager();
        commandManager.register(new KnockbackCommand());

        // ========================================
        // STEP 5: Register player events
        // ========================================
        var globalHandler = MinecraftServer.getGlobalEventHandler();

        // Welcome message
        globalHandler.addListener(PlayerSpawnEvent.class, event -> {
            Player player = event.getPlayer();

            // Enable legacy attack for all players
            MinestomPvP.setLegacyAttack(player, true);

            // Schedule welcome message
            MinecraftServer.getSchedulerManager().scheduleTask(() -> {
                if (player.isOnline()) {
                    sendWelcomeMessage(player);
                }
                return net.minestom.server.timer.TaskSchedule.stop();
            }, net.minestom.server.timer.TaskSchedule.seconds(1));
        });

        // Log initialization
        MinecraftServer.LOGGER.info("================================================");
        MinecraftServer.LOGGER.info("Custom Knockback System Initialized!");
        MinecraftServer.LOGGER.info("Profile: " + knockbackSystem.getCurrentProfile().name());
        MinecraftServer.LOGGER.info("No Falling KB: " + knockbackSystem.isNoFallingKnockback());
        MinecraftServer.LOGGER.info("================================================");
    }

    /**
     * Send welcome message
     */
    private static void sendWelcomeMessage(Player player) {
        var profile = knockbackSystem.getCurrentProfile();

        Component welcome = Component.text()
                .append(Component.text("═══════════════════════════", NamedTextColor.DARK_GRAY))
                .append(Component.newline())
                .append(Component.text("⚔ ", NamedTextColor.RED))
                .append(Component.text("Custom KB System", NamedTextColor.GOLD, TextDecoration.BOLD))
                .append(Component.text(" Active", NamedTextColor.GREEN))
                .append(Component.text(" ⚔", NamedTextColor.RED))
                .append(Component.newline())
                .append(Component.text("Profile: ", NamedTextColor.YELLOW))
                .append(Component.text(profile.name(), NamedTextColor.WHITE))
                .append(Component.newline())
                .append(Component.text("Type ", NamedTextColor.GRAY))
                .append(Component.text("/kb help", NamedTextColor.AQUA))
                .append(Component.text(" for commands", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("═══════════════════════════", NamedTextColor.DARK_GRAY))
                .build(); // Added .build() here

        player.sendMessage(welcome);
    }

    /**
     * Quick presets for different server types
     */
    public static class Presets {

        public static void hypixel() {
            knockbackSystem.setProfile(KnockbackProfile.HYPIXEL);
            knockbackSystem.setNoFallingKnockback(true);
            knockbackSystem.setLegacyMode(true);
            MinecraftServer.LOGGER.info("Applied HYPIXEL preset");
        }

        public static void minemen() {
            knockbackSystem.setProfile(KnockbackProfile.MINEMEN);
            knockbackSystem.setNoFallingKnockback(true);
            knockbackSystem.setLegacyMode(true);
            MinecraftServer.LOGGER.info("Applied MINEMEN preset");
        }

        public static void combo() {
            knockbackSystem.setProfile(KnockbackProfile.COMBO);
            knockbackSystem.setNoFallingKnockback(true);
            knockbackSystem.setLegacyMode(true);
            MinecraftServer.LOGGER.info("Applied COMBO preset");
        }

        public static void sumo() {
            knockbackSystem.setProfile(KnockbackProfile.SUMO);
            knockbackSystem.setNoFallingKnockback(true);
            knockbackSystem.setLegacyMode(true);
            MinecraftServer.LOGGER.info("Applied SUMO preset");
        }

        public static void vanilla() {
            knockbackSystem.setProfile(KnockbackProfile.VANILLA);
            knockbackSystem.setNoFallingKnockback(false); // Normal falling KB
            knockbackSystem.setLegacyMode(false);         // Modern combat
            MinecraftServer.LOGGER.info("Applied VANILLA preset");
        }

        public static void vanilla18() {
            knockbackSystem.setProfile(KnockbackProfile.VANILLA);
            knockbackSystem.setNoFallingKnockback(true);  // 1.8 style
            knockbackSystem.setLegacyMode(true);          // Legacy combat
            MinecraftServer.LOGGER.info("Applied VANILLA 1.8 preset");
        }
    }
}