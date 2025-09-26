package com.test.minestom.common.pvp.features.knockback;

import io.github.togar2.pvp.feature.knockback.KnockbackSettings;

/**
 * Knockback profiles with configurable settings.
 * Each profile defines base knockback values, air behavior, and sync support.
 */
public enum KnockbackProfile {

    VANILLA(new ProfileBuilder()
            .settings(KnockbackSettings.DEFAULT)
            .airMultipliers(1.0, 1.0)
            .lookWeight(0.5)
            .syncSupported(true)
            .description("Standard Minecraft knockback")
    ),

    HYPIXEL(new ProfileBuilder()
            .settings(0.35, 0.3707, 0.4, 0.8, 0.05)  // Lower vertical, lower extra
            .airMultipliers(0.6, 0.95)  // Much lower horizontal in air
            .lookWeight(0.5)  // Balanced between direction and look
            .syncSupported(true)
            .description("Hypixel-style knockback with combo potential")
    ),

    MINEMEN(new ProfileBuilder()
            .settings(0.5255, 0.355, 0.4, 0.34, 0.0)
            .airMultipliers(1.0, 0.8)
            .lookWeight(0.25)
            .syncSupported(true)
            .description("MinemenClub competitive knockback")
    ),

    COMBO(new ProfileBuilder()
            .settings(0.5, 0.3707, 0.4, 0.5, 0.101)
            .airMultipliers(1, 0.7)
            .lookWeight(0.7)
            .syncSupported(true)
            .description("Low KB for combo-heavy gameplay")
    ),

    SUMO(new ProfileBuilder()
            .settings(0.8, 0.1, 0.2, 1.0, 0.0)
            .airMultipliers(1.2, 0.3)
            .lookWeight(0.3)
            .syncSupported(false)
            .description("High horizontal knockback for sumo/bridge")
    ),

    GAPPLE(new ProfileBuilder()
            .settings(0.45, 0.4, 0.45, 0.5, 0.12)
            .airMultipliers(0.7, 1.2)
            .lookWeight(0.5)
            .syncSupported(true)
            .description("Optimized for Gapple/UHC fights")
    ),

    PRACTICE(new ProfileBuilder()
            .settings(0.4, 0.35, 0.4, 0.45, 0.08)
            .airMultipliers(0.5, 1.1)
            .lookWeight(0.55)
            .syncSupported(true)
            .description("Consistent practice server knockback")
    ),

    LUNAR(new ProfileBuilder()
            .settings(0.38, 0.33, 0.38, 0.42, 0.07)
            .airMultipliers(0.45, 1.1)
            .lookWeight(0.6)
            .syncSupported(true)
            .description("Lunar Network style knockback")
    ),

    REDUCED(new ProfileBuilder()
            .settings(0.25, 0.25, 0.3, 0.3, 0.05)
            .airMultipliers(0.3, 0.8)
            .lookWeight(0.5)
            .syncSupported(false)
            .description("Minimal knockback for tanky fights")
    ),

    HIGH(new ProfileBuilder()
            .settings(0.6, 0.5, 0.6, 0.7, 0.2)
            .airMultipliers(0.8, 1.3)
            .lookWeight(0.4)
            .syncSupported(false)
            .description("High knockback for minigames")
    ),

    // Knockback Sync optimized profiles
    SYNC_LOW_PING(new ProfileBuilder()
            .settings(0.4, 0.38, 0.42, 0.45, 0.1)
            .airMultipliers(0.6, 1.15)
            .lookWeight(0.5)
            .syncSupported(true)
            .description("Optimized for <50ms ping with sync")
    ),

    SYNC_HIGH_PING(new ProfileBuilder()
            .settings(0.42, 0.35, 0.4, 0.48, 0.08)
            .airMultipliers(0.7, 1.0)
            .lookWeight(0.45)
            .syncSupported(true)
            .description("Optimized for >100ms ping with sync")
    ),

    // Custom profiles
    CUSTOM_1(new ProfileBuilder()
            .settings(0.4, 0.4, 0.5, 0.5, 0.1)
            .airMultipliers(1.0, 1.0)
            .lookWeight(0.5)
            .syncSupported(true)
            .description("Custom profile 1 - Configurable")
    ),

    CUSTOM_2(new ProfileBuilder()
            .settings(0.4, 0.4, 0.5, 0.5, 0.1)
            .airMultipliers(1.0, 1.0)
            .lookWeight(0.5)
            .syncSupported(true)
            .description("Custom profile 2 - Configurable")
    ),

    CUSTOM_3(new ProfileBuilder()
            .settings(0.4, 0.4, 0.5, 0.5, 0.1)
            .airMultipliers(1.0, 1.0)
            .lookWeight(0.5)
            .syncSupported(true)
            .description("Custom profile 3 - Configurable")
    );

    // Profile properties
    private final KnockbackSettings settings;
    private final double airHorizontalMultiplier;
    private final double airVerticalMultiplier;
    private final double lookWeight;
    private final boolean knockbackSyncSupported;
    private final String description;

    /**
     * Internal constructor using builder
     */
    KnockbackProfile(ProfileBuilder builder) {
        this.settings = builder.settings;
        this.airHorizontalMultiplier = builder.airHorizontalMultiplier;
        this.airVerticalMultiplier = builder.airVerticalMultiplier;
        this.lookWeight = builder.lookWeight;
        this.knockbackSyncSupported = builder.knockbackSyncSupported;
        this.description = builder.description;
    }

    // Getters
    public KnockbackSettings getSettings() {
        return settings;
    }

    public double getAirHorizontalMultiplier() {
        return airHorizontalMultiplier;
    }

    public double getAirVerticalMultiplier() {
        return airVerticalMultiplier;
    }

    /**
     * Get the look weight for knockback direction calculation.
     * 0.0 = knockback is purely based on position (away from attacker)
     * 1.0 = knockback is purely based on attacker's look direction
     * 0.5 = equal mix of both vectors
     */
    public double getLookWeight() {
        return lookWeight;
    }

    /**
     * Check if this profile supports knockback sync for lag compensation
     */
    public boolean isKnockbackSyncSupported() {
        return knockbackSyncSupported;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Get a profile optimized for a specific ping range
     */
    public static KnockbackProfile getOptimalForPing(double ping) {
        if (ping < 50) {
            return SYNC_LOW_PING;
        } else if (ping > 100) {
            return SYNC_HIGH_PING;
        } else {
            return PRACTICE;
        }
    }

    /**
     * Get a brief summary of this profile's characteristics
     */
    public String getSummary() {
        return String.format("%s | Air: H:%.1fx V:%.1fx | Look: %.0f%% | Sync: %s",
                name(),
                airHorizontalMultiplier,
                airVerticalMultiplier,
                lookWeight * 100,
                knockbackSyncSupported ? "Yes" : "No"
        );
    }

    /**
     * Get detailed information about this profile
     */
    public String getDetailedInfo() {
        KnockbackSettings s = settings;
        return String.format(
                """
                Profile: %s
                Description: %s
                
                Base Settings:
                  Horizontal: %.2f
                  Vertical: %.2f
                  Vertical Limit: %.2f
                  Sprint Bonus H: %.2f
                  Sprint Bonus V: %.2f
                  
                Modifiers:
                  Air Horizontal: %.1fx
                  Air Vertical: %.1fx
                  Look Weight: %.0f%%
                  
                Features:
                  Knockback Sync: %s
                """,
                name(), description,
                s.horizontal(), s.vertical(), s.verticalLimit(),
                s.extraHorizontal(), s.extraVertical(),
                airHorizontalMultiplier, airVerticalMultiplier,
                lookWeight * 100,
                knockbackSyncSupported ? "Enabled" : "Disabled"
        );
    }

    /**
     * Builder class for cleaner enum construction
     */
    private static class ProfileBuilder {
        private KnockbackSettings settings = KnockbackSettings.DEFAULT;
        private double airHorizontalMultiplier = 1.0;
        private double airVerticalMultiplier = 1.0;
        private double lookWeight = 0.5;
        private boolean knockbackSyncSupported = true;
        private String description = "";

        /**
         * Set knockback settings using individual values
         */
        public ProfileBuilder settings(double horizontal, double vertical,
                                       double verticalLimit,
                                       double extraHorizontal, double extraVertical) {
            this.settings = KnockbackSettings.builder()
                    .horizontal(horizontal)
                    .vertical(vertical)
                    .verticalLimit(verticalLimit)
                    .extraHorizontal(extraHorizontal)
                    .extraVertical(extraVertical)
                    .build();
            return this;
        }

        /**
         * Set knockback settings using existing settings object
         */
        public ProfileBuilder settings(KnockbackSettings settings) {
            this.settings = settings;
            return this;
        }

        /**
         * Set air multipliers for horizontal and vertical knockback
         */
        public ProfileBuilder airMultipliers(double horizontal, double vertical) {
            this.airHorizontalMultiplier = horizontal;
            this.airVerticalMultiplier = vertical;
            return this;
        }

        /**
         * Set the look weight (0.0 = position-based, 1.0 = look-based)
         */
        public ProfileBuilder lookWeight(double weight) {
            this.lookWeight = Math.max(0.0, Math.min(1.0, weight));
            return this;
        }

        /**
         * Set whether knockback sync is supported
         */
        public ProfileBuilder syncSupported(boolean supported) {
            this.knockbackSyncSupported = supported;
            return this;
        }

        /**
         * Set the description
         */
        public ProfileBuilder description(String description) {
            this.description = description;
            return this;
        }
    }
}