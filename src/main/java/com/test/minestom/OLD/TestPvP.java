package com.test.minestom.OLD;

import com.test.minestom.setup.TestPvPSetup;
import net.minestom.server.MinecraftServer;
import net.minestom.server.Auth;
import net.minestom.server.component.DataComponents;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.*;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.InstanceManager;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.block.Block;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.item.component.BlocksAttacks;
import net.minestom.server.utils.Unit;

import java.util.List;

public class TestPvP {

    public static void main(String[] args) {
        startServer();
    }

    private static void startServer() {

        // Initialize server with Velocity
        MinecraftServer minecraftServer = MinecraftServer.init(
                new Auth.Velocity("TkJ8OBuWtDYC")
        );

        // Create the instance
        InstanceManager instanceManager = MinecraftServer.getInstanceManager();
        InstanceContainer instanceContainer = instanceManager.createInstanceContainer();

        System.setProperty( "minestom.enforce-entity-interaction-range", "false");

        // Set the ChunkGenerator
        instanceContainer.setGenerator(unit -> unit.modifier().fillHeight(0, 40, Block.GRASS_BLOCK));
        instanceContainer.setChunkSupplier(LightingChunk::new);

        // Add an event callback to specify the spawning instance (and the spawn position)
        GlobalEventHandler globalEventHandler = MinecraftServer.getGlobalEventHandler();
        globalEventHandler.addListener(AsyncPlayerConfigurationEvent.class, event -> {
            final Player player = event.getPlayer();
            event.setSpawningInstance(instanceContainer);
            player.setRespawnPoint(new Pos(0, 42, 0));
            player.setGameMode(GameMode.SURVIVAL);

            // Give PvP items
            player.getInventory().addItemStack(ItemStack.of(Material.WOODEN_SWORD)
                    .with(DataComponents.BLOCKS_ATTACKS, new BlocksAttacks(0, 0,
                            List.of(new BlocksAttacks.DamageReduction(0, null, 0, 0)),
                            new BlocksAttacks.ItemDamageFunction(0, 0, 0),
                            null, null, null))
                    .with(DataComponents.UNBREAKABLE, Unit.INSTANCE));

            // Give full diamond armor (all unbreakable)
            player.getInventory().setItemStack(5, ItemStack.of(Material.DIAMOND_HELMET)
                    .with(DataComponents.UNBREAKABLE, Unit.INSTANCE));
            player.getInventory().setItemStack(6, ItemStack.of(Material.DIAMOND_CHESTPLATE)
                    .with(DataComponents.UNBREAKABLE, Unit.INSTANCE));
            player.getInventory().setItemStack(7, ItemStack.of(Material.DIAMOND_LEGGINGS)
                    .with(DataComponents.UNBREAKABLE, Unit.INSTANCE));
            player.getInventory().setItemStack(8, ItemStack.of(Material.DIAMOND_BOOTS)
                    .with(DataComponents.UNBREAKABLE, Unit.INSTANCE));
        });

        globalEventHandler.addListener(PlayerTickEvent.class, event -> {
            Player player = event.getPlayer();
            if (player.getFood() < 20) {
                player.setFood(20);
                player.setFoodSaturation(20);
            }
        });

        // Initialize the PvP system
        TestPvPSetup.initialize();

        // Optionally apply a specific preset
        TestPvPSetup.Presets.minemen();

        // Enable Velocity modern forwarding
        System.setProperty("minestom.velocity-support", "true");

        // Start the server on port 25566
        minecraftServer.start("0.0.0.0", 25566);
    }
}