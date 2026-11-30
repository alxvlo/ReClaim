package asia.uap.reclaim.model;

/** the logged-in user kept in the session */
public class SessionUser implements java.io.Serializable {

    private final int id;
    private final String firstName;
    private final String name;
    private final String shortName;
    private final String role;

    public SessionUser(User user) {
        this.id = user.getId();
        this.firstName = user.getFirstName();
        this.name = user.getFullName();
        this.shortName = user.getShortName();
        this.role = user.getRole();
    }

    public int getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getName() { return name; }
    public String getShortName() { return shortName; }
    public String getRole() { return role; }
    public boolean isStudent() { return "STUDENT".equals(role); }
    public boolean isStaff() { return "STAFF".equals(role); }
    public boolean isAdmin() { return "ADMIN".equals(role); }

    /** the first page after login */
    public String getHome() { return isAdmin() ? "/admin/accounts" : "/app/board"; }

    /** "STUDENT" becomes "Student" */
    public String getRoleLabel() { return role.charAt(0) + role.substring(1).toLowerCase(); }
}
