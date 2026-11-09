package asia.uap.reclaim.service;

import asia.uap.reclaim.dao.ActivityLogDAO;
import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.RegisterForm;
import asia.uap.reclaim.model.SessionUser;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Db;
import asia.uap.reclaim.util.Page;
import asia.uap.reclaim.util.Passwords;
import asia.uap.reclaim.util.RuleException;
import asia.uap.reclaim.util.TableParams;

/** Accounts: registration, login check, and the admin's create / edit / suspend. Every change is logged in the same transaction. */
public class AccountService {

    private final UserDAO users = new UserDAO();
    private final ActivityLogDAO log = new ActivityLogDAO();

    /** Self-registration (admin == null, role STUDENT) or an admin creating any role. */
    public User create(RegisterForm form, String role, SessionUser admin) {
        String hash = Passwords.hash(form.getPassword()); // slow by design: keep it out of the transaction
        return Db.tx(c -> {
            User u = new User(form.getEmail(), form.getFirstName(), form.getLastName(), hash, role);
            if (!users.insert(c, u)) throw new RuleException("That email is already registered.");
            log.insert(c, admin == null ? u.getId() : admin.getId(), admin == null ? "USER_REGISTERED" : "USER_CREATED",
                    "USER", u.getId(), u.getEmail() + " as " + role);
            return u;
        });
    }

    /** @return the user, or null for an unknown email or wrong password (same answer for both) */
    public User authenticate(String email, String password) {
        User u = Db.tx(c -> users.findByEmail(c, email));
        if (u == null || !Passwords.verify(password, u.getPasswordHash())) return null;
        if (!u.isActive()) throw new RuleException("This account is suspended. Contact an administrator.");
        return u;
    }

    public User find(int id) {
        return Db.tx(c -> users.findById(c, id));
    }

    public Page<User> list(String q, String role, String active, TableParams t) {
        return Db.tx(c -> users.search(c, q, role, active, t));
    }

    public void update(SessionUser admin, int id, String firstName, String lastName, String role) {
        Db.tx(c -> {
            User old = users.findById(c, id);
            if (old == null) throw new RuleException("Account not found.");
            if (id == admin.getId() && !old.getRole().equals(role)) throw new RuleException("You cannot change your own role.");
            users.update(c, id, firstName, lastName, role);
            log.insert(c, admin.getId(), "USER_UPDATED", "USER", id,
                    old.getEmail() + ": " + old.getFullName() + " (" + old.getRole() + ") to " + firstName + " " + lastName + " (" + role + ")");
            return null;
        });
    }

    /** Suspend an active account or reactivate a suspended one. Accounts are never deleted. */
    public void toggle(SessionUser admin, int id) {
        Db.tx(c -> {
            if (id == admin.getId()) throw new RuleException("You cannot suspend your own account.");
            User u = users.findById(c, id);
            if (u == null) throw new RuleException("Account not found.");
            users.setActive(c, id, !u.isActive());
            log.insert(c, admin.getId(), u.isActive() ? "USER_SUSPENDED" : "USER_REACTIVATED", "USER", id, u.getEmail());
            return null;
        });
    }
}
