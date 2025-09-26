package com.test.minestom.common.pvp.features.blocking;

import net.minestom.server.particle.Particle;
import net.minestom.server.item.Material;

public class BlockingPreferences {
    // Visual preferences for OTHER players blocking
    public boolean showShieldOnOthers = false;
    public boolean showParticlesOnOthers = false;
    public ParticleType particleType = ParticleType.CRIT;
    public int particleCount = 8;
    public static final double PARTICLE_RADIUS = 0.5;

    // Visual preferences for SELF when blocking
    public boolean showShieldOnSelf = false;
    public boolean showParticlesOnSelf = false;

    // Notification preferences
    public boolean showActionBarOnBlock = true;
    public boolean playSoundOnBlock = false;
    public boolean playAnvilSoundOnSuccessfulBlock = true;

    public enum ParticleType {
        CRIT("Critical Hit", Particle.CRIT, Material.IRON_SWORD),
        BLOCK("Block Crumble", Particle.BLOCK, Material.COBBLESTONE),
        ITEM("Slime", Particle.ITEM, Material.SLIME_BALL),
        RAIN("Rain", Particle.RAIN, Material.WATER_BUCKET),
        DUST("Dust", Particle.DUST, Material.REDSTONE);

        public final String displayName;
        public final Particle particle;
        public final Material icon;

        ParticleType(String displayName, Particle particle, Material icon) {
            this.displayName = displayName;
            this.particle = particle;
            this.icon = icon;
        }
    }
}