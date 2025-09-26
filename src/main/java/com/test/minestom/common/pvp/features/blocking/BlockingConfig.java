package com.test.minestom.common.pvp.features.blocking;

/**
 * BlockingConfig - Configuration for the blocking system
 * Controls damage and knockback reduction for blocking players
 */
public class BlockingConfig {
    private boolean enabled = true;
    private double damageReduction = 0.5; // 50% damage reduction when blocking

    // Separate horizontal and vertical knockback control
    private double knockbackHorizontalMultiplier = 0.4; // 40% of normal horizontal knockback (60% reduction)
    private double knockbackVerticalMultiplier = 0.4;   // 40% of normal vertical knockback (60% reduction)

    // Visual/audio feedback
    private boolean showDamageMessages = true;
    private boolean showBlockEffects = true;

    public BlockingConfig() {}

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public double getDamageReduction() {
        return damageReduction;
    }

    public void setDamageReduction(double damageReduction) {
        this.damageReduction = Math.max(0, Math.min(1, damageReduction));
    }

    public double getKnockbackHorizontalMultiplier() {
        return knockbackHorizontalMultiplier;
    }

    public void setKnockbackHorizontalMultiplier(double multiplier) {
        this.knockbackHorizontalMultiplier = Math.max(0, Math.min(1, multiplier));
    }

    public double getKnockbackVerticalMultiplier() {
        return knockbackVerticalMultiplier;
    }

    public void setKnockbackVerticalMultiplier(double multiplier) {
        this.knockbackVerticalMultiplier = Math.max(0, Math.min(1, multiplier));
    }

    public boolean isShowDamageMessages() {
        return showDamageMessages;
    }

    public void setShowDamageMessages(boolean show) {
        this.showDamageMessages = show;
    }

    public boolean isShowBlockEffects() {
        return showBlockEffects;
    }

    public void setShowBlockEffects(boolean show) {
        this.showBlockEffects = show;
    }

    // Builder pattern
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final BlockingConfig config = new BlockingConfig();

        public Builder enabled(boolean enabled) {
            config.enabled = enabled;
            return this;
        }

        public Builder damageReduction(double reduction) {
            config.setDamageReduction(reduction);
            return this;
        }

        public Builder knockbackHorizontalMultiplier(double multiplier) {
            config.setKnockbackHorizontalMultiplier(multiplier);
            return this;
        }

        public Builder knockbackVerticalMultiplier(double multiplier) {
            config.setKnockbackVerticalMultiplier(multiplier);
            return this;
        }

        public Builder showDamageMessages(boolean show) {
            config.showDamageMessages = show;
            return this;
        }

        public Builder showBlockEffects(boolean show) {
            config.showBlockEffects = show;
            return this;
        }

        public BlockingConfig build() {
            return config;
        }
    }

    @Override
    public String toString() {
        return String.format(
                "BlockingConfig{enabled=%s, dmgReduce=%.0f%%, hKbReduce=%.0f%%, vKbReduce=%.0f%%}",
                enabled,
                damageReduction * 100,
                (1.0 - knockbackHorizontalMultiplier) * 100,
                (1.0 - knockbackVerticalMultiplier) * 100
        );
    }
}