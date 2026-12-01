package dev.chestquest;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.WorldSavePath;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ChestQuest implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("ChestQuest");
    static final Map<Storage.Key, Storage.Entry> entries = new LinkedHashMap<>();
    static final List<String> recent = new ArrayList<>();
    static final List<String> favorites = new ArrayList<>();
    static Storage.Options options = Storage.Options.defaults();
    static String notice = "";
    static String profile;
    static boolean ready;
    static boolean readOnly;
    static long revision;
    static Storage.Key waypoint;
    static KeyBinding clearKey;
    private static final Capture CAPTURE = new Capture();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "ChestQuest storage");
        thread.setDaemon(true);
        return thread;
    });
    private static Path directory;
    private static KeyBinding searchKey;
    private static long due;
    private static boolean resetQueued;
    private static long generation;
    private static net.minecraft.client.world.ClientWorld activeWorld;
    private static Iterator<Storage.Entry> validation;
    private static long retryAt;

    @Override
    public void onInitializeClient() {
        directory = FabricLoader.getInstance().getConfigDir().resolve("chestquest");
        searchKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chestquest.search",
            InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.chestquest"));
        clearKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chestquest.clear",
            InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.chestquest"));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> connect(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> disconnect(client));
        ClientTickEvents.END_CLIENT_TICK.register(ChestQuest::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            flush(client);
            IO.shutdown();
            try {
                if (!IO.awaitTermination(5, TimeUnit.SECONDS)) LOG.warn("Timed out saving ChestQuest profiles");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> CAPTURE.screenOpened(screen));
        WorldRenderEvents.AFTER_ENTITIES.register(Waypoint::world);
        HudRenderCallback.EVENT.register((context, tickCounter) -> Waypoint.hud(context));
    }

    private static void connect(MinecraftClient client) {
        disconnect(client);
        if (client.getServer() != null) {
            Path save = client.getServer().getSavePath(WorldSavePath.ROOT).normalize();
            profile = "world:" + save.toAbsolutePath();
        } else if (client.getCurrentServerEntry() != null) {
            String address = client.getCurrentServerEntry().address;
            if (ServerAddress.isValid(address)) {
                ServerAddress server = ServerAddress.parse(address);
                profile = Storage.serverIdentity(server.getAddress(), server.getPort());
            }
        }
        if (profile == null) {
            notice = "ChestQuest could not identify this connection.";
            return;
        }
        String id = profile;
        long token = generation;
        IO.execute(() -> {
            Storage.Loaded loaded = Storage.load(path(id), id);
            client.execute(() -> {
                if (generation != token) return;
                options = loaded.document().options();
                for (var entry : loaded.document().entries()) entries.put(entry.key(), entry);
                recent.addAll(loaded.document().recent());
                favorites.addAll(loaded.document().favorites());
                notice = loaded.notice();
                readOnly = loaded.readOnly();
                ready = true;
                revision++;
            });
        });
    }

    private static void disconnect(MinecraftClient client) {
        flush(client);
        generation++;
        CAPTURE.reset();
        profile = null;
        ready = false;
        readOnly = false;
        activeWorld = null;
        validation = null;
        waypoint = null;
        notice = "";
        due = 0;
        retryAt = 0;
        resetQueued = false;
        entries.clear();
        recent.clear();
        favorites.clear();
        options = Storage.Options.defaults();
        revision++;
    }

    static boolean enabled() { return ready && !readOnly && options.enabled(); }

    private static void tick(MinecraftClient client) {
        if (activeWorld != client.world) {
            CAPTURE.reset();
            activeWorld = client.world;
            validation = null;
        }
        CAPTURE.tick(client);
        if (enabled() && client.world != null) validateObservedBlocks(client);
        if (due != 0 && System.nanoTime() >= Math.max(due, retryAt)) flush(client);
        while (clearKey.wasPressed()) waypoint = null;
        while (searchKey.wasPressed()) {
            if (client.player != null && client.currentScreen == null) client.setScreen(new QuestScreen());
        }
    }

    private static void validateObservedBlocks(MinecraftClient client) {
        if (validation == null || !validation.hasNext()) validation = entries.values().iterator();
        for (int i = 0; i < 24 && validation.hasNext(); i++) {
            Storage.Entry entry = validation.next();
            Storage.Key key = entry.key();
            if (!entry.valid() || !key.dimension().equals(Capture.dimension(client.world))) continue;
            BlockPos first = BlockPos.fromLong(key.first());
            if (!Capture.loaded(client.world, first) ||
                key.second() != null && !Capture.loaded(client.world, BlockPos.fromLong(key.second()))) continue;
            Capture.Target target = Capture.identify(client.world, first);
            if (target == null || !target.key().equals(key) || !entry.type().equals(target.kind().name()) ||
                !entry.confidence().endsWith("/" + target.block())) {
                entries.put(key, entry.invalidate());
                if (key.equals(waypoint)) waypoint = null;
                dirty();
            }
        }
    }

    public static void interacted(BlockPos pos) { CAPTURE.interact(MinecraftClient.getInstance(), pos); }
    public static void unrelatedInteraction() { CAPTURE.unrelated(); }
    public static void clicked(int syncId) { CAPTURE.clicked(MinecraftClient.getInstance(), syncId); }
    public static void synchronizedSlots(ScreenHandler handler, int slot, int fullSize) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.isOnThread()) CAPTURE.synchronizedSlots(client, handler, slot, fullSize);
    }

    static boolean observe(Capture.Target target, String title, Map<String, Integer> counts, String confidence) {
        Storage.Key key = target.key();
        Storage.Entry old = entries.get(key);
        if (old != null && counts.equals(old.items()) && confidence.equals("client_observed_action")) return false;
        entries.entrySet().removeIf(e -> !e.getKey().equals(key) && e.getKey().overlaps(key));
        if (entries.size() >= Storage.MAX_RECORDS && old == null) {
            notice = "Profile is full. Forget a container to make space.";
            validation = null;
            return false;
        }
        entries.put(key, new Storage.Entry(key, target.kind().name(), clean(title, 128),
            old == null ? "" : old.label(), System.currentTimeMillis(), counts, true, confidence + "/" + target.block()));
        validation = null;
        dirty();
        return true;
    }

    static void forget(Storage.Key key) {
        entries.remove(key);
        validation = null;
        if (key.equals(waypoint)) waypoint = null;
        dirty();
    }

    static void resetProfile() {
        if (!ready) return;
        CAPTURE.reset();
        entries.clear();
        recent.clear();
        favorites.clear();
        waypoint = null;
        validation = null;
        notice = "";
        readOnly = false;
        resetQueued = true;
        dirty();
        flush(MinecraftClient.getInstance());
    }

    static void apply(Storage.Options value) {
        options = value;
        while (recent.size() > options.recentLimit()) recent.removeLast();
        if (!options.enabled()) {
            CAPTURE.reset();
            waypoint = null;
        }
        dirty();
    }

    static void remember(String query) {
        if (!enabled() || query.isBlank()) return;
        recent.removeIf(value -> value.equalsIgnoreCase(query));
        recent.addFirst(query);
        while (recent.size() > options.recentLimit()) recent.removeLast();
        dirty();
    }

    static void favorite(String query) {
        if (!enabled() || query.isBlank()) return;
        if (!favorites.removeIf(value -> value.equalsIgnoreCase(query))) {
            if (favorites.size() == 50) favorites.removeLast();
            favorites.addFirst(query);
        }
        dirty();
    }

    static String clean(String value, int limit) {
        String clean = value.codePoints().filter(cp -> !Character.isISOControl(cp))
            .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
        int end = Math.min(limit, clean.length());
        if (end > 0 && Character.isHighSurrogate(clean.charAt(end - 1))) end--;
        return clean.substring(0, end).strip();
    }

    static void dirty() {
        revision++;
        if (!ready || readOnly) return;
        if (due == 0) due = System.nanoTime() + 1_000_000_000L;
    }

    private static Path path(String id) { return directory.resolve(Storage.fileName(id)); }

    private static void flush(MinecraftClient client) {
        if (due == 0 || !ready || readOnly) return;
        String id = profile;
        long token = generation;
        boolean reset = resetQueued;
        resetQueued = false;
        Storage.Document snapshot = new Storage.Document(1, id, options, List.copyOf(entries.values()),
            List.copyOf(recent), List.copyOf(favorites));
        due = 0;
        IO.execute(() -> {
            try {
                Storage.save(path(id), snapshot, reset);
            } catch (IOException e) {
                LOG.error("Could not save ChestQuest profile {}", Storage.fileName(id), e);
                client.execute(() -> {
                    if (token != generation || IO.isShutdown()) return;
                    notice = "Could not save ChestQuest profile. Check available space and file permissions.";
                    resetQueued |= reset;
                    retryAt = System.nanoTime() + 10_000_000_000L;
                    dirty();
                });
            }
        });
    }

    static String localizedItem(String id) {
        return Registries.ITEM.getOrEmpty(Identifier.of(id)).map(item -> item.getName().getString()).orElse(id);
    }
    static Vec3d center(Storage.Key key) {
        Vec3d first = BlockPos.fromLong(key.first()).toCenterPos();
        return key.second() == null ? first : first.lerp(BlockPos.fromLong(key.second()).toCenterPos(), 0.5);
    }
    static String xyz(Storage.Key key) {
        BlockPos p = BlockPos.fromLong(key.first());
        return p.getX() + ", " + p.getY() + ", " + p.getZ();
    }
    static String age(long seen) {
        long minutes = Math.max(0, System.currentTimeMillis() - seen) / 60_000;
        if (minutes == 0) return "<1 min ago";
        if (minutes < 60) return minutes + " min ago";
        if (minutes < 1440) return minutes / 60 + " h ago";
        return minutes / 1440 + " d ago";
    }
}
