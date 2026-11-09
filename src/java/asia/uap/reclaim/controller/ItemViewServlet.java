package asia.uap.reclaim.controller;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.ClaimService;
import asia.uap.reclaim.service.ReportService;
import asia.uap.reclaim.service.SmartMatchService;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** The item page. The servlet decides which buttons apply; the services enforce the same rules again on POST. */
@WebServlet("/app/items/view")
public class ItemViewServlet extends HttpServlet {

    private final ReportService reports = new ReportService();
    private final ClaimService claims = new ClaimService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        ItemReport item = reports.view(me, Web.id(req, "id"));
        if (item == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Item not found");
            return;
        }
        boolean owner = item.getReporterId() == me.getId();
        boolean staff = ReportService.isStaff(me), admin = ReportService.isAdmin(me), student = !staff && !admin;
        boolean open = "OPEN".equals(item.getStatus()), removed = "REMOVED".equals(item.getStatus());
        boolean found = item.getType() == ReportType.FOUND;

        req.setAttribute("item", item);
        req.setAttribute("canEdit", owner && open);
        req.setAttribute("canRemove", !removed && ((owner && open) || staff || admin));
        req.setAttribute("canFlag", !removed && !item.isFlagged());
        req.setAttribute("canVerify", staff && found && !removed);
        req.setAttribute("canReturn", staff && "CLAIMED".equals(item.getStatus()));
        req.setAttribute("fullNames", staff || admin);
        if (student && !owner && found) {
            req.setAttribute("myClaim", claims.mineOn(me, item.getId()));
            req.setAttribute("canClaim", open && req.getAttribute("myClaim") == null);
        }
        if (SmartMatchService.enabled()) {
            if (SmartMatchService.canSee(me, item)) req.setAttribute("matches", SmartMatchService.panel(item.getId()));
            req.setAttribute("canRematch", staff && open);
        }
        req.getRequestDispatcher("/WEB-INF/pages/item.jsp").forward(req, resp);
    }
}
