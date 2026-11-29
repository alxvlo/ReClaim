package asia.uap.reclaim.controller;

import asia.uap.reclaim.service.SmartMatchService;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Smart Match status for admins, read-only: model names, calls used today against the cap, cool-down and the queue (no key is
 * ever shown). There is no POST, so a POST is 405. AuthFilter keeps /admin/* to ADMIN.
 */
@WebServlet("/admin/smartmatch")
public class SmartMatchAdminServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("status", SmartMatchService.status());
        req.getRequestDispatcher("/WEB-INF/pages/admin_smartmatch.jsp").forward(req, resp);
    }
}
