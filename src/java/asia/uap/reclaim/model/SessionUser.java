package asia.uap.reclaim.model;

/** What the session holds about the logged-in user. Never the password hash. AuthFilter re-reads the role from the database on every request. */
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

    /** "STUDENT" becomes "Student". */
    public String getRoleLabel() { return role.charAt(0) + role.substring(1).toLowerCase(); }
}
