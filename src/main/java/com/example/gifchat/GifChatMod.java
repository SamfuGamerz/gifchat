package com.example.gifchat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.*;

public class GifChatMod implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("gifchat");

    @Override
    public void onInitializeClient() {
        GifConfig.load();
        GifCommands.register();
        GifHud.register();

        // Incoming chat: if it is "[gif:url]" from an allowed host -> hide the raw text, show the GIF.
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, ts) -> {
            var url = GifMessage.parse(message.getString());
            if (url.isEmpty()) return true;
            String name = sender != null ? sender.name() : "?";
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                GifHud.show(url.get(), name);
                mc.gui.getChat().addMessage(Component.literal("<" + name + "> sent a GIF"));
            });
            return false;
        });
    }
}
