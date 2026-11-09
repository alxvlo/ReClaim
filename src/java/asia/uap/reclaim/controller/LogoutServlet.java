package asia.uap.reclaim.controller;

import asia.uap.reclaim.util.Web;
import java.io.IOException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/logout")
public class LogoutServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.getSession().invalidate(); // nothing per-user lives in the session any more: it all lives in MySQL
        Web.flash(req, "You have been logged out.");
        Web.redirect(req, resp, "/login");
    }
}
