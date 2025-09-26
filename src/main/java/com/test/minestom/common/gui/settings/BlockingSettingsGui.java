package com.test.minestom.common.gui.settings;

import com.test.minestom.common.pvp.features.blocking.BlockingConfig;
import com.test.minestom.common.pvp.features.blocking.BlockingFeature;
import com.test.minestom.common.pvp.features.blocking.BlockingPreferences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.key.Key;
import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.component.DataComponents;
import xyz.xenondevs.invui.gui.Gui;
import xyz.xenondevs.invui.item.builder.ItemBuilder;
import xyz.xenondevs.invui.item.impl.SimpleItem;
import xyz.xenondevs.invui.window.Window;

import java.util.List;

/**
 * Blocking settings GUI using InvUI
 */
public class BlockingSettingsGui {

    private static BlockingConfig globalConfig; // Store reference to config

    public static void setConfig(BlockingConfig config) {
        globalConfig = config;
    }

    public static void open(Player player) {
        BlockingPreferences prefs = player.getTag(BlockingFeature.PREFERENCES);
        if (prefs == null) {
            prefs = new BlockingPreferences();
            player.setTag(BlockingFeature.PREFERENCES, prefs);
        }

        // Create the GUI
        Gui gui = Gui.normal()
                .setStructure(
                        "# # # # # # # # #",
                        "# a . b . c . d #",
                        "# e . f . . . . #",
                        "# g . h . j . i #",
                        "# # # # # # # # #"
                )
                .addIngredient('#', createBorderItem())
                .addIngredient('a', createToggleItem(
                        Material.SHIELD,
                        "Show Shield on Others",
                        "See shields when other players block",
                        prefs.showShieldOnOthers,
                        player, prefs, "showShieldOnOthers"
                ))
                .addIngredient('b', createToggleItem(
                        Material.BLAZE_POWDER,
                        "Show Particles on Others",
                        "See particles when other players block",
                        prefs.showParticlesOnOthers,
                        player, prefs, "showParticlesOnOthers"
                ))
                .addIngredient('c', createParticleTypeItem(player, prefs))
                .addIngredient('d', createParticleCountItem(player, prefs))
                .addIngredient('e', createToggleItem(
                        Material.GOLDEN_CHESTPLATE,
                        "Show Shield on Self",
                        "See shield when you block",
                        prefs.showShieldOnSelf,
                        player, prefs, "showShieldOnSelf"
                ))
                .addIngredient('f', createToggleItem(
                        Material.GLOWSTONE_DUST,
                        "Show Particles on Self",
                        "See particles when you block",
                        prefs.showParticlesOnSelf,
                        player, prefs, "showParticlesOnSelf"
                ))
                .addIngredient('g', createToggleItem(
                        Material.PAPER,
                        "Action Bar Notification",
                        "Show 'Blocking' in action bar",
                        prefs.showActionBarOnBlock,
                        player, prefs, "showActionBarOnBlock"
                ))
                .addIngredient('h', createToggleItem(
                        Material.NOTE_BLOCK,
                        "Play Sound on Block",
                        "Play sound when you start blocking",
                        prefs.playSoundOnBlock,
                        player, prefs, "playSoundOnBlock"
                ))
                .addIngredient('j', createToggleItem(
                        Material.ANVIL,
                        "Anvil Sound on Successful Block",
                        "Play anvil sound when you block damage",
                        prefs.playAnvilSoundOnSuccessfulBlock,
                        player, prefs, "playAnvilSoundOnSuccessfulBlock"
                ))
                .addIngredient('i', createInfoItem(globalConfig))
                .build();

        // Open the window
        Window window = Window.single()
                .setViewer(player)
                .setTitle(Component.text("Blocking Settings", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .setGui(gui)
                .build();

        window.open();
    }

    private static SimpleItem createBorderItem() {
        return new SimpleItem(new ItemBuilder(
                ItemStack.builder(Material.GRAY_STAINED_GLASS_PANE)
                        .set(DataComponents.CUSTOM_NAME, Component.empty())
                        .build()
        ));
    }

    private static SimpleItem createToggleItem(Material material, String name, String description,
                                               boolean enabled, Player player, BlockingPreferences prefs,
                                               String field) {
        ItemStack itemStack = ItemStack.builder(enabled ? material : Material.BARRIER)
                .set(DataComponents.CUSTOM_NAME,
                        Component.text(name, enabled ? NamedTextColor.GREEN : NamedTextColor.RED))
                .set(DataComponents.LORE, List.of(
                        Component.text(description, NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text(enabled ? "✓ Enabled" : "✗ Disabled",
                                enabled ? NamedTextColor.GREEN : NamedTextColor.RED),
                        Component.text("Click to toggle", NamedTextColor.YELLOW)
                ))
                .build();

        return new SimpleItem(new ItemBuilder(itemStack), click -> {
            click.getEvent().setCancelled(true);

            // Toggle the field using reflection or switch
            switch (field) {
                case "showShieldOnOthers" -> prefs.showShieldOnOthers = !prefs.showShieldOnOthers;
                case "showParticlesOnOthers" -> prefs.showParticlesOnOthers = !prefs.showParticlesOnOthers;
                case "showShieldOnSelf" -> prefs.showShieldOnSelf = !prefs.showShieldOnSelf;
                case "showParticlesOnSelf" -> prefs.showParticlesOnSelf = !prefs.showParticlesOnSelf;
                case "showActionBarOnBlock" -> prefs.showActionBarOnBlock = !prefs.showActionBarOnBlock;
                case "playSoundOnBlock" -> prefs.playSoundOnBlock = !prefs.playSoundOnBlock;
                case "playAnvilSoundOnSuccessfulBlock" -> prefs.playAnvilSoundOnSuccessfulBlock = !prefs.playAnvilSoundOnSuccessfulBlock;
            }

            playClickSound(player);
            open(player); // Refresh GUI
        });
    }

    private static SimpleItem createParticleTypeItem(Player player, BlockingPreferences prefs) {
        ItemStack itemStack = ItemStack.builder(prefs.particleType.icon)
                .set(DataComponents.CUSTOM_NAME, Component.text("Particle Type", NamedTextColor.AQUA))
                .set(DataComponents.LORE, List.of(
                        Component.text("Current: " + prefs.particleType.displayName, NamedTextColor.YELLOW),
                        Component.empty(),
                        Component.text("Right-click to cycle forward", NamedTextColor.GREEN),
                        Component.text("Left-click to cycle backward", NamedTextColor.RED)
                ))
                .build();

        return new SimpleItem(new ItemBuilder(itemStack), click -> {
            click.getEvent().setCancelled(true);
            BlockingPreferences.ParticleType[] types = BlockingPreferences.ParticleType.values();
            int current = prefs.particleType.ordinal();

            var clickInfo = click.getEvent().getClick();
            if (clickInfo instanceof net.minestom.server.inventory.click.Click.Right ||
                    clickInfo instanceof net.minestom.server.inventory.click.Click.RightShift) {
                prefs.particleType = types[(current + 1) % types.length];
                playClickSound(player, 1.2f);
            } else {
                prefs.particleType = types[(current - 1 + types.length) % types.length];
                playClickSound(player, 0.8f);
            }

            open(player);
        });
    }

    private static SimpleItem createParticleCountItem(Player player, BlockingPreferences prefs) {
        ItemStack itemStack = ItemStack.builder(Material.REPEATER)
                .set(DataComponents.CUSTOM_NAME, Component.text("Particle Count", NamedTextColor.AQUA))
                .set(DataComponents.LORE, List.of(
                        Component.text("Current: " + prefs.particleCount, NamedTextColor.YELLOW),
                        Component.empty(),
                        Component.text("Right-click to increase", NamedTextColor.GREEN),
                        Component.text("Left-click to decrease", NamedTextColor.RED),
                        Component.text("Shift-click to reset", NamedTextColor.GRAY)
                ))
                .amount(Math.max(1, Math.min(64, prefs.particleCount)))
                .build();

        return new SimpleItem(new ItemBuilder(itemStack), click -> {
            click.getEvent().setCancelled(true);

            var clickInfo = click.getEvent().getClick();
            if (clickInfo instanceof net.minestom.server.inventory.click.Click.RightShift ||
                    clickInfo instanceof net.minestom.server.inventory.click.Click.LeftShift) {
                prefs.particleCount = 8; // Reset
                playClickSound(player, 1.0f);
            } else if (clickInfo instanceof net.minestom.server.inventory.click.Click.Right) {
                prefs.particleCount = Math.min(20, prefs.particleCount + 1);
                playClickSound(player, 1.2f);
            } else {
                prefs.particleCount = Math.max(1, prefs.particleCount - 1);
                playClickSound(player, 0.8f);
            }

            open(player);
        });
    }

    private static SimpleItem createInfoItem(BlockingConfig config) {
        // Get current values from config or use defaults
        double damageReduction = config != null ? config.getDamageReduction() : 0.5;
        double hKnockbackReduction = config != null ? (1.0 - config.getKnockbackHorizontalMultiplier()) : 0.6;
        double vKnockbackReduction = config != null ? (1.0 - config.getKnockbackVerticalMultiplier()) : 0.6;

        ItemStack itemStack = ItemStack.builder(Material.BOOK)
                .set(DataComponents.CUSTOM_NAME, Component.text("Info", NamedTextColor.YELLOW))
                .set(DataComponents.LORE, List.of(
                        Component.text("Blocking System Settings", NamedTextColor.GOLD),
                        Component.empty(),
                        Component.text("• Right-click with sword to block", NamedTextColor.GRAY),
                        Component.text(String.format("• %.0f%% damage reduction", damageReduction * 100), NamedTextColor.GRAY),
                        Component.text(String.format("• %.0f%% horizontal KB reduction", hKnockbackReduction * 100), NamedTextColor.GRAY),
                        Component.text(String.format("• %.0f%% vertical KB reduction", vKnockbackReduction * 100), NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("Your preferences are saved automatically", NamedTextColor.GREEN)
                ))
                .build();

        return new SimpleItem(new ItemBuilder(itemStack));
    }

    private static void playClickSound(Player player) {
        playClickSound(player, 1.0f);
    }

    private static void playClickSound(Player player, float pitch) {
        player.playSound(Sound.sound(
                Key.key("minecraft:ui.button.click"),
                Sound.Source.MASTER,
                0.5f, pitch
        ));
    }
}