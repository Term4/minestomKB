package com.test.minestom.common.commands.global;

import com.test.minestom.common.pvp.features.knockback.KnockbackHandler;
import com.test.minestom.common.pvp.features.knockback.KnockbackProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.CommandSender;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.entity.Player;

/**
 * Enhanced knockback command with profile support and configuration options
 */
public class KnockbackCommand extends Command {

    private final KnockbackHandler knockbackHandler;

    public KnockbackCommand() {
        super("kb", "knockback");

        this.knockbackHandler = KnockbackHandler.getInstance();

        setupCommands();
    }

    private void setupCommands() {
        // /kb profile <profile>
        var profileArg = ArgumentType.Enum("kb_profile", KnockbackProfile.class);
        addSyntax((sender, context) -> {
            KnockbackProfile profile = context.get(profileArg);
            knockbackHandler.setProfile(profile);

            broadcastMessage(Component.text()
                    .append(Component.text("Knockback Profile: ", NamedTextColor.GOLD))
                    .append(Component.text(profile.name(), NamedTextColor.YELLOW, TextDecoration.BOLD))
                    .append(Component.text(" - " + profile.getDescription(), NamedTextColor.GRAY))
                    .append(Component.newline())
                    .append(Component.text(String.format("Air: H:%.1fx V:%.1fx | Look: %.0f%% | Sync: %s",
                            profile.getAirHorizontalMultiplier(),
                            profile.getAirVerticalMultiplier(),
                            profile.getLookWeight() * 100,
                            profile.isKnockbackSyncSupported() ? "Yes" : "No"), NamedTextColor.AQUA))
                    .build());
        }, ArgumentType.Literal("profile"), profileArg);

        // /kb air <horizontal> <vertical> - Set custom air multipliers
        var horizontalArg = ArgumentType.Double("horizontal").between(0.0, 5.0);
        var verticalArg = ArgumentType.Double("vertical").between(0.0, 5.0);
        addSyntax((sender, context) -> {
            double horizontal = context.get(horizontalArg);
            double vertical = context.get(verticalArg);

            knockbackHandler.setCustomAirMultipliers(horizontal, vertical);

            broadcastMessage(Component.text()
                    .append(Component.text("Custom Air Multipliers: ", NamedTextColor.GOLD))
                    .append(Component.text(String.format("H:%.2fx V:%.2fx",
                            horizontal, vertical), NamedTextColor.AQUA, TextDecoration.BOLD))
                    .build());
        }, ArgumentType.Literal("air"), horizontalArg, verticalArg);

        // /kb air reset - Reset to profile defaults
        addSyntax((sender, context) -> {
            knockbackHandler.resetAirMultipliers();

            broadcastMessage(Component.text()
                    .append(Component.text("Air Multipliers ", NamedTextColor.GOLD))
                    .append(Component.text("RESET", NamedTextColor.YELLOW, TextDecoration.BOLD))
                    .append(Component.text(" to profile defaults", NamedTextColor.GRAY))
                    .build());
        }, ArgumentType.Literal("air"), ArgumentType.Literal("reset"));

        // /kb lookweight <weight> - Set custom look weight
        var weightArg = ArgumentType.Double("weight").between(0.0, 1.0);
        addSyntax((sender, context) -> {
            double weight = context.get(weightArg);
            knockbackHandler.setCustomLookWeight(weight);

            broadcastMessage(Component.text()
                    .append(Component.text("Look Weight: ", NamedTextColor.GOLD))
                    .append(Component.text(String.format("%.0f%%", weight * 100),
                            NamedTextColor.AQUA, TextDecoration.BOLD))
                    .append(Component.text(" (0% = position-based, 100% = look-based)", NamedTextColor.GRAY))
                    .build());
        }, ArgumentType.Literal("lookweight"), weightArg);

        // /kb lookweight reset
        addSyntax((sender, context) -> {
            knockbackHandler.resetLookWeight();

            broadcastMessage(Component.text()
                    .append(Component.text("Look Weight ", NamedTextColor.GOLD))
                    .append(Component.text("RESET", NamedTextColor.YELLOW, TextDecoration.BOLD))
                    .append(Component.text(" to profile default", NamedTextColor.GRAY))
                    .build());
        }, ArgumentType.Literal("lookweight"), ArgumentType.Literal("reset"));

        // /kb sync <on|off> - Toggle knockback sync
        addSyntax((sender, context) -> {
            boolean enable = context.get("sync_state").equals("on");

            if (!knockbackHandler.getCurrentProfile().isKnockbackSyncSupported() && enable) {
                sender.sendMessage(Component.text("Knockback sync is not supported for profile: " +
                        knockbackHandler.getCurrentProfile().name(), NamedTextColor.RED));
                return;
            }

            knockbackHandler.setKnockbackSyncEnabled(enable);

            broadcastMessage(Component.text()
                    .append(Component.text("Knockback Sync ", NamedTextColor.GOLD))
                    .append(Component.text(enable ? "ENABLED" : "DISABLED",
                            enable ? NamedTextColor.GREEN : NamedTextColor.RED, TextDecoration.BOLD))
                    .build());
        }, ArgumentType.Literal("sync"), ArgumentType.Word("sync_state").from("on", "off"));

        // /kb falling <on|off>
        addSyntax((sender, context) -> {
            boolean enable = context.get("falling_state").equals("on");
            knockbackHandler.setNoFallingKnockback(!enable); // Inverted logic

            String status = enable ? "ENABLED" : "DISABLED";
            NamedTextColor color = enable ? NamedTextColor.GREEN : NamedTextColor.RED;

            broadcastMessage(Component.text()
                    .append(Component.text("Falling Knockback ", NamedTextColor.GOLD))
                    .append(Component.text(status, color, TextDecoration.BOLD))
                    .append(Component.text(
                            enable ? " (Modern style - reduced KB when falling)" :
                                    " (1.8 style - always rising KB)", NamedTextColor.GRAY))
                    .build());
        }, ArgumentType.Literal("falling"), ArgumentType.Word("falling_state").from("on", "off"));

        // /kb legacy <on|off>
        addSyntax((sender, context) -> {
            boolean enable = context.get("legacy_state").equals("on");
            knockbackHandler.setLegacyMode(enable);

            broadcastMessage(Component.text()
                    .append(Component.text("Legacy Mode ", NamedTextColor.GOLD))
                    .append(Component.text(enable ? "ENABLED" : "DISABLED",
                            enable ? NamedTextColor.GREEN : NamedTextColor.RED, TextDecoration.BOLD))
                    .append(Component.text(enable ? " (1.8 combat)" : " (Modern combat)", NamedTextColor.GRAY))
                    .build());
        }, ArgumentType.Literal("legacy"), ArgumentType.Word("legacy_state").from("on", "off"));

        // /kb info [profile] - Show info about current or specific profile
        var infoProfileArg = ArgumentType.Enum("info_profile", KnockbackProfile.class);
        addSyntax((sender, context) -> {
            KnockbackProfile profile = context.get(infoProfileArg);
            sender.sendMessage(Component.text(profile.getDetailedInfo(), NamedTextColor.GRAY));
        }, ArgumentType.Literal("info"), infoProfileArg);

        // /kb info - Show current settings
        addSyntax((sender, context) -> {
            showInfo(sender);
        }, ArgumentType.Literal("info"));

        // /kb debug
        addSyntax((sender, context) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text("Only players can use debug!", NamedTextColor.RED));
                return;
            }
            knockbackHandler.sendDebugInfo(player);
        }, ArgumentType.Literal("debug"));

        // /kb list - List all profiles
        addSyntax((sender, context) -> {
            var listBuilder = Component.text()
                    .append(Component.text("═══ KNOCKBACK PROFILES ═══", NamedTextColor.GOLD, TextDecoration.BOLD))
                    .append(Component.newline());

            for (KnockbackProfile profile : KnockbackProfile.values()) {
                boolean isCurrent = profile == knockbackHandler.getCurrentProfile();

                listBuilder = listBuilder.append(Component.text(
                                isCurrent ? "► " : "  ",
                                isCurrent ? NamedTextColor.GREEN : NamedTextColor.DARK_GRAY))
                        .append(Component.text(profile.name(),
                                isCurrent ? NamedTextColor.YELLOW : NamedTextColor.WHITE))
                        .append(Component.text(" - " + profile.getSummary(), NamedTextColor.GRAY))
                        .append(Component.newline());
            }

            sender.sendMessage(listBuilder.build());
        }, ArgumentType.Literal("list"));

        // Default help
        setDefaultExecutor((sender, context) -> {
            showHelp(sender);
        });
    }

    private void showInfo(CommandSender sender) {
        var profile = knockbackHandler.getCurrentProfile();
        var settings = profile.getSettings();

        Component info = Component.text()
                .append(Component.text("═══ KNOCKBACK INFO ═══", NamedTextColor.GOLD, TextDecoration.BOLD))
                .append(Component.newline())
                .append(Component.text("Profile: ", NamedTextColor.YELLOW))
                .append(Component.text(profile.name(), NamedTextColor.WHITE))
                .append(Component.text(" - " + profile.getDescription(), NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("Features:", NamedTextColor.YELLOW))
                .append(Component.newline())
                .append(Component.text("  Falling KB: ", NamedTextColor.GRAY))
                .append(Component.text(!knockbackHandler.isNoFallingKnockback() ? "ON" : "OFF",
                        !knockbackHandler.isNoFallingKnockback() ? NamedTextColor.GREEN : NamedTextColor.RED))
                .append(Component.newline())
                .append(Component.text("  Legacy Mode: ", NamedTextColor.GRAY))
                .append(Component.text(knockbackHandler.isLegacyMode() ? "ON" : "OFF",
                        knockbackHandler.isLegacyMode() ? NamedTextColor.GREEN : NamedTextColor.RED))
                .append(Component.newline())
                .append(Component.text("  KB Sync: ", NamedTextColor.GRAY))
                .append(Component.text(knockbackHandler.isKnockbackSyncEnabled() ? "ON" : "OFF",
                        knockbackHandler.isKnockbackSyncEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED))
                .append(Component.newline())
                .append(Component.newline())
                .append(Component.text("Current Values:", NamedTextColor.AQUA))
                .append(Component.newline())
                .append(Component.text(String.format("  Air: H:%.2fx V:%.2fx",
                                knockbackHandler.getAirHorizontalMultiplier(),
                                knockbackHandler.getAirVerticalMultiplier()),
                        NamedTextColor.WHITE))
                .append(Component.newline())
                .append(Component.text(String.format("  Look Weight: %.0f%%",
                                knockbackHandler.getLookWeight() * 100),
                        NamedTextColor.WHITE))
                .append(Component.newline())
                .append(Component.text("Base Settings:", NamedTextColor.AQUA))
                .append(Component.newline())
                .append(Component.text(String.format("  H:%.3f V:%.3f Limit:%.3f",
                        settings.horizontal(), settings.vertical(), settings.verticalLimit()), NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text(String.format("  Sprint: +H:%.3f +V:%.3f",
                        settings.extraHorizontal(), settings.extraVertical()), NamedTextColor.GRAY))
                .build();

        sender.sendMessage(info);
    }

    private void showHelp(CommandSender sender) {
        Component help = Component.text()
                .append(Component.text("═══ KNOCKBACK COMMANDS ═══", NamedTextColor.GOLD, TextDecoration.BOLD))
                .append(Component.newline())
                .append(Component.text("/kb profile <profile>", NamedTextColor.YELLOW))
                .append(Component.text(" - Set knockback profile", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("/kb air <h> <v>", NamedTextColor.YELLOW))
                .append(Component.text(" - Set custom air multipliers", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("/kb lookweight <0-1>", NamedTextColor.YELLOW))
                .append(Component.text(" - Set knockback direction weight", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("/kb sync <on|off>", NamedTextColor.YELLOW))
                .append(Component.text(" - Toggle knockback sync", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("/kb falling <on|off>", NamedTextColor.YELLOW))
                .append(Component.text(" - Toggle falling knockback", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("/kb legacy <on|off>", NamedTextColor.YELLOW))
                .append(Component.text(" - Toggle legacy combat mode", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("/kb info [profile]", NamedTextColor.YELLOW))
                .append(Component.text(" - Show info about settings", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("/kb list", NamedTextColor.YELLOW))
                .append(Component.text(" - List all profiles", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("/kb debug", NamedTextColor.YELLOW))
                .append(Component.text(" - Show debug information", NamedTextColor.GRAY))
                .build();

        sender.sendMessage(help);
    }

    private void broadcastMessage(Component message) {
        for (Player player : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
            player.sendMessage(message);
        }
        MinecraftServer.LOGGER.info(message.toString());
    }
}