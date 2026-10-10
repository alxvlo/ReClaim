package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Passwords;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/pages/register.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String email = LoginServlet.trim(req.getParameter("email"));
        String fullName = LoginServlet.trim(req.getParameter("fullName"));
        String password = LoginServlet.trim(req.getParameter("password"));
        String confirm = LoginServlet.trim(req.getParameter("confirm"));

        List<String> errors = new ArrayList<>();
        if (email.length() > 120 || !EMAIL.matcher(email).matches()) errors.add("Enter a valid email address.");
        if (fullName.isEmpty() || fullName.length() > 120) errors.add("Full name is required (max 120 characters).");
        if (password.length() < 8) errors.add("Password must be at least 8 characters.");
        if (!password.equals(confirm)) errors.add("Passwords do not match.");

        User user = null;
        if (errors.isEmpty()) {
            user = new User(email, fullName, Passwords.hash(password), "STUDENT");
            UserDAO users = (UserDAO) getServletContext().getAttribute("userDao");
            if (!users.insert(user)) errors.add("That email is already registered.");
        }

        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            req.setAttribute("email", email);
            req.setAttribute("fullName", fullName);
            req.getRequestDispatcher("/WEB-INF/pages/register.jsp").forward(req, resp);
            return;
        }
        LoginServlet.logIn(req, user);
        req.getSession().setAttribute("flash", "Welcome to ReClaim, " + fullName + "!");
        resp.sendRedirect(req.getContextPath() + "/app/board");
    }
}
