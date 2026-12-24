package mbadvisor;

import com.google.gson.Gson;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/** Display only: this mod never clicks, types, moves or sends anything to the server. */
public class Mod implements ClientModInitializer {
    private final Gson gson = new Gson();
    private final Path dir = FabricLoader.getInstance().getConfigDir();
    private final Path file = dir.resolve("mbadvisor.json");
    private final Path recording = dir.resolve("mbadvisor-record.txt");
    private Advice a = new Advice();
    private boolean record = false;
    private int ticks = 0;
    private final Set<String> seen = new HashSet<>();

    @Override
    public void onInitializeClient() {
        load();

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("mbadvisor", "panel"), graphics -> {
            if (a.hidden) return;
            var font = Minecraft.getInstance().font;
            int y = 6;
            for (String line : a.lines(System.currentTimeMillis())) {
                graphics.text(font, line, 6, y, line.startsWith("!") ? 0xFFFFAA55 : 0xFFFFFFFF);
                y += 10;
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (record && ++ticks % 20 == 0) Probe.read(client, this::write);
        });

        // Recording: action bar text and menus you open yourself. Chat is not recorded.
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (record && overlay) write("ACTIONBAR " + message.getString());
        });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof AbstractContainerScreen<?> menu)) return;
            ScreenEvents.remove(screen).register(s -> {
                if (!record) return;
                write("MENU " + s.getTitle().getString());
                for (Slot slot : menu.getMenu().slots) {
                    ItemStack item = slot.getItem();
                    if (item.isEmpty()) continue;
                    StringBuilder line = new StringBuilder("  " + item.getHoverName().getString());
                    var lore = item.get(DataComponents.LORE);
                    if (lore != null) for (Component c : lore.lines()) line.append(" | ").append(c.getString());
                    write(line.toString());
                }
            });
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(literal("mb")
            .then(word("rank", v -> a.rank = letter(v)))
            .then(word("mine", v -> a.mine = letter(v)))
            .then(word("shards", v -> a.shards = Advice.parse(v)))
            .then(word("gems", v -> a.gems = Advice.parse(v)))
            .then(word("prestige", v -> a.prestige = Math.max(0, Integer.parseInt(v.trim()))))
            .then(word("weight", v -> a.weightLimit = Math.max(0, Integer.parseInt(v.trim()))))
            .then(word("enchant", v -> {
                String n = v.trim().toLowerCase(Locale.ROOT);
                if (!Advice.WEIGHT.containsKey(n)) throw new IllegalArgumentException();
                if (!a.equipped.remove(n)) a.equipped.add(n);
            }))
            .then(literal("boost").then(argument("minutes", IntegerArgumentType.integer(0, 100000))
                .then(argument("name", StringArgumentType.greedyString()).executes(c -> {
                    int minutes = IntegerArgumentType.getInteger(c, "minutes");
                    String name = StringArgumentType.getString(c, "name");
                    if (minutes == 0) a.boosts.remove(name);
                    else a.boosts.put(name, System.currentTimeMillis() + minutes * 60_000L);
                    save();
                    return 1;
                }))))
            .then(literal("hide").executes(c -> { a.hidden = !a.hidden; save(); return 1; }))
            .then(literal("record").executes(c -> {
                record = !record;
                seen.clear();
                say(c.getSource(), record ? "Recording screen text and menus" : "Saved to " + recording);
                return 1;
            }))));
    }

    private com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> word(String name, Consumer<String> set) {
        return literal(name).then(argument("value", StringArgumentType.greedyString()).executes(c -> {
            try {
                set.accept(StringArgumentType.getString(c, "value"));
                save();
                say(c.getSource(), "Updated " + name);
            } catch (IllegalArgumentException e) {
                c.getSource().sendError(Component.literal("Didn't understand that " + name));
            }
            return 1;
        }));
    }

    private static String letter(String v) {
        String s = v.trim().toUpperCase(Locale.ROOT);
        if (!s.matches("[A-Z]")) throw new IllegalArgumentException();
        return s;
    }

    private static void say(FabricClientCommandSource source, String text) {
        source.sendFeedback(Component.literal(text));
    }

    private void write(String line) {
        line = Probe.visible(line);
        if (seen.size() >= 3000 || !seen.add(line)) return;
        try {
            Files.writeString(recording, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) { }
    }

    private void load() {
        try {
            if (Files.exists(file)) {
                Advice read = gson.fromJson(Files.readString(file), Advice.class);
                if (read != null) a = read;
            }
        } catch (IOException | RuntimeException ignored) { }
    }

    private void save() {
        try {
            Files.writeString(file, gson.toJson(a));
        } catch (IOException ignored) { }
    }
}
