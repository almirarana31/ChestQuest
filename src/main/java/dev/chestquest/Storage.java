package dev.chestquest;

import com.google.gson.Gson;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;

final class Storage {
    static final int MAX_RECORDS = 8000;
    private static final long MAX_BYTES = 16 * 1024 * 1024;
    private static final Gson JSON = new Gson();
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");

    record Key(String dimension, long first, Long second) {
        static Key paired(String dimension, long a, long b) {
            return new Key(dimension, Math.min(a, b), Math.max(a, b));
        }
        boolean overlaps(Key other) {
            return dimension.equals(other.dimension) &&
                (contains(other.first) || other.second != null && contains(other.second));
        }
        boolean contains(long pos) { return first == pos || Objects.equals(second, pos); }
    }

    record Entry(Key key, String type, String title, String label, long seen, Map<String, Integer> items,
                 boolean valid, String confidence) {
        Entry {
            items = Map.copyOf(items);
        }
        String name() { return label.isBlank() ? title : label; }
        Entry rename(String value) { return new Entry(key, type, title, value, seen, items, valid, confidence); }
        Entry invalidate() { return new Entry(key, type, title, label, seen, items, false, confidence); }
    }

    enum Sort { NEAREST, QUANTITY, NEWEST }

    record Options(boolean enabled, boolean allDimensions, Sort sort, boolean hud, int color,
                   int staleDays, int recentLimit, int arrival, boolean closeOnSelect, boolean introduced) {
        static Options defaults() {
            return new Options(true, false, Sort.NEAREST, true, 0xe7b65b, 0, 10, 3, true, false);
        }
    }

    record Document(int version, String profile, Options options, List<Entry> entries,
                    List<String> recent, List<String> favorites) {
        static Document empty(String profile) {
            return new Document(1, profile, Options.defaults(), List.of(), List.of(), List.of());
        }
    }

    record Loaded(Document document, String notice, boolean readOnly) {}

    static String fileName(String profile) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(profile.getBytes(StandardCharsets.UTF_8))) + ".json";
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static String serverIdentity(String host, int port) {
        String normalized = host.toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".")) normalized = normalized.substring(0, normalized.length() - 1);
        return "server:" + normalized + ":" + port;
    }

    static Loaded load(Path file, String profile) {
        Path backup = backup(file);
        if (Files.notExists(file) && Files.notExists(backup)) return new Loaded(Document.empty(profile), "", false);
        try {
            return new Loaded(read(file, profile), "", false);
        } catch (UnsupportedVersion e) {
            return new Loaded(Document.empty(profile), "This profile uses a newer ChestQuest format.", true);
        } catch (Exception primary) {
            try {
                Document recovered = read(backup, profile);
                if (Files.exists(file)) preserve(file);
                return new Loaded(recovered, "Recovered your profile from its backup.", false);
            } catch (Exception failure) {
                return new Loaded(Document.empty(profile), "Profile could not be read. Files preserved. Clear profile to start over.", true);
            }
        }
    }

    private static final class UnsupportedVersion extends IOException {}

    private static Document read(Path file, String profile) throws IOException {
        if (Files.size(file) > MAX_BYTES) throw new IOException("Oversize profile");
        Document data;
        try (JsonReader reader = new JsonReader(Files.newBufferedReader(file))) {
            data = JSON.getAdapter(Document.class).read(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IOException("Trailing profile data");
        }
        if (data == null) throw new IOException("Missing profile");
        if (data.version > 1) throw new UnsupportedVersion();
        if (data.version != 1 || !profile.equals(data.profile) || data.entries == null ||
            data.entries.size() > MAX_RECORDS || data.options == null) throw new IOException("Invalid profile");
        Options options = data.options;
        if (options.sort == null || options.color < 0 || options.color > 0xffffff ||
            options.staleDays < 0 || options.staleDays > 365 ||
            options.recentLimit < 1 || options.recentLimit > 30 ||
            options.arrival < 1 || options.arrival > 32) throw new IOException("Invalid settings");
        Set<Key> keys = new HashSet<>();
        Set<String> occupied = new HashSet<>();
        for (Entry e : data.entries) {
            if (e == null || e.key == null || !isId(e.key.dimension) || !keys.add(e.key) ||
                !bounded(e.type, 64) || !bounded(e.title, 128) || !bounded(e.label, 64) ||
                !bounded(e.confidence, 96) || e.seen <= 0 || e.items.size() > 54 ||
                e.key.second != null && e.key.first >= e.key.second) throw new IOException("Invalid container");
            if (e.valid && (!occupied.add(e.key.dimension + "/" + e.key.first) ||
                e.key.second != null && !occupied.add(e.key.dimension + "/" + e.key.second))) {
                throw new IOException("Overlapping containers");
            }
            for (var count : e.items.entrySet()) {
                if (!isId(count.getKey()) || count.getValue() <= 0) throw new IOException("Invalid item count");
            }
        }
        validateList(data.recent, 30);
        validateList(data.favorites, 50);
        return data;
    }

    private static boolean bounded(String value, int limit) {
        return value != null && value.length() <= limit && value.chars().noneMatch(Character::isISOControl);
    }

    private static boolean isId(String id) {
        return bounded(id, 256) && ID.matcher(id).matches();
    }

    private static void validateList(List<String> list, int limit) throws IOException {
        if (list == null || list.size() > limit || list.stream().anyMatch(s -> !bounded(s, 96) || s.isBlank())) {
            throw new IOException("Invalid search list");
        }
    }

    static void save(Path file, Document document, boolean reset) throws IOException {
        byte[] bytes = JSON.toJson(document).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) throw new IOException("Profile exceeds storage limit");
        Files.createDirectories(file.getParent());
        Path backup = backup(file);
        Path temp = Files.createTempFile(file.getParent(), "chestquest-", ".tmp");
        try {
            Files.write(temp, bytes);
            if (reset) {
                if (Files.exists(file)) preserve(file);
                if (Files.exists(backup)) preserve(backup);
            } else if (Files.exists(file)) {
                Path backupTemp = Files.createTempFile(file.getParent(), "chestquest-backup-", ".tmp");
                try {
                    Files.copy(file, backupTemp, StandardCopyOption.REPLACE_EXISTING);
                    replace(backupTemp, backup);
                } finally {
                    Files.deleteIfExists(backupTemp);
                }
            }
            replace(temp, file);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static Path backup(Path file) { return file.resolveSibling(file.getFileName() + ".bak"); }

    private static void preserve(Path file) throws IOException {
        replace(file, file.resolveSibling(file.getFileName() + "." + UUID.randomUUID() + ".recovery"));
    }

    private static void replace(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
