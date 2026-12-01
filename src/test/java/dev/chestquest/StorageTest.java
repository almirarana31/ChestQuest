package dev.chestquest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class StorageTest {
    @TempDir Path directory;
    private static final String PROFILE = "world:/test/saves/Storage";
    private static final String WORLD = "minecraft:overworld";

    @Test void doubleChestHasOneIdentityFromBothHalves() {
        var left = Storage.Key.paired(WORLD, 401, -214);
        var right = Storage.Key.paired(WORLD, -214, 401);
        assertEquals(left, right);
        assertTrue(left.overlaps(new Storage.Key(WORLD, 401, null)));
        assertTrue(right.overlaps(new Storage.Key(WORLD, -214, null)));
        assertFalse(left.overlaps(new Storage.Key("minecraft:the_end", 401, null)));
    }

    @Test void roundTripsUnknownItemsLabelsAndOptions() throws Exception {
        var file = file(PROFILE);
        var source = document("鉄");
        Storage.save(file, source, false);
        assertEquals(source, Storage.load(file, PROFILE).document());
    }

    @Test void corruptPrimaryRecoversBackupAndPreservesEvidence() throws Exception {
        var file = file(PROFILE);
        Storage.save(file, document("first"), false);
        Storage.save(file, document("second"), false);
        Files.writeString(file, "{broken");
        var result = Storage.load(file, PROFILE);
        assertEquals(document("first"), result.document());
        assertFalse(result.readOnly());
        assertTrue(result.notice().contains("backup"));
        try (var files = Files.list(directory)) {
            assertEquals(1, files.filter(f -> f.toString().endsWith(".recovery")).count());
        }
    }

    @Test void malformedProfileWithoutBackupIsReadOnlyUntilReset() throws Exception {
        var file = file(PROFILE);
        Files.writeString(file, "{broken");
        assertTrue(Storage.load(file, PROFILE).readOnly());
        assertEquals("{broken", Files.readString(file));
        Storage.save(file, Storage.Document.empty(PROFILE), true);
        assertFalse(Storage.load(file, PROFILE).readOnly());
    }

    @Test void newerFormatCannotBeOverwrittenByFallback() throws Exception {
        var file = file(PROFILE);
        Storage.save(file, document("first"), false);
        Storage.save(file, document("second"), false);
        Files.writeString(file, Files.readString(file).replace("\"version\":1", "\"version\":2"));
        var result = Storage.load(file, PROFILE);
        assertTrue(result.readOnly());
        assertTrue(result.notice().contains("newer"));
        assertTrue(Files.readString(file).contains("\"version\":2"));
    }

    @Test void sameNameSavesAndServerPortsHaveDistinctNamespaces() throws Exception {
        var other = "world:/another/instance/saves/Storage";
        assertNotEquals(file(PROFILE), file(other));
        assertEquals(Storage.serverIdentity("LOCALHOST.", 25565), Storage.serverIdentity("localhost", 25565));
        assertNotEquals(Storage.serverIdentity("localhost", 25565), Storage.serverIdentity("localhost", 25566));
        Storage.save(file(PROFILE), document("first"), false);
        assertTrue(Storage.load(file(PROFILE), other).readOnly());
        assertTrue(Storage.load(file(other), other).document().entries().isEmpty());
    }

    @Test void resetAlsoRemovesRecoverableOldProfile() throws Exception {
        var file = file(PROFILE);
        Storage.save(file, document("first"), false);
        Storage.save(file, document("second"), false);
        Storage.save(file, Storage.Document.empty(PROFILE), true);
        assertEquals(List.of(), Storage.load(file, PROFILE).document().entries());
        Files.writeString(file, "broken");
        assertTrue(Storage.load(file, PROFILE).readOnly());
    }

    private Path file(String profile) { return directory.resolve(Storage.fileName(profile)); }

    private static Storage.Document document(String label) {
        var entry = new Storage.Entry(new Storage.Key(WORLD, 0, null), "SHULKER_BOX", "Shulker Box", label, 100,
            Map.of("custom:missing", 25), true, "client_observed_action/minecraft:light_gray_shulker_box");
        return new Storage.Document(1, PROFILE, Storage.Options.defaults(), List.of(entry), List.of("iron"), List.of("stone"));
    }
}
