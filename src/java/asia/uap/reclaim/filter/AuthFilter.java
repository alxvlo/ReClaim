package asia.uap.reclaim.filter;

import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Db;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** checks encoding, CSRF, login and role on every request */
@WebFilter("/*")
public class AuthFilter implements Filter {

    private static final Logger LOG = Logger.getLogger(AuthFilter.class.getName());
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserDAO users = new UserDAO();

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        request.setCharacterEncoding("UTF-8");
        String path = request.getRequestURI().substring(request.getContextPath().length());
        try {
            if (!path.startsWith("/css/") && !allowed(request, response, path)) return;
            chain.doFilter(req, res);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "ReClaim cannot reach its database (" + path + ")", e);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        } catch (ServletException e) {
            if (!causedByDb(e)) throw e;   // database errors become a 503 page
            LOG.log(Level.SEVERE, "ReClaim cannot reach its database (" + path + ")", e);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    /** returns false if the request was already answered */
    private boolean allowed(HttpServletRequest request, HttpServletResponse response, String path) throws IOException, SQLException {
        HttpSession session = request.getSession();
        if (session.getAttribute("csrf") == null) {
            byte[] b = new byte[24];
            RANDOM.nextBytes(b);
            session.setAttribute("csrf", Base64.getUrlEncoder().withoutPadding().encodeToString(b));
        }
        if ("POST".equals(request.getMethod())) {
            String sent = request.getParameter("_csrf");
            String expected = (String) session.getAttribute("csrf");
            if (sent == null || !MessageDigest.isEqual(sent.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8))) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing form token");
                return false;
            }
        }
        boolean app = path.startsWith("/app/"), staff = path.startsWith("/staff/"), admin = path.startsWith("/admin/");
        if (!app && !staff && !admin) return true;

        SessionUser su = (SessionUser) session.getAttribute("currentUser");
        if (su == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }
        User fresh;
        try (Connection c = Db.connect()) {
            fresh = users.findById(c, su.getId());
        }
        if (fresh == null || !fresh.isActive()) {
            session.removeAttribute("currentUser");
            session.setAttribute("flashError", "Your account is suspended. Contact an administrator.");
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }
        if (!fresh.getRole().equals(su.getRole())) {
            su = new SessionUser(fresh);
            session.setAttribute("currentUser", su);
        }
        if ((staff && !su.isStaff()) || (admin && !su.isAdmin()) || (app && su.isAdmin())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }

    private static boolean causedByDb(Throwable t) {
        for (; t != null; t = t.getCause()) {
            if (t instanceof SQLException) return true;
        }
        return false;
    }
}
