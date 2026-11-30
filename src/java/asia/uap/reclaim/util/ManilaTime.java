package asia.uap.reclaim.util;

import java.time.LocalDate;
import java.time.ZoneId;

/** dates in Manila time */
public final class ManilaTime {

    private static final ZoneId ZONE = ZoneId.of("Asia/Manila");

    private ManilaTime() {}

    /** today's date */
    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }
}
