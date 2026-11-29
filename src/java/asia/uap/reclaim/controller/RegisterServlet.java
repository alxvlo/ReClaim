package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.RegisterForm;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.Passwords;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    private final UserDAO users = new UserDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/pages/register.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        RegisterForm form = new RegisterForm(Web.param(req, "email"), Web.param(req, "firstName"), Web.param(req, "lastName"),
                Web.param(req, "password"), Web.param(req, "confirm"));

        List<String> errors = form.validate();
        User user = null;
        if (errors.isEmpty()) {
            String hash = Passwords.hash(form.getPassword()); // slow by design: done before the connection is taken
            User u = new User(form.getEmail(), form.getFirstName(), form.getLastName(), hash, "STUDENT"); // sign-ups are always students
            Connection c = null;
            try {
                c = Db.connect();
                c.setAutoCommit(false);   // the account and its log row are saved together
                if (!users.insert(c, u)) throw new RuleException("That email is already registered.");
                log.insert(c, u.getId(), "USER_REGISTERED", "USER", u.getId(), u.getEmail() + " as STUDENT");
                c.commit();
                user = u;
            } catch (RuleException e) {
                Db.rollback(c);
                errors = List.of(e.getMessage());
            } catch (SQLException e) {
                Db.rollback(c);
                throw new ServletException(e);
            } finally {
                Db.close(c);
            }
        }
        if (user == null) {
            req.setAttribute("errors", errors);
            req.setAttribute("form", form);
            req.getRequestDispatcher("/WEB-INF/pages/register.jsp").forward(req, resp);
            return;
        }
        LoginServlet.logIn(req, user);
        Web.flash(req, "Welcome to ReClaim, " + user.getFullName() + "!");
        Web.redirect(req, resp, "/app/board");
    }
}
