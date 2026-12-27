package net.neoforged.neoforge.server;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;

/** Keeps the running server, as NeoForge's class of the same name does. */
public final class ServerLifecycleHooks {
    
    private static volatile MinecraftServer currentServer;
    
    private ServerLifecycleHooks() {}
    
    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> currentServer = server);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> currentServer = null);
    }
    
    @Nullable
    public static MinecraftServer getCurrentServer() {
        return currentServer;
    }
}
