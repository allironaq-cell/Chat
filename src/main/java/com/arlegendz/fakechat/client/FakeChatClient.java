package com.arlegendz.fakechat.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.command.CommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class FakeChatClient implements ClientModInitializer {
    public static KeyBinding toggleKey;
    private static boolean enabled = true;

    public static boolean isEnabled() {
        return enabled;
    }

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.fakechat.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                KeyBinding.Category.create(Identifier.of("fakechat", "general"))));

        FakeChatHudBoot.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) {
                enabled = !enabled;
                if (client.player != null) {
                    client.player.sendMessage(
                            Text.literal("FakeChat: " + (enabled ? "ON" : "OFF"))
                                    .formatted(enabled ? Formatting.GREEN : Formatting.RED),
                            true);
                }
            }
        });

        // /fc <name|public> <message>
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("fc")
                        .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    List<String> names = new ArrayList<>();
                                    names.add("public");
                                    var handler = MinecraftClient.getInstance().getNetworkHandler();
                                    if (handler != null) {
                                        for (PlayerListEntry e : handler.getPlayerList()) {
                                            names.add(e.getProfile().name());
                                        }
                                    }
                                    return CommandSource.suggestMatching(names, builder);
                                })
                                .then(ClientCommandManager.argument("msg", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            MinecraftClient mc = MinecraftClient.getInstance();
                                            if (!enabled) {
                                                mc.inGameHud.getChatHud().addMessage(
                                                        Text.literal("FakeChat is OFF (press K to turn on)")
                                                                .formatted(Formatting.RED));
                                                return 0;
                                            }
                                            String name = StringArgumentType.getString(ctx, "name");
                                            String msg = StringArgumentType.getString(ctx, "msg");

                                            if (name.equalsIgnoreCase("public")) {
                                                // real chat message, sent as YOU to public chat
                                                if (mc.player != null && mc.player.networkHandler != null) {
                                                    mc.player.networkHandler.sendChatMessage(msg);
                                                }
                                            } else {
                                                // local-only fake message under any name
                                                mc.inGameHud.getChatHud().addMessage(
                                                        Text.literal("<" + name + "> " + msg));
                                            }
                                            return 1;
                                        })))));
    }
}
