package asia.uap.reclaim.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class User {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MMM d, yyyy");

    private int id;
    private final String email;
    private final String firstName;
    private final String lastName;
    private final String passwordHash;
    private final String role;
    private boolean active = true;
    private LocalDateTime createdAt;

    public User(String email, String firstName, String lastName, String passwordHash, String role) {
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getEmail() { return email; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getFullName() { return firstName + " " + lastName; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCreatedDisplay() { return createdAt == null ? "" : createdAt.format(DISPLAY); }

    /** "First L.", which is what other users see. Cut by code point so an initial outside the BMP isn't split. */
    public String getShortName() {
        return firstName + " " + lastName.substring(0, lastName.offsetByCodePoints(0, 1)) + ".";
    }
}
