package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.Passwords;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    private final UserDAO users = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (Web.user(req) != null) {
            Web.redirect(req, resp, "/app/board");
            return;
        }
        req.getRequestDispatcher("/WEB-INF/pages/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String email = Web.param(req, "email");
        String password = Web.param(req, "password"); // registration trims it too
        User user;
        try (Connection c = Db.connect()) {
            user = users.findByEmail(c, email);
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        String error = null;
        if (user == null || !Passwords.verify(password, user.getPasswordHash())) {
            error = "Invalid email or password."; // same message for unknown email and wrong password
        } else if (!user.isActive()) {
            error = "This account is suspended. Contact an administrator."; // only shown once the password was right
        }
        if (error != null) {
            req.setAttribute("error", error);
            req.setAttribute("email", email);
            req.getRequestDispatcher("/WEB-INF/pages/login.jsp").forward(req, resp);
            return;
        }
        logIn(req, user);
        Web.flash(req, "Welcome back, " + user.getFirstName() + ".");
        Web.redirect(req, resp, "/app/board");
    }

    static void logIn(HttpServletRequest req, User user) {
        req.getSession();
        req.changeSessionId(); // prevents session fixation; the CSRF token stays with the session
        req.getSession().setAttribute("currentUser", new SessionUser(user));
    }
}
