package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.SessionUser;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/app/reports/new")
public class ReportFormServlet extends HttpServlet {

    // Categories used in smartmatch-poc/data, so seed data lines up later
    static final List<String> CATEGORIES = List.of("Electronics", "Bottles", "Keys", "Accessories", "IDs",
            "Umbrellas", "Wallets", "Clothing", "Books", "School supplies", "Food containers", "Bags", "Jewelry", "Others");

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("type", BoardServlet.parseType(req.getParameter("type")));
        showForm(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ReportType type = BoardServlet.parseType(req.getParameter("type"));
        String itemName = LoginServlet.trim(req.getParameter("itemName"));
        String category = LoginServlet.trim(req.getParameter("category"));
        String description = LoginServlet.trim(req.getParameter("description"));
        String location = LoginServlet.trim(req.getParameter("location"));
        String dateParam = LoginServlet.trim(req.getParameter("dateLostFound"));

        List<String> errors = new ArrayList<>();
        if (type == null) errors.add("Choose Lost or Found.");
        if (itemName.isEmpty()) errors.add("Item name is required.");
        if (itemName.length() > 100) errors.add("Item name must be 100 characters or fewer.");
        if (!CATEGORIES.contains(category)) errors.add("Choose a category.");
        if (description.isEmpty()) errors.add("Description is required.");
        if (description.length() > 1000) errors.add("Description must be 1000 characters or fewer.");
        if (location.length() > 150) errors.add("Location must be 150 characters or fewer.");
        LocalDate date = null;
        try {
            date = LocalDate.parse(dateParam);
            if (date.isAfter(LocalDate.now())) errors.add("Date cannot be in the future.");
        } catch (DateTimeParseException e) {
            errors.add("Enter the date it was lost or found.");
        }

        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            req.setAttribute("type", type);
            req.setAttribute("itemName", itemName);
            req.setAttribute("category", category);
            req.setAttribute("description", description);
            req.setAttribute("location", location);
            req.setAttribute("dateLostFound", dateParam);
            showForm(req, resp);
            return;
        }

        SessionUser user = (SessionUser) req.getSession().getAttribute("currentUser");
        ItemReportDAO reports = (ItemReportDAO) getServletContext().getAttribute("reportDao");
        int id = reports.insert(new ItemReport(user.getId(), user.getName(), type, itemName, category,
                description, location.isEmpty() ? null : location, date));
        req.getSession().setAttribute("flash", "Report filed.");
        resp.sendRedirect(req.getContextPath() + "/app/items/view?id=" + id);
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("categories", CATEGORIES);
        req.setAttribute("today", LocalDate.now().toString());
        req.getRequestDispatcher("/WEB-INF/pages/report_form.jsp").forward(req, resp);
    }
}
