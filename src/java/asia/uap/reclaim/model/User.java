package asia.uap.reclaim.model;

import java.io.Serializable;

public class User implements Serializable {

    private int id;
    private final String email;
    private final String firstName;
    private final String lastName;
    private final String passwordHash;
    private final String role;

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

    /** "First L.": what other users see. Cut by code point so an initial outside the BMP is not split. */
    public String getShortName() {
        return firstName + " " + lastName.substring(0, lastName.offsetByCodePoints(0, 1)) + ".";
    }
}
