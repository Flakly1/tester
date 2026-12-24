package mbadvisor;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Reads what is already on your screen (boss bars, tab header, XP bar). Read only. */
final class Probe {
    static void read(Minecraft client, Consumer<String> out) {
        if (client.player == null) return;
        out.accept("XP level " + client.player.experienceLevel + " progress " + client.player.experienceProgress);
        walk(client.gui, 0, out);
    }

    // Finds the boss bar and tab list objects by class name, so a moved field can't crash the game.
    private static void walk(Object owner, int depth, Consumer<String> out) {
        for (Object value : values(owner)) {
            String type = value.getClass().getSimpleName();
            if (type.equals("BossHealthOverlay")) {
                for (Object inner : values(value)) {
                    if (!(inner instanceof Map<?, ?> bars)) continue;
                    for (Object bar : bars.values()) {
                        if (bar instanceof net.minecraft.world.BossEvent event) out.accept("BOSSBAR " + event.getName().getString());
                    }
                }
            } else if (type.equals("PlayerTabOverlay")) {
                for (Object inner : values(value)) {
                    if (inner instanceof Component text) out.accept("TAB " + text.getString());
                }
            } else if (type.equals("Hud") && depth == 0) {
                walk(value, 1, out);
            }
        }
    }

    private static List<Object> values(Object owner) {
        List<Object> list = new ArrayList<>();
        for (Field field : owner.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            try {
                field.setAccessible(true);
                Object value = field.get(owner);
                if (value != null) list.add(value);
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
        }
        return list;
    }

    /** Server font icons are invisible characters, so write them as codes. */
    static String visible(String line) {
        StringBuilder out = new StringBuilder();
        line.codePoints().forEach(c -> {
            if (c >= 32 && c < 127) out.appendCodePoint(c);
            else out.append(String.format("{%X}", c));
        });
        return out.toString();
    }
}
