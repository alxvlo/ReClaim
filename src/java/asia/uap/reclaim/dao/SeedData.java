package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Passwords;
import java.time.LocalDate;
import java.util.List;

/** The demo account and four sample reports. Constants in code, not stored state: every session sees them. */
public final class SeedData {

    public static final String DEMO_EMAIL = "student@reclaim.test";
    public static final User DEMO = demoUser();

    private SeedData() {}

    private static User demoUser() {
        User demo = new User(DEMO_EMAIL, "Demo", "Student", Passwords.hash("password123"), "STUDENT");
        demo.setId(1);
        return demo;
    }

    /** Ids 1 to 4. Built per call so the dates stay relative to today. */
    static List<ItemReport> reports() {
        // Wording from smartmatch-poc/data/pairs.json
        LocalDate today = LocalDate.now();
        String by = DEMO.getShortName();
        List<ItemReport> seeds = List.of(
                new ItemReport(DEMO.getId(), by, ReportType.LOST, "blue tumbler", "Bottles",
                        "blue tumbler, lost near the cafeteria", "Cafeteria", today.minusDays(3)),
                new ItemReport(DEMO.getId(), by, ReportType.FOUND, "Keys on a red lanyard", "Keys",
                        "three keys on a red lanyard", "Stairs near the library", today.minusDays(2)),
                new ItemReport(DEMO.getId(), by, ReportType.FOUND, "Student ID", "IDs",
                        "student ID card with a green lanyard", "Library turnstile", today.minusDays(1)),
                new ItemReport(DEMO.getId(), by, ReportType.LOST, "Black folding umbrella", "Umbrellas",
                        "black folding umbrella, lost during the rain on Monday", "Guard house", today));
        for (int i = 0; i < seeds.size(); i++) seeds.get(i).setId(i + 1);
        return seeds;
    }
}
