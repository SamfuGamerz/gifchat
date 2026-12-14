package com.example.gifchat;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 *  /gif            -> opens the GIF browser (trending)
 *  /gif <words>    -> opens it with that search
 *  /gifurl         -> opens it in "paste link" mode   (/gifurl <link> sends directly after checking)
 *  /gifsend <url>  -> internal
 */
public final class GifCommands {
    private static GifScreen pending; // opened one tick later, because the chat screen closes itself after a command

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (pending != null) { GifScreen s = pending; pending = null; mc.gui.setScreen(s); }
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
            dispatcher.register(ClientCommands.literal("gif")
                .executes(c -> { pending = new GifScreen(null, false); return 1; })
                .then(ClientCommands.argument("query", StringArgumentType.greedyString()).executes(c -> {
                    pending = new GifScreen(StringArgumentType.getString(c, "query"), false); return 1; })));
            dispatcher.register(ClientCommands.literal("gifurl")
                .executes(c -> { pending = new GifScreen(null, true); return 1; })
                .then(ClientCommands.argument("url", StringArgumentType.greedyString()).executes(c -> {
                    String url = StringArgumentType.getString(c, "url");
                    GifSender.sendChecked(url, s -> Minecraft.getInstance().execute(() ->
                        Minecraft.getInstance().gui.getChat().addMessage(net.minecraft.network.chat.Component.literal("[GIF] " + s))), () -> {});
                    return 1; })));
            dispatcher.register(ClientCommands.literal("gifsend").then(
                ClientCommands.argument("url", StringArgumentType.greedyString()).executes(c -> {
                    GifSender.send(StringArgumentType.getString(c, "url").trim()); return 1; })));
        });
    }
}
