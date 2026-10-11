package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.RegisterForm;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Passwords;
import asia.uap.reclaim.util.SessionData;
import java.io.IOException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/pages/register.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        RegisterForm form = new RegisterForm(LoginServlet.trim(req.getParameter("email")),
                LoginServlet.trim(req.getParameter("firstName")), LoginServlet.trim(req.getParameter("lastName")),
                LoginServlet.trim(req.getParameter("password")), LoginServlet.trim(req.getParameter("confirm")));

        List<String> errors = form.validate();
        User user = null;
        if (errors.isEmpty()) {
            user = new User(form.getEmail(), form.getFirstName(), form.getLastName(),
                    Passwords.hash(form.getPassword()), "STUDENT");
            UserDAO users = SessionData.users(req);
            if (!users.insert(user)) errors = List.of("That email is already registered.");
        }

        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            req.setAttribute("form", form);
            req.getRequestDispatcher("/WEB-INF/pages/register.jsp").forward(req, resp);
            return;
        }
        resp.addCookie(SessionData.accountCookie(req, user));
        LoginServlet.logIn(req, user);
        req.getSession().setAttribute("flash", "Welcome to ReClaim, " + user.getFullName() + "!");
        resp.sendRedirect(req.getContextPath() + "/app/board");
    }
}
