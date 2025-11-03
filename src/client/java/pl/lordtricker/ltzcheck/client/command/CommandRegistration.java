package pl.lordtricker.ltzcheck.client.command;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.command.CommandRegistryAccess;
import pl.lordtricker.ltzcheck.client.config.ModSettings;
import pl.lordtricker.ltzcheck.client.tracking.PlayerTracker;
import pl.lordtricker.ltzcheck.client.util.ColorUtils;
import pl.lordtricker.ltzcheck.client.util.Messages;

public class CommandRegistration {

    public static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register(CommandRegistration::registerLtzCommand);
    }

    private static void registerLtzCommand(
            CommandDispatcher<FabricClientCommandSource> dispatcher,
            CommandRegistryAccess registryAccess
    ) {
        dispatcher.register(
                ClientCommandManager.literal("ltz")
                        .executes(ctx -> {
                            String msgKey = "mod.info";
                            String message = Messages.get(msgKey);
                            ctx.getSource().sendFeedback(ColorUtils.translateColorCodes(message));
                            return 1;
                        })
                        .then(ClientCommandManager.literal("pomoc")
                                .executes(ctx -> {
                                    String msgKey = "command.help";
                                    String helpMessage = Messages.get(msgKey);
                                    ctx.getSource().sendFeedback(ColorUtils.translateColorCodes(helpMessage));
                                    return 1;
                                })
                        )
                        .then(ClientCommandManager.literal("config")
                                .then(ClientCommandManager.literal("save")
                                        .executes(ctx -> {
                                            ModSettings.save();
                                            String msgKey = "command.config.save.success";
                                            String msg = Messages.get(msgKey);
                                            ctx.getSource().sendFeedback(ColorUtils.translateColorCodes(msg));
                                            return 1;
                                        })
                                )
                                .then(ClientCommandManager.literal("reload")
                                        .executes(ctx -> {
                                            ModSettings.load();
                                            String msgKey = "command.config.reload.success";
                                            String msg = Messages.get(msgKey);
                                            ctx.getSource().sendFeedback(ColorUtils.translateColorCodes(msg));
                                            return 1;
                                        })
                                )
                        )
                        .then(ClientCommandManager.literal("start")
                                .executes(ctx -> {
                                    PlayerTracker.start(ctx.getSource().getClient());
                                    return 1;
                                })
                        )
                        .then(ClientCommandManager.literal("stop")
                                .executes(ctx -> {
                                    PlayerTracker.stop(ctx.getSource().getClient());
                                    return 1;
                                })
                        )
                        .then(ClientCommandManager.literal("debug")
                                .then(ClientCommandManager.literal("toggle")
                                        .executes(ctx -> {
                                            PlayerTracker.toggleDebug(ctx.getSource().getClient());
                                            return 1;
                                        })
                                )
                        )
        );
    }
}
