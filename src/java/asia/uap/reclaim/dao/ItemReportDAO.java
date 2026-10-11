package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/** Milestone 1: in-memory, one instance per HTTP session, merged with the seed reports. M2 swaps the bodies for JDBC + FULLTEXT. */
public class ItemReportDAO implements Serializable {

    private final Map<Integer, ItemReport> byId = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(100); // seed reports are 1 to 4

    public int insert(ItemReport report) {
        report.setId(nextId.getAndIncrement());
        byId.put(report.getId(), report);
        return report.getId();
    }

    public ItemReport findById(int id) {
        return all().stream().filter(r -> r.getId() == id).findFirst().orElse(null);
    }

    /** Same reporter, type and date, item name equal ignoring case. */
    public boolean existsDuplicate(int reporterId, ReportType type, String itemName, LocalDate date) {
        return all().stream().anyMatch(r -> r.getReporterId() == reporterId && r.getType() == type
                && r.getItemName().equalsIgnoreCase(itemName) && r.getDateLostFound().equals(date));
    }

    /** Newest first. q matches name, description or location (case-insensitive); null type = both. */
    public List<ItemReport> search(String q, ReportType type) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        return all().stream()
                .filter(r -> type == null || r.getType() == type)
                .filter(r -> needle.isEmpty() || contains(r.getItemName(), needle)
                        || contains(r.getDescription(), needle) || contains(r.getLocation(), needle))
                .sorted(Comparator.comparingInt(ItemReport::getId).reversed())
                .collect(Collectors.toList());
    }

    private List<ItemReport> all() {
        List<ItemReport> all = new ArrayList<>(SeedData.reports());
        all.addAll(byId.values());
        return all;
    }

    private static boolean contains(String field, String needle) {
        return field != null && field.toLowerCase().contains(needle);
    }
}
