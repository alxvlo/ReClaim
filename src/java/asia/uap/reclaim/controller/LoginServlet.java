package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Passwords;
import asia.uap.reclaim.util.SessionData;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (req.getSession().getAttribute("currentUser") != null) {
            resp.sendRedirect(req.getContextPath() + "/app/board");
            return;
        }
        req.getRequestDispatcher("/WEB-INF/pages/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String email = trim(req.getParameter("email"));
        String password = trim(req.getParameter("password")); // registration trims it too
        UserDAO users = SessionData.users(req);
        User user = users.findByEmail(email);

        // Same message for unknown email and wrong password
        if (user == null || password == null || !Passwords.verify(password, user.getPasswordHash())) {
            req.setAttribute("error", "Invalid email or password.");
            req.setAttribute("email", email);
            req.getRequestDispatcher("/WEB-INF/pages/login.jsp").forward(req, resp);
            return;
        }
        logIn(req, user);
        req.getSession().setAttribute("flash", "Welcome back, " + user.getFirstName() + ".");
        resp.sendRedirect(req.getContextPath() + "/app/board");
    }

    static void logIn(HttpServletRequest req, User user) {
        req.getSession();
        req.changeSessionId(); // prevents session fixation
        req.getSession().setAttribute("currentUser", new SessionUser(user));
    }

    static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
