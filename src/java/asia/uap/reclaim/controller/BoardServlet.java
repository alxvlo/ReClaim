package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.util.SessionData;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/app/board")
public class BoardServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String q = LoginServlet.trim(req.getParameter("q"));
        ReportType type = ReportType.parse(req.getParameter("type"));
        ItemReportDAO reports = SessionData.reports(req);

        req.setAttribute("reports", reports.search(q, type));
        req.setAttribute("q", q);
        req.setAttribute("type", type);
        req.getRequestDispatcher("/WEB-INF/pages/board.jsp").forward(req, resp);
    }
}
