package dev.chestquest;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.*;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

final class Capture {
    static final long TIMEOUT_NANOS = 1_500_000_000L;
    enum Kind {
        CHEST("container.chest"), DOUBLE_CHEST("container.chestDouble"),
        TRAPPED_CHEST("container.chest"), DOUBLE_TRAPPED_CHEST("container.chestDouble"),
        BARREL("container.barrel"), SHULKER_BOX("container.shulkerBox");

        final String title;
        Kind(String title) { this.title = title; }
        int slots() { return this == DOUBLE_CHEST || this == DOUBLE_TRAPPED_CHEST ? 54 : 27; }
        boolean matches(ScreenHandler handler) {
            if (this == SHULKER_BOX) return handler.getClass() == ShulkerBoxScreenHandler.class;
            return handler.getClass() == GenericContainerScreenHandler.class &&
                ((GenericContainerScreenHandler) handler).getRows() * 9 == slots();
        }
    }

    record Target(Storage.Key key, Kind kind, String block) {}
    private record Pending(ClientWorld world, Target target, long started, boolean ambiguous) {}
    private record Open(ClientWorld world, Target target, ScreenHandler handler, String title) {}
    private Pending pending;
    private Open open;
    private ScreenHandler expected;
    private boolean locallyChanged;

    static String dimension(ClientWorld world) { return world.getRegistryKey().getValue().toString(); }
    static boolean loaded(ClientWorld world, BlockPos pos) {
        return world.isInBuildLimit(pos) && world.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4);
    }
    static boolean expired(long started, long now) { return now - started > TIMEOUT_NANOS; }

    static Target identify(ClientWorld world, BlockPos pos) {
        if (!loaded(world, pos)) return null;
        BlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        long first = pos.asLong();
        String dim = dimension(world);
        Storage.Key key = new Storage.Key(dim, first, null);
        String blockId = Registries.BLOCK.getId(block).toString();
        if (block == Blocks.BARREL) return new Target(key, Kind.BARREL, blockId);
        if (block instanceof ShulkerBoxBlock && blockId.startsWith("minecraft:")) {
            return new Target(key, Kind.SHULKER_BOX, blockId);
        }
        if (block != Blocks.CHEST && block != Blocks.TRAPPED_CHEST) return null;
        boolean trapped = block == Blocks.TRAPPED_CHEST;
        ChestType type = state.get(ChestBlock.CHEST_TYPE);
        if (type == ChestType.SINGLE) return new Target(key, trapped ? Kind.TRAPPED_CHEST : Kind.CHEST, blockId);
        BlockPos other = pos.offset(ChestBlock.getFacing(state));
        if (!loaded(world, other)) return null;
        BlockState paired = world.getBlockState(other);
        ChestType opposite = type == ChestType.LEFT ? ChestType.RIGHT : ChestType.LEFT;
        if (!paired.isOf(block) || paired.get(ChestBlock.CHEST_TYPE) != opposite ||
            !other.offset(ChestBlock.getFacing(paired)).equals(pos) ||
            paired.get(ChestBlock.FACING) != state.get(ChestBlock.FACING)) return null;
        return new Target(Storage.Key.paired(dim, first, other.asLong()),
            trapped ? Kind.DOUBLE_TRAPPED_CHEST : Kind.DOUBLE_CHEST, blockId);
    }

    void interact(MinecraftClient client, BlockPos pos) {
        if (!ChestQuest.enabled() || client.world == null || client.currentScreen != null ||
            client.player == null || client.player.shouldCancelInteraction() &&
            (!client.player.getMainHandStack().isEmpty() || !client.player.getOffHandStack().isEmpty())) {
            unrelated();
            return;
        }
        Target target = identify(client.world, pos);
        long now = System.nanoTime();
        boolean competing = pending != null && pending.world == client.world && !expired(pending.started, now) &&
            (pending.ambiguous || !pending.target.equals(target));
        expected = null;
        pending = target == null && !competing ? null : new Pending(client.world, target, now, competing);
    }

    void unrelated() { pending = null; expected = null; }
    void reset() { unrelated(); open = null; locallyChanged = false; }

    void screenOpened(Screen screen) {
        if (pending == null) return;
        if (pending.ambiguous || !(screen instanceof HandledScreen<?> handled) ||
            expected != null && expected != handled.getScreenHandler() ||
            !pending.target.kind.matches(handled.getScreenHandler())) {
            unrelated();
            return;
        }
        expected = handled.getScreenHandler();
    }

    void tick(MinecraftClient client) {
        if (pending != null && (pending.world != client.world || expired(pending.started, System.nanoTime()) ||
            client.currentScreen != null && !(client.currentScreen instanceof HandledScreen<?>))) unrelated();
        if (open != null && !active(client, open)) open = null;
    }

    void synchronizedSlots(MinecraftClient client, ScreenHandler handler, int slot, int fullSize) {
        if (!ChestQuest.enabled() || client.player == null || handler.syncId == 0 ||
            client.player.currentScreenHandler != handler) return;
        if (fullSize >= 0 && (open == null || open.handler != handler)) {
            Pending candidate = pending;
            boolean expectedHandler = handler == expected;
            unrelated();
            open = null;
            locallyChanged = false;
            if (!expectedHandler || candidate == null || candidate.ambiguous || candidate.world != client.world ||
                expired(candidate.started, System.nanoTime()) || !candidate.target.kind.matches(handler) ||
                fullSize != handler.slots.size() || fullSize != candidate.target.kind.slots() + 36 ||
                !(client.currentScreen instanceof HandledScreen<?> screen) || screen.getScreenHandler() != handler) return;
            // Remote servers can create arbitrary menus. Require the vanilla translatable title in addition to
            // position, shape and handler type. Custom-named remote menus are intentionally rejected.
            Text title = screen.getTitle();
            if (!client.isInSingleplayer() &&
                (!(title.getContent() instanceof net.minecraft.text.TranslatableTextContent translated) ||
                 !translated.getKey().equals(candidate.target.kind.title))) return;
            open = new Open(candidate.world, candidate.target, handler, title.getString());
        }
        if (open != null && open.handler == handler && (fullSize >= 0 || slot >= 0 && slot < open.target.kind.slots())) {
            if (fullSize >= 0) locallyChanged = false;
            snapshot(client, locallyChanged ? "client_observed_action" : "server_sync");
        }
    }

    void clicked(MinecraftClient client, int syncId) {
        if (open != null && open.handler.syncId == syncId) {
            locallyChanged |= snapshot(client, "client_observed_action");
        }
    }

    private static boolean active(MinecraftClient client, Open open) {
        return client.world == open.world && client.player != null && client.player.currentScreenHandler == open.handler &&
            client.currentScreen instanceof HandledScreen<?> screen && screen.getScreenHandler() == open.handler;
    }

    private boolean snapshot(MinecraftClient client, String confidence) {
        if (!ChestQuest.enabled() || !active(client, open)) return false;
        Target current = identify(open.world, BlockPos.fromLong(open.target.key.first()));
        if (!open.target.equals(current)) return false;
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < open.target.kind.slots(); i++) {
            var slot = open.handler.getSlot(i);
            if (slot.inventory == client.player.getInventory()) return false;
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty()) counts.merge(Registries.ITEM.getId(stack.getItem()).toString(), stack.getCount(), Integer::sum);
        }
        return ChestQuest.observe(open.target, open.title, counts, confidence);
    }
}
