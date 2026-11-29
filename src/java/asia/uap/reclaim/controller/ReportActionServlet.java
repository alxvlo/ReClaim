package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.RuleException;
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

/** My Reports, plus the remove (soft delete) and flag buttons on the item page. */
@WebServlet({"/app/reports/mine", "/app/reports/delete", "/app/reports/flag"})
public class ReportActionServlet extends HttpServlet {

    private static final Map<String, String> SORTS = Map.of("newest", "r.item_id", "name", "r.item_name", "status", "r.status");
    private final ItemReportDAO reports = new ItemReportDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!req.getServletPath().endsWith("/mine")) {
            resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        ItemReportDAO.Query q = new ItemReportDAO.Query();
        q.reporterId = Web.user(req).getId();
        try (Connection c = Db.connect()) {
            req.setAttribute("pg", reports.search(c, q, TableParams.of(req, SORTS, "newest", false)));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.setAttribute("base", TableParams.base(req));
        req.getRequestDispatcher("/WEB-INF/pages/my_reports.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        int id = Web.id(req, "id");
        String reason = Web.param(req, "reason");
        boolean delete = req.getServletPath().endsWith("/delete");
        String back = "/app/items/view?id=" + id;
        Connection c = null;
        try {
            if (reason.length() < 5 || reason.length() > 255) throw new RuleException("Give a reason of 5 to 255 characters.");
            c = Db.connect();
            c.setAutoCommit(false);   // the change and its log row are saved together
            ItemReport r = reports.findById(c, id);
            if (r == null || r.isRemoved()) throw new RuleException("Report not found.");
            if (delete) {
                // Soft delete. The owner may remove an OPEN report; staff and admin may remove any report.
                boolean owner = r.getReporterId() == me.getId() && "OPEN".equals(r.getStatus());
                if (!owner && me.isStudent()) throw new RuleException("You cannot remove this report.");
                reports.remove(c, id, reason);
                log.insert(c, me.getId(), "REPORT_REMOVED", "REPORT", id, r.getItemName() + ": " + reason);
            } else {
                reports.setFlag(c, id, true, reason, me.getId());
                log.insert(c, me.getId(), "REPORT_FLAGGED", "REPORT", id, r.getItemName() + ": " + reason);
            }
            c.commit();
            if (delete) {
                Web.flash(req, "Report removed.");
                back = "/app/board";
            } else {
                Web.flash(req, "Report flagged for staff review.");
            }
        } catch (RuleException e) {
            Db.rollback(c);
            Web.flashError(req, e.getMessage());
        } catch (SQLException e) {
            Db.rollback(c);
            throw new ServletException(e);
        } finally {
            Db.close(c);
        }
        Web.redirect(req, resp, back);
    }
}
