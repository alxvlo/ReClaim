package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ClaimDAO;
import asia.uap.reclaim.dao.MatchDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.service.SmartMatchService;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** The item page. The servlet picks which buttons apply, and each POST handler checks the same rules again. */
@WebServlet("/app/items/view")
public class ItemViewServlet extends HttpServlet {

    private final ClaimDAO claims = new ClaimDAO();
    private final MatchDAO matches = new MatchDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = Web.user(req);
        try (Connection c = Db.connect()) {
            ItemReport item = Web.item(c, req, Web.id(req, "id"));
            if (item == null) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Item not found");
                return;
            }
            boolean owner = item.getReporterId() == me.getId();
            boolean staff = me.isStaff(), admin = me.isAdmin(), student = me.isStudent();
            boolean open = "OPEN".equals(item.getStatus()), removed = item.isRemoved();
            boolean found = item.getType() == ReportType.FOUND;

            req.setAttribute("item", item);
            req.setAttribute("canEdit", owner && open);
            req.setAttribute("canRemove", !removed && ((owner && open) || staff || admin));
            req.setAttribute("canFlag", !removed && !item.isFlagged());
            req.setAttribute("canVerify", staff && found && !removed);
            req.setAttribute("canReturn", staff && "CLAIMED".equals(item.getStatus()));
            req.setAttribute("fullNames", staff || admin);
            if (student && !owner && found) {
                req.setAttribute("myClaim", claims.findByItemAndClaimant(c, item.getId(), me.getId()));
                req.setAttribute("canClaim", open && req.getAttribute("myClaim") == null);
            }
            if (SmartMatchService.enabled()) {
                if (SmartMatchService.canSee(me, item)) req.setAttribute("matches", matches.forItem(c, item.getId()));
                req.setAttribute("canRematch", staff && open);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.getRequestDispatcher("/WEB-INF/pages/item.jsp").forward(req, resp);
    }
}
