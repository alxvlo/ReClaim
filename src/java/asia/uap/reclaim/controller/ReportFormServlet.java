package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportForm;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.util.SessionData;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/app/reports/new")
public class ReportFormServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        showForm(req, resp, new ReportForm(req.getParameter("type"), "", "", "", "", ""));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ReportForm form = new ReportForm(req.getParameter("type"),
                LoginServlet.trim(req.getParameter("itemName")), LoginServlet.trim(req.getParameter("category")),
                LoginServlet.trim(req.getParameter("description")), LoginServlet.trim(req.getParameter("location")),
                LoginServlet.trim(req.getParameter("dateLostFound")));

        SessionUser user = (SessionUser) req.getSession().getAttribute("currentUser");
        ItemReportDAO reports = SessionData.reports(req);
        int id;
        // Check and insert under one lock: the DAO is per session, so two quick submits of the same form cannot both pass.
        synchronized (reports) {
            List<String> errors = form.validate();
            if (errors.isEmpty() && reports.existsDuplicate(user.getId(), form.getType(), form.getItemName(), form.getDate())) {
                errors = List.of("You already filed this report.");
            }
            if (!errors.isEmpty()) {
                req.setAttribute("errors", errors);
                showForm(req, resp, form);
                return;
            }
            id = reports.insert(new ItemReport(user.getId(), user.getShortName(), form.getType(), form.getItemName(),
                    form.getCategory(), form.getDescription(),
                    form.getLocation().isEmpty() ? null : form.getLocation(), form.getDate()));
        }
        req.getSession().setAttribute("flash", "Report filed.");
        resp.sendRedirect(req.getContextPath() + "/app/items/view?id=" + id);
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, ReportForm form)
            throws ServletException, IOException {
        req.setAttribute("form", form);
        req.setAttribute("today", LocalDate.now().toString());
        req.getRequestDispatcher("/WEB-INF/pages/report_form.jsp").forward(req, resp);
    }
}
