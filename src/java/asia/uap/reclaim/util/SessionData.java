package asia.uap.reclaim.util;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.User;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

/**
 * Per-session data: nothing is shared between browsers. Also owns the account cookie: it lets a returning user log in after the
 * session expired. The cookie is client-controlled, so it carries no role and anything read from it is a STUDENT.
 */
public final class SessionData {

    private static final String COOKIE = "reclaim_acct";
    private static final int COOKIE_SECONDS = 30 * 24 * 60 * 60;
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();

    private SessionData() {}

    // ponytail: one lock for lazy creation, so two first requests cannot each build a store. Per-session lock if it ever matters.
    public static synchronized UserDAO users(HttpServletRequest req) {
        HttpSession session = req.getSession();
        UserDAO users = (UserDAO) session.getAttribute("userDao");
        if (users == null) {
            users = new UserDAO();
            preload(users, req.getCookies());
            session.setAttribute("userDao", users);
        }
        return users;
    }

    public static synchronized ItemReportDAO reports(HttpServletRequest req) {
        HttpSession session = req.getSession();
        ItemReportDAO reports = (ItemReportDAO) session.getAttribute("reportDao");
        if (reports == null) {
            reports = new ItemReportDAO();
            session.setAttribute("reportDao", reports);
        }
        return reports;
    }

    /** Fields are base64url-encoded one by one and joined with "."; "." is not in the base64url alphabet. */
    public static Cookie accountCookie(HttpServletRequest req, User user) {
        Cookie cookie = new Cookie(COOKIE, String.join(".", enc(user.getEmail()), enc(user.getFirstName()),
                enc(user.getLastName()), enc(user.getPasswordHash())));
        cookie.setHttpOnly(true);
        cookie.setPath(req.getContextPath().isEmpty() ? "/" : req.getContextPath());
        cookie.setMaxAge(COOKIE_SECONDS);
        return cookie;
    }

    private static void preload(UserDAO users, Cookie[] cookies) {
        if (cookies == null) return;
        for (Cookie cookie : cookies) {
            if (!COOKIE.equals(cookie.getName())) continue;
            try {
                String[] p = cookie.getValue().split("\\.", -1);
                if (p.length != 4) return;
                String email = dec(p[0]), first = dec(p[1]), last = dec(p[2]), hash = dec(p[3]);
                if (!email.isEmpty() && email.length() <= 120 && !first.isEmpty() && first.length() <= 60
                        && !last.isEmpty() && last.length() <= 60) {
                    users.insert(new User(email, first, last, hash, "STUDENT"));
                }
            } catch (IllegalArgumentException e) {
                // malformed cookie: ignore it
            }
            return;
        }
    }

    private static String enc(String s) {
        return ENC.encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String dec(String s) {
        return new String(DEC.decode(s), StandardCharsets.UTF_8);
    }
}
