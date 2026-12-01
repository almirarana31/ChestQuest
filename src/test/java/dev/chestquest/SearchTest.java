package dev.chestquest;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchTest {
    private static final long NOW = 200_000_000L;
    private static final String WORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";

    @Test void aggregatesAcrossContainersAndVariantsByBaseId() {
        var a = entry(WORLD, 1, 24, NOW, true);
        var b = entry(WORLD, 2, 40, NOW, true);
        var result = Search.find(List.of(a, b), "IRON", WORLD, false, Storage.Sort.QUANTITY, 0, NOW,
            id -> id, key -> 1);
        assertEquals(64, result.total());
        assertEquals(2, result.containers());
        assertEquals(40, result.rows().getFirst().quantity());
    }

    @Test void matchesLocalizedUnicodeAndRetainsUnknownIds() {
        var known = entry(WORLD, 1, 6, NOW, true);
        var unknown = new Storage.Entry(new Storage.Key(WORLD, 2, null), "CHEST", "Chest", "", NOW,
            Map.of("custom:vanished_item", 4), true, "server_sync/minecraft:chest");
        assertEquals(6, Search.find(List.of(known, unknown), "鉄", WORLD, false, Storage.Sort.NEWEST, 0, NOW,
            id -> id.equals("minecraft:iron_ingot") ? "鉄インゴット" : id, key -> 1).total());
        assertEquals(4, Search.find(List.of(known, unknown), "vanished", WORLD, false, Storage.Sort.NEWEST, 0, NOW,
            id -> id, key -> 1).total());
    }

    @Test void filtersStaleInvalidAndForeignRecords() {
        var entries = List.of(entry(WORLD, 1, 6, NOW, true), entry(WORLD, 2, 20, NOW - 100_000_000, true),
            entry(WORLD, 3, 40, NOW, false), entry(NETHER, 4, 80, NOW, true));
        assertEquals(6, Search.find(entries, "iron", WORLD, false, Storage.Sort.NEAREST, 1, NOW,
            id -> id, key -> 1).total());
        assertEquals(26, Search.find(entries, "iron", WORLD, false, Storage.Sort.NEAREST, 0, NOW,
            id -> id, key -> 1).total());
    }

    @Test void nearestNeverMeasuresAcrossDimensions() {
        var entries = List.of(entry(NETHER, 1, 12, NOW, true), entry(WORLD, 10, 2, NOW, true),
            entry(WORLD, 3, 6, NOW, true));
        AtomicInteger calls = new AtomicInteger();
        var result = Search.find(entries, "iron", WORLD, true, Storage.Sort.NEAREST, 0, NOW, id -> id,
            key -> {
                assertEquals(WORLD, key.dimension());
                calls.incrementAndGet();
                return key.first();
            });
        assertEquals(2, calls.get());
        assertEquals(List.of(3L, 10L, 1L), result.rows().stream().map(r -> r.entry().key().first()).toList());
        assertEquals(Double.POSITIVE_INFINITY, result.rows().getLast().distance());
    }

    @Test void capsRowsAndKeepsTotals() {
        var entries = java.util.stream.IntStream.range(0, 230).mapToObj(i -> entry(WORLD, i, 2, NOW, true)).toList();
        var result = Search.find(entries, "iron", WORLD, false, Storage.Sort.NEAREST, 0, NOW, id -> id, key -> key.first());
        assertEquals(460, result.total());
        assertEquals(230, result.containers());
        assertEquals(200, result.rows().size());
    }

    private static Storage.Entry entry(String dimension, long pos, int count, long age, boolean valid) {
        return new Storage.Entry(new Storage.Key(dimension, pos, null), "CHEST", "Chest", "", age,
            Map.of("minecraft:iron_ingot", count), valid, "server_sync/minecraft:chest");
    }
}
