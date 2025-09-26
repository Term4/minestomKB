package com.test.minestom.common.commands.global;

import com.test.minestom.common.pvp.features.blocking.BlockingConfig;
import com.test.minestom.common.pvp.features.blocking.BlockingFeature;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.entity.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Command to configure blocking system at runtime
 */
public class BlockingConfigCommand extends Command {

    private final BlockingConfig config;
    private final BlockingFeature feature;

    public BlockingConfigCommand(BlockingConfig config, BlockingFeature feature) {
        super("blockconfig", "bconfig");

        this.config = config;
        this.feature = feature;

        // Default - show current config
        setDefaultExecutor((sender, context) -> {
            if (!(sender instanceof Player player)) return;

            player.sendMessage(Component.text("=== Blocking Configuration ===", NamedTextColor.GOLD));
            player.sendMessage(Component.text("Damage Reduction: ", NamedTextColor.YELLOW)
                    .append(Component.text(String.format("%.0f%%", config.getDamageReduction() * 100), NamedTextColor.WHITE)));
            player.sendMessage(Component.text("Horizontal KB Reduction: ", NamedTextColor.YELLOW)
                    .append(Component.text(String.format("%.0f%%", (1.0 - config.getKnockbackHorizontalMultiplier()) * 100), NamedTextColor.WHITE)));
            player.sendMessage(Component.text("Vertical KB Reduction: ", NamedTextColor.YELLOW)
                    .append(Component.text(String.format("%.0f%%", (1.0 - config.getKnockbackVerticalMultiplier()) * 100), NamedTextColor.WHITE)));
            player.sendMessage(Component.text("Show Messages: ", NamedTextColor.YELLOW)
                    .append(Component.text(config.isShowDamageMessages() ? "ON" : "OFF",
                            config.isShowDamageMessages() ? NamedTextColor.GREEN : NamedTextColor.RED)));
            player.sendMessage(Component.text("Show Effects: ", NamedTextColor.YELLOW)
                    .append(Component.text(config.isShowBlockEffects() ? "ON" : "OFF",
                            config.isShowBlockEffects() ? NamedTextColor.GREEN : NamedTextColor.RED)));
            player.sendMessage(Component.empty());
            player.sendMessage(Component.text("Commands: /blockconfig <damage|knockback|messages|effects>", NamedTextColor.GRAY));
        });

        // Damage reduction command
        var damageArg = ArgumentType.Literal("damage");
        var damageValueArg = ArgumentType.Double("percentage").between(0.0, 100.0);

        addSyntax((sender, context) -> {
            if (!(sender instanceof Player player)) return;

            double percentage = context.get(damageValueArg);
            double reduction = percentage / 100.0;

            config.setDamageReduction(reduction);
            feature.setDamageReduction(reduction);

            player.sendMessage(Component.text("✓ Damage reduction set to ", NamedTextColor.GREEN)
                    .append(Component.text(String.format("%.0f%%", percentage), NamedTextColor.YELLOW)));
        }, damageArg, damageValueArg);

        // Horizontal knockback reduction command
        var hKnockbackArg = ArgumentType.Literal("hkb");
        var hKnockbackValueArg = ArgumentType.Double("percentage").between(0.0, 100.0);

        addSyntax((sender, context) -> {
            if (!(sender instanceof Player player)) return;

            double percentage = context.get(hKnockbackValueArg);
            double multiplier = 1.0 - (percentage / 100.0);

            config.setKnockbackHorizontalMultiplier(multiplier);
            feature.setKnockbackHorizontalReduction(percentage / 100.0);

            player.sendMessage(Component.text("✓ Horizontal knockback reduction set to ", NamedTextColor.GREEN)
                    .append(Component.text(String.format("%.0f%%", percentage), NamedTextColor.YELLOW)));
        }, hKnockbackArg, hKnockbackValueArg);

        // Vertical knockback reduction command
        var vKnockbackArg = ArgumentType.Literal("vkb");
        var vKnockbackValueArg = ArgumentType.Double("percentage").between(0.0, 100.0);

        addSyntax((sender, context) -> {
            if (!(sender instanceof Player player)) return;

            double percentage = context.get(vKnockbackValueArg);
            double multiplier = 1.0 - (percentage / 100.0);

            config.setKnockbackVerticalMultiplier(multiplier);
            feature.setKnockbackVerticalReduction(percentage / 100.0);

            player.sendMessage(Component.text("✓ Vertical knockback reduction set to ", NamedTextColor.GREEN)
                    .append(Component.text(String.format("%.0f%%", percentage), NamedTextColor.YELLOW)));
        }, vKnockbackArg, vKnockbackValueArg);

        // Toggle damage messages
        var messagesArg = ArgumentType.Literal("messages");

        addSyntax((sender, context) -> {
            if (!(sender instanceof Player player)) return;

            boolean newState = !config.isShowDamageMessages();
            config.setShowDamageMessages(newState);

            player.sendMessage(Component.text("✓ Damage messages ", NamedTextColor.GREEN)
                    .append(Component.text(newState ? "ENABLED" : "DISABLED",
                            newState ? NamedTextColor.GREEN : NamedTextColor.RED)));
        }, messagesArg);

        // Toggle block effects
        var effectsArg = ArgumentType.Literal("effects");

        addSyntax((sender, context) -> {
            if (!(sender instanceof Player player)) return;

            boolean newState = !config.isShowBlockEffects();
            config.setShowBlockEffects(newState);

            player.sendMessage(Component.text("✓ Block effects ", NamedTextColor.GREEN)
                    .append(Component.text(newState ? "ENABLED" : "DISABLED",
                            newState ? NamedTextColor.GREEN : NamedTextColor.RED)));
        }, effectsArg);

        // Quick presets
        var presetArg = ArgumentType.Literal("preset");
        var presetTypeArg = ArgumentType.Word("type").from("vanilla", "reduced", "minimal", "maximum");

        // Update presets for separated knockback
        addSyntax((sender, context) -> {
            if (!(sender instanceof Player player)) return;

            String preset = context.get(presetTypeArg);

            switch (preset) {
                case "vanilla" -> {
                    config.setDamageReduction(0.5);
                    config.setKnockbackHorizontalMultiplier(0.4);
                    config.setKnockbackVerticalMultiplier(0.4);
                    feature.setDamageReduction(0.5);
                    feature.setKnockbackHorizontalReduction(0.6);
                    feature.setKnockbackVerticalReduction(0.6);
                    player.sendMessage(Component.text("✓ Applied VANILLA preset (50% damage, 60% KB reduction)", NamedTextColor.GREEN));
                }
                case "reduced" -> {
                    config.setDamageReduction(0.25);
                    config.setKnockbackHorizontalMultiplier(0.7);
                    config.setKnockbackVerticalMultiplier(0.7);
                    feature.setDamageReduction(0.25);
                    feature.setKnockbackHorizontalReduction(0.3);
                    feature.setKnockbackVerticalReduction(0.3);
                    player.sendMessage(Component.text("✓ Applied REDUCED preset (25% damage, 30% KB reduction)", NamedTextColor.GREEN));
                }
                case "minimal" -> {
                    config.setDamageReduction(0.1);
                    config.setKnockbackHorizontalMultiplier(0.9);
                    config.setKnockbackVerticalMultiplier(0.9);
                    feature.setDamageReduction(0.1);
                    feature.setKnockbackHorizontalReduction(0.1);
                    feature.setKnockbackVerticalReduction(0.1);
                    player.sendMessage(Component.text("✓ Applied MINIMAL preset (10% damage, 10% KB reduction)", NamedTextColor.GREEN));
                }
                case "maximum" -> {
                    config.setDamageReduction(0.75);
                    config.setKnockbackHorizontalMultiplier(0.1);
                    config.setKnockbackVerticalMultiplier(0.1);
                    feature.setDamageReduction(0.75);
                    feature.setKnockbackHorizontalReduction(0.9);
                    feature.setKnockbackVerticalReduction(0.9);
                    player.sendMessage(Component.text("✓ Applied MAXIMUM preset (75% damage, 90% KB reduction)", NamedTextColor.GREEN));
                }
            }
        }, presetArg, presetTypeArg);
    }
}