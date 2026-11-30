package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.service.SmartMatchService;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.TableParams;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Smart Search: describe an item, get the closest OPEN reports of the other kind. Step 1 asks the AI to embed the description
 * (one call per new description). Step 2 compares that with the stored embeddings in the database. If the AI is off, busy or
 * holding back its budget, step 1 returns nothing and the page shows keyword matches, so it always has an answer.
 */
@WebServlet("/app/search")
public class SearchServlet extends HttpServlet {

    private static final int MAX_TEXT = 500;
    private final ItemReportDAO reports = new ItemReportDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String text = Web.param(req, "text"), where = Web.param(req, "where"), when = Web.param(req, "when");
        ReportType type = "FOUND".equals(req.getParameter("type")) ? ReportType.FOUND : ReportType.LOST;   // what the searcher did (lost or found)
        req.setAttribute("text", text);
        req.setAttribute("where", where);
        req.setAttribute("when", when);
        req.setAttribute("type", type.name());
        req.setAttribute("today", LocalDate.now().toString());

        LocalDate around = null;
        if (!when.isEmpty()) {
            try { around = LocalDate.parse(when); } catch (DateTimeParseException e) { req.setAttribute("error", "Pick a valid date, or leave it empty."); }
        }
        if (text.length() > MAX_TEXT) req.setAttribute("error", "Keep the description to " + MAX_TEXT + " characters.");
        if (!text.isEmpty() && req.getAttribute("error") == null) {
            float[] vector = SmartMatchService.embedSearch(text, where);   // the AI call comes before taking a database connection
            try (Connection c = Db.connect()) {
                if (vector != null) {
                    req.setAttribute("results", SmartMatchService.closest(c, type.name(), vector, around));
                } else {   // keyword fallback: any word from the description or place, best first
                    ItemReportDAO.Query q = new ItemReportDAO.Query();
                    q.q = text + " " + where;
                    q.type = type == ReportType.LOST ? ReportType.FOUND : ReportType.LOST;
                    q.status = "OPEN";
                    q.anyWord = true;
                    q.around = around;
                    req.setAttribute("results", reports.search(c, q, TableParams.of(req, Map.of("newest", "r.item_id"), "newest", false)).getItems());
                    req.setAttribute("fallback", true);
                }
            } catch (SQLException e) {
                throw new ServletException(e);
            }
            req.setAttribute("searched", true);
        }
        req.getRequestDispatcher("/WEB-INF/pages/search.jsp").forward(req, resp);
    }
}
