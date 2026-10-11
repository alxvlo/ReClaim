package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.util.SessionData;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/app/items/view")
public class ItemViewServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ItemReportDAO reports = SessionData.reports(req);
        ItemReport item = null;
        try {
            item = reports.findById(Integer.parseInt(req.getParameter("id")));
        } catch (NumberFormatException e) {
            // fall through to 404
        }
        if (item == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Item not found");
            return;
        }
        req.setAttribute("item", item);
        req.getRequestDispatcher("/WEB-INF/pages/item.jsp").forward(req, resp);
    }
}
