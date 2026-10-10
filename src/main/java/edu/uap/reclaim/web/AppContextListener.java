package edu.uap.reclaim.web;

import edu.uap.reclaim.dao.ItemReportDAO;
import edu.uap.reclaim.dao.UserDAO;
import edu.uap.reclaim.model.ItemReport;
import edu.uap.reclaim.model.ReportType;
import edu.uap.reclaim.model.User;
import edu.uap.reclaim.util.Passwords;
import java.time.LocalDate;
import javax.servlet.ServletContext;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;

/** Creates the in-memory DAOs in application scope and seeds demo data. */
@WebListener
public class AppContextListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent e) {
        UserDAO users = new UserDAO();
        ItemReportDAO reports = new ItemReportDAO();

        User demo = new User("student@reclaim.test", "Demo Student", Passwords.hash("password123"), "STUDENT");
        users.insert(demo);

        // Wording from smartmatch-poc/data/pairs.json
        LocalDate today = LocalDate.now();
        reports.insert(new ItemReport(demo.getId(), demo.getFullName(), ReportType.LOST, "blue tumbler", "Bottles",
                "blue tumbler, lost near the cafeteria", "Cafeteria", today.minusDays(3)));
        reports.insert(new ItemReport(demo.getId(), demo.getFullName(), ReportType.FOUND, "Keys on a red lanyard", "Keys",
                "three keys on a red lanyard", "Stairs near the library", today.minusDays(2)));
        reports.insert(new ItemReport(demo.getId(), demo.getFullName(), ReportType.FOUND, "Student ID", "IDs",
                "student ID card with a green lanyard", "Library turnstile", today.minusDays(1)));
        reports.insert(new ItemReport(demo.getId(), demo.getFullName(), ReportType.LOST, "Black folding umbrella", "Umbrellas",
                "black folding umbrella, lost during the rain on Monday", "Guard house", today));

        ServletContext ctx = e.getServletContext();
        ctx.setAttribute("userDao", users);
        ctx.setAttribute("reportDao", reports);
    }

    @Override
    public void contextDestroyed(ServletContextEvent e) {
    }
}
