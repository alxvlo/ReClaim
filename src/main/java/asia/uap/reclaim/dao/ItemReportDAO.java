package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/** Milestone 1: in-memory, held in application scope. M2 swaps the bodies for JDBC + FULLTEXT. */
public class ItemReportDAO {

    private final Map<Integer, ItemReport> byId = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(1);

    public int insert(ItemReport report) {
        report.setId(nextId.getAndIncrement());
        byId.put(report.getId(), report);
        return report.getId();
    }

    public ItemReport findById(int id) {
        return byId.get(id);
    }

    /** Newest first. q matches name, description or location (case-insensitive); null type = both. */
    public List<ItemReport> search(String q, ReportType type) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        return byId.values().stream()
                .filter(r -> type == null || r.getType() == type)
                .filter(r -> needle.isEmpty() || contains(r.getItemName(), needle)
                        || contains(r.getDescription(), needle) || contains(r.getLocation(), needle))
                .sorted(Comparator.comparingInt(ItemReport::getId).reversed())
                .collect(Collectors.toList());
    }

    private static boolean contains(String field, String needle) {
        return field != null && field.toLowerCase().contains(needle);
    }
}
