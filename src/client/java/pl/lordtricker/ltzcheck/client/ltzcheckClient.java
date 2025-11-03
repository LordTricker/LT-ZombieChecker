package pl.lordtricker.ltzcheck.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import pl.lordtricker.ltzcheck.client.command.CommandRegistration;
import pl.lordtricker.ltzcheck.client.config.ModSettings;
import pl.lordtricker.ltzcheck.client.util.ColorUtils;
import pl.lordtricker.ltzcheck.client.util.Messages;
import pl.lordtricker.ltzcheck.client.tracking.PlayerTracker;
import pl.lordtricker.ltzcheck.client.ui.HudOverlay;

public class ltzcheckClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ModSettings.load();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (client.player != null) {
                String welcomeMsg = Messages.get("player.join");
                client.player.sendMessage(ColorUtils.translateColorCodes(welcomeMsg), false);
            }
        });

        // Commands
        CommandRegistration.registerCommands();

        // Tracking hooks: tick + chat
        ClientTickEvents.END_CLIENT_TICK.register(client -> PlayerTracker.onClientTick(client));
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) -> {
            PlayerTracker.onChatMessage(MinecraftClient.getInstance(), message, sender != null ? sender.getId() : null);
        });

        // GAME messages (system/serwerowe) -> też parsujemy
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            PlayerTracker.onChatMessage(MinecraftClient.getInstance(), message, null);
        });

        // HUD overlay
        HudOverlay.register();
    }
}
