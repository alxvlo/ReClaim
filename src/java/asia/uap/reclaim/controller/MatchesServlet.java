package asia.uap.reclaim.controller;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.ReportService;
import asia.uap.reclaim.service.SmartMatchService;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** The match panel on its own (an HTML fragment). Owner, staff and admin only: a student never sees another student's suggestions. */
@WebServlet("/app/matches")
public class MatchesServlet extends HttpServlet {

    private final ReportService reports = new ReportService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        int id = Web.id(req, "itemId");
        ItemReport item = reports.view(me, id);
        if (item == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Item not found");
            return;
        }
        if (!SmartMatchService.canSee(me, item)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (SmartMatchService.enabled()) req.setAttribute("matches", SmartMatchService.panel(id));
        req.getRequestDispatcher("/WEB-INF/pages/match_panel.jsp").forward(req, resp);
    }
}
