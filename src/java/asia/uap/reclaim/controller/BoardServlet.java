package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ReportForm;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.TableParams;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** The board. Removed reports never show here, even to staff (they have their own list). */
@WebServlet("/app/board")
public class BoardServlet extends HttpServlet {

    private static final Map<String, String> SORTS = Map.of("newest", "r.item_id", "name", "r.item_name", "date", "r.date_lost_found");
    private final ItemReportDAO reports = new ItemReportDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ItemReportDAO.Query q = new ItemReportDAO.Query();
        q.q = Web.param(req, "q");
        q.type = ReportType.parse(req.getParameter("type"));
        q.category = Web.param(req, "category");
        q.status = Web.param(req, "status");
        q.term = Web.param(req, "term");
        TableParams t = TableParams.of(req, SORTS, "newest", false);

        try (Connection c = Db.connect()) {
            req.setAttribute("pg", reports.search(c, q, t));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.setAttribute("base", TableParams.base(req, "q", "type", "category", "status", "term"));
        req.setAttribute("q", q.q);
        req.setAttribute("type", q.type);
        req.setAttribute("category", q.category);
        req.setAttribute("status", q.status);
        req.setAttribute("term", q.term);
        req.setAttribute("form", new ReportForm("", "", "", "", "", "", "")); // only here for its category and term lists
        req.getRequestDispatcher("/WEB-INF/pages/board.jsp").forward(req, resp);
    }
}
