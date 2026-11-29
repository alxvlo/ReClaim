package asia.uap.reclaim.util;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.SessionUser;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** Small request helpers the servlets share. */
public final class Web {

    private static final ItemReportDAO REPORTS = new ItemReportDAO();

    private Web() {}

    public static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    public static String param(HttpServletRequest req, String name) {
        return trim(req.getParameter(name));
    }

    /** The id parameter, or 0 when missing or not a number. */
    public static int id(HttpServletRequest req, String name) {
        try {
            return Integer.parseInt(req.getParameter(name));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static SessionUser user(HttpServletRequest req) {
        return (SessionUser) req.getSession().getAttribute("currentUser");
    }

    /** The report as the signed-in user may see it, or null: a removed report is hidden from students (staff and admin still see it). */
    public static ItemReport item(Connection c, HttpServletRequest req, int id) throws SQLException {
        ItemReport r = REPORTS.findById(c, id);
        return r == null || (r.isRemoved() && user(req).isStudent()) ? null : r;
    }

    /** One-shot green message, shown once by header.jsp. */
    public static void flash(HttpServletRequest req, String message) {
        req.getSession().setAttribute("flash", message);
    }

    /** One-shot red message, shown once by header.jsp. */
    public static void flashError(HttpServletRequest req, String message) {
        req.getSession().setAttribute("flashError", message);
    }

    public static void redirect(HttpServletRequest req, HttpServletResponse resp, String path) throws IOException {
        resp.sendRedirect(req.getContextPath() + path);
    }
}
