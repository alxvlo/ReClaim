package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.ReportService;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** My Reports, plus the remove (soft delete) and flag buttons on the item page. */
@WebServlet({"/app/reports/mine", "/app/reports/delete", "/app/reports/flag"})
public class ReportActionServlet extends HttpServlet {

    private static final Map<String, String> SORTS = Map.of("newest", "r.item_id", "name", "r.item_name", "status", "r.status");
    private final ReportService reports = new ReportService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!req.getServletPath().endsWith("/mine")) {
            resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        ItemReportDAO.Query q = new ItemReportDAO.Query();
        q.reporterId = Web.user(req).getId();
        TableParams t = TableParams.of(req, SORTS, "newest", false);
        req.setAttribute("pg", reports.search(q, t));
        req.setAttribute("base", TableParams.base(req));
        req.getRequestDispatcher("/WEB-INF/pages/my_reports.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUser me = Web.user(req);
        int id = Web.id(req, "id");
        boolean delete = req.getServletPath().endsWith("/delete");
        String back = "/app/items/view?id=" + id;
        try {
            if (delete) {
                reports.remove(me, id, Web.param(req, "reason"));
                Web.flash(req, "Report removed.");
                back = "/app/board";
            } else {
                reports.flag(me, id, Web.param(req, "reason"));
                Web.flash(req, "Report flagged for staff review.");
            }
        } catch (RuleException e) {
            Web.flashError(req, e.getMessage());
        }
        Web.redirect(req, resp, back);
    }
}
