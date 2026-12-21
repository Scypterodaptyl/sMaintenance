package com.scypter.smaintenance.paper.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.command.CommandSender;

import java.lang.reflect.Method;

final class NativeText {
    private static final String ROOT = String.join(".", "net", "kyori", "adventure", "text") + ".";

    private final Object serializer;
    private final Method deserialize;
    private final Method send;

    private NativeText(Object serializer, Method deserialize, Method send) {
        this.serializer = serializer;
        this.deserialize = deserialize;
        this.send = send;
    }

    static NativeText find() {
        try {
            Class<?> gson = Class.forName(ROOT + "serializer.gson.GsonComponentSerializer");
            Class<?> base = Class.forName(ROOT + "serializer.ComponentSerializer");
            Method send = CommandSender.class.getMethod("sendMessage", Class.forName(ROOT + "Component"));
            return new NativeText(gson.getMethod("gson").invoke(null), base.getMethod("deserialize", Object.class), send);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    boolean send(CommandSender to, Component c) {
        try {
            send.invoke(to, deserialize.invoke(serializer, GsonComponentSerializer.gson().serialize(c)));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
    }
}
