package com.example.gifchat;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Prints a local (client-only) line in chat.
 * Minecraft keeps renaming the chat accessor (gui.getChat() is gone in 26.3), so instead of
 * hard-coding a name we look the ChatComponent up at runtime.
 */
public final class ChatUtil {
    public static void say(Component c) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                Object chat = findChat(mc.gui);
                if (chat != null) {
                    Method m = findAdd(chat.getClass());
                    if (m != null) { m.invoke(chat, c); return; }
                }
            } catch (Throwable t) { GifChatMod.LOG.warn("chat (gui) path failed: {}", t.toString()); }
            try { // fallback: through the player object
                Object p = mc.player;
                if (p != null) for (Method m : p.getClass().getMethods()) {
                    Class<?>[] pt = m.getParameterTypes();
                    if (m.getName().equals("sendSystemMessage") && pt.length == 1 && pt[0].isAssignableFrom(Component.class)) { m.invoke(p, c); return; }
                    if (m.getName().equals("displayClientMessage") && pt.length == 2 && pt[0].isAssignableFrom(Component.class)) { m.invoke(p, c, false); return; }
                }
            } catch (Throwable t) { GifChatMod.LOG.warn("chat (player) path failed: {}", t.toString()); }
            GifChatMod.LOG.info("[chat] {}", c.getString());
        });
    }

    private static Object findChat(Object gui) throws Exception {
        for (Class<?> k = gui.getClass(); k != null; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods())
                if (m.getParameterCount() == 0 && m.getReturnType().getSimpleName().equals("ChatComponent")) {
                    m.setAccessible(true); return m.invoke(gui);
                }
            for (Field f : k.getDeclaredFields())
                if (f.getType().getSimpleName().equals("ChatComponent")) {
                    f.setAccessible(true); return f.get(gui);
                }
        }
        return null;
    }

    private static Method findAdd(Class<?> chatClass) {
        Method fallback = null;
        for (Method m : chatClass.getMethods()) {
            Class<?>[] pt = m.getParameterTypes();
            if (pt.length != 1 || !pt[0].isAssignableFrom(Component.class) || m.getReturnType() != void.class) continue;
            String n = m.getName();
            if (n.equals("addMessage") || n.equals("addClientSystemMessage")) return m;
            if (fallback == null) fallback = m;
        }
        return fallback;
    }
}
