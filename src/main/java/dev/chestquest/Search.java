package dev.chestquest;

import java.util.*;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

final class Search {
    record Row(Storage.Entry entry, long quantity, String icon, double distance) {}
    record Results(long total, int containers, List<Row> rows) {}
    static final int ROW_LIMIT = 200;

    static Results find(Collection<Storage.Entry> entries, String query, String dimension,
                        boolean all, Storage.Sort sort, int staleDays, long now,
                        Function<String, String> names, ToDoubleFunction<Storage.Key> distance) {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return new Results(0, 0, List.of());
        Map<String, Boolean> matches = new HashMap<>();
        ArrayList<Row> rows = new ArrayList<>();
        long total = 0;
        for (Storage.Entry entry : entries) {
            boolean local = dimension.equals(entry.key().dimension());
            if (!entry.valid() || !local && !all ||
                staleDays > 0 && now - entry.seen() > staleDays * 86_400_000L) continue;
            long count = 0;
            String icon = null;
            for (var item : entry.items().entrySet()) {
                if (matches.computeIfAbsent(item.getKey(), id ->
                    id.contains(needle) || names.apply(id).toLowerCase(Locale.ROOT).contains(needle))) {
                    count += item.getValue();
                    if (icon == null || item.getKey().compareTo(icon) < 0) icon = item.getKey();
                }
            }
            if (count > 0) {
                total += count;
                rows.add(new Row(entry, count, icon, local ? distance.applyAsDouble(entry.key()) : Double.POSITIVE_INFINITY));
            }
        }
        Comparator<Row> comparator = switch (sort) {
            case NEAREST -> Comparator.comparingDouble(Row::distance);
            case QUANTITY -> Comparator.comparingLong(Row::quantity).reversed();
            case NEWEST -> Comparator.comparingLong((Row r) -> r.entry.seen()).reversed();
        };
        rows.sort(comparator.thenComparing(r -> r.entry.key().dimension())
            .thenComparingLong(r -> r.entry.key().first()));
        return new Results(total, rows.size(), List.copyOf(rows.subList(0, Math.min(ROW_LIMIT, rows.size()))));
    }
}
