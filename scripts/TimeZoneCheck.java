import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.List;

/**
 * Checks the report form's date rule uses Manila time.
 *   java -Duser.timezone=Pacific/Kiritimati -cp build\web\WEB-INF\classes scripts\TimeZoneCheck.java 2026-12-01 2026-12-02
 * The two dates are today and tomorrow in Manila.
 */
public class TimeZoneCheck {
    public static void main(String[] a) throws Exception {
        Class<?> c = Class.forName("asia.uap.reclaim.model.ReportForm");
        boolean todayOk = !refused(c, a[0]);
        boolean tomorrowRefused = refused(c, a[1]);
        System.out.println("JVM zone " + java.time.ZoneId.systemDefault() + ": today in Manila (" + a[0] + ") "
                + (todayOk ? "accepted" : "REFUSED") + ", tomorrow (" + a[1] + ") " + (tomorrowRefused ? "refused" : "ACCEPTED"));
        System.exit(todayOk && tomorrowRefused ? 0 : 1);
    }

    private static boolean refused(Class<?> c, String date) throws Exception {
        Constructor<?> k = c.getConstructors()[0];
        String[] v = {"LOST", "Zone check", "Bags", "a bag", "", date, ""};   // form fields in order
        Object form = k.newInstance((Object[]) Arrays.copyOf(v, k.getParameterCount()));
        @SuppressWarnings("unchecked")
        List<String> errors = (List<String>) c.getMethod("validate").invoke(form);
        return errors.contains("Date cannot be in the future.");
    }
}
