package asia.uap.reclaim.controller;

import asia.uap.reclaim.service.SmartMatchService;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Smart Match status and the evaluation run, for admins. GET shows model names, calls used today, cool-down, queue and the run
 * (no key is ever shown). POST action=start|stop controls the run; the page refreshes itself every 5 s while it is running.
 * AuthFilter keeps /admin/* to ADMIN and checks the CSRF token on every POST.
 */
@WebServlet("/admin/smartmatch")
public class SmartMatchAdminServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        var eval = SmartMatchService.evalSnapshot();
        if (eval.isRunning()) resp.setHeader("Refresh", "5");
        req.setAttribute("status", SmartMatchService.status());
        req.setAttribute("plan", SmartMatchService.evalPlan());
        req.setAttribute("eval", eval);
        req.getRequestDispatcher("/WEB-INF/pages/admin_smartmatch.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String action = Web.param(req, "action");
        if (action.equals("start")) {
            String refused = SmartMatchService.startEval();
            if (refused == null) Web.flash(req, "Evaluation started. This page refreshes while it runs.");
            else Web.flashError(req, refused);
        } else if (action.equals("stop")) {
            SmartMatchService.stopEval();
            Web.flash(req, "Stopping before the next AI call.");
        }
        Web.redirect(req, resp, "/admin/smartmatch");
    }
}
