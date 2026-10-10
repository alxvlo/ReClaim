package edu.uap.reclaim.web.servlet;

import edu.uap.reclaim.dao.ItemReportDAO;
import edu.uap.reclaim.model.ReportType;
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
        ReportType type = parseType(req.getParameter("type"));
        ItemReportDAO reports = (ItemReportDAO) getServletContext().getAttribute("reportDao");

        req.setAttribute("reports", reports.search(q, type));
        req.setAttribute("q", q);
        req.setAttribute("type", type);
        req.getRequestDispatcher("/WEB-INF/views/board.jsp").forward(req, resp);
    }

    static ReportType parseType(String s) {
        try {
            return s == null || s.isEmpty() ? null : ReportType.valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
