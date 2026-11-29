package asia.uap.reclaim.controller;

import asia.uap.reclaim.model.RegisterForm;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.Passwords;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.Web;
import java.io.IOException;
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
            String hash = Passwords.hash(form.getPassword()); // slow by design: keep it out of the transaction
            User u = new User(form.getEmail(), form.getFirstName(), form.getLastName(), hash, "STUDENT"); // sign-ups are always students
            try {
                user = Db.tx(c -> {
                    if (!users.insert(c, u)) throw new RuleException("That email is already registered.");
                    log.insert(c, u.getId(), "USER_REGISTERED", "USER", u.getId(), u.getEmail() + " as STUDENT");
                    return u;
                });
            } catch (RuleException e) {
                errors = List.of(e.getMessage());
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
