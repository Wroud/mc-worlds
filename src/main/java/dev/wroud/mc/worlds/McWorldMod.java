package dev.wroud.mc.worlds;

import dev.wroud.mc.worlds.manager.group.WorldGroups;
import dev.wroud.mc.worlds.manager.group.transition.GroupTransitions;
import dev.wroud.mc.worlds.network.GameRuleOriginsPayload;
import dev.wroud.mc.worlds.server.level.PerWorldGameRules;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.jspecify.annotations.Nullable;

import dev.wroud.mc.worlds.command.WorldsCommands;
import dev.wroud.mc.worlds.core.registries.WorldsRegistries;
import dev.wroud.mc.worlds.manager.WorldsManager;
import dev.wroud.mc.worlds.mixin.MinecraftServerAccessor;
import dev.wroud.mc.worlds.server.level.CustomServerLevel;

public class McWorldMod implements ModInitializer {

    public static final String MOD_ID = "mc-worlds";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static Map<MinecraftServer, McWorld> worlds = new HashMap<>();

    @Override
    public void onInitialize() {
        
        WorldsRegistries.bootstrap();
        WorldsGameRules.bootstrap();
        GroupTransitions.bootstrap();
        PayloadTypeRegistry.clientboundPlay().register(GameRuleOriginsPayload.TYPE, GameRuleOriginsPayload.CODEC);

        ServerLevelEvents.LOAD.register((serverInstance, world) -> {
            if (world.dimension() == Level.OVERWORLD && !worlds.containsKey(serverInstance)) {
                var mcWorld = new McWorld(serverInstance);
                worlds.put(serverInstance, mcWorld);
                mcWorld.manager().loadSavedWorlds();
            }
        });

        ServerLifecycleEvents.SERVER_STARTING.register(serverInstance -> PerWorldGameRules.allowClientsWithoutModRules());

        ServerLifecycleEvents.SERVER_STARTED.register(serverInstance -> getManager(serverInstance)
                .ifPresent(manager -> manager.getTemporaryStorage().clear()));

        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((serverInstance, resources, success) -> PerWorldGameRules.pruneAll(serverInstance));

        ServerLifecycleEvents.SERVER_STOPPED.register(serverInstance -> {
            var groups = WorldGroups.of(serverInstance);
            if (groups != null) {
                groups.removeTemporary();
            }
            worlds.remove(serverInstance);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var groups = WorldGroups.of(server);
            if (groups != null) {
                groups.tickInstances();
                groups.transitions().drain();
            }
            var toRemove = new ArrayList<ResourceKey<Level>>();

            for (var entry : ((MinecraftServerAccessor) server).getLevels().entrySet()) {
                var level = entry.getValue();
                if (level instanceof CustomServerLevel customLevel && customLevel.isStopped()) {
                    toRemove.add(entry.getKey());
                }
            }

            for (var dimensionKey : toRemove) {
                var level = ((MinecraftServerAccessor) server).getLevels().remove(dimensionKey);
                if (level instanceof CustomServerLevel customLevel) {
                    LOGGER.info("Saving chunks for level '{}'/{}", customLevel, customLevel.dimension().identifier());
                    customLevel.save(null, true, customLevel.isDeleteOnClose());

                    try {
                        customLevel.close();
                        ServerLevelEvents.UNLOAD.invoker().onLevelUnload(server, customLevel);
                    } catch (IOException e) {
                        LOGGER.error("Exception closing the level", e);
                    }
                }
            }
        });

        ServerLevelEvents.UNLOAD.register((server, level) -> {
            if (level instanceof CustomServerLevel) {
                worlds.get(server).manager().unloadWorld(level.dimension().identifier());
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, commandBuildContext, environment) -> {
            WorldsCommands.register(dispatcher, commandBuildContext);
        });
    }

    public static MinecraftServer getServer() {
        return worlds.keySet().stream().findFirst().orElse(null);
    }

    static @Nullable McWorld instance(MinecraftServer server) {
        return worlds.get(server);
    }

    public static Optional<WorldsManager> getManager(MinecraftServer server) {
        return Optional.ofNullable(worlds.get(server)).map(McWorld::manager);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}