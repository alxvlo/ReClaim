package asia.uap.reclaim.model;

/** What the session keeps about the logged-in user: never the password hash. */
public class SessionUser implements java.io.Serializable {

    private final int id;
    private final String name;
    private final String role;

    public SessionUser(User user) {
        this.id = user.getId();
        this.name = user.getFullName();
        this.role = user.getRole();
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getRole() { return role; }
}
