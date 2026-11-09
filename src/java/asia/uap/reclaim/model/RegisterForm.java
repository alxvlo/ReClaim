package asia.uap.reclaim.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** A registration as typed. Fields arrive trimmed; validate() is the only place the rules live. */
public class RegisterForm {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final String email;
    private final String firstName;
    private final String lastName;
    private final String password;
    private final String confirm;

    public RegisterForm(String email, String firstName, String lastName, String password, String confirm) {
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.password = password;
        this.confirm = confirm;
    }

    public String getEmail() { return email; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getPassword() { return password; }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (email.length() > 120 || !EMAIL.matcher(email).matches()) errors.add("Enter a valid email address.");
        errors.addAll(nameErrors(firstName, lastName));
        if (password.length() < 8) errors.add("Password must be at least 8 characters.");
        if (!password.equals(confirm)) errors.add("Passwords do not match.");
        return errors;
    }

    /** Shared with the admin's edit-account form. */
    public static List<String> nameErrors(String firstName, String lastName) {
        List<String> errors = new ArrayList<>();
        if (firstName.isEmpty()) errors.add("First name is required.");
        if (firstName.length() > 60) errors.add("First name must be 60 characters or fewer.");
        if (lastName.isEmpty()) errors.add("Last name is required.");
        if (lastName.length() > 60) errors.add("Last name must be 60 characters or fewer.");
        return errors;
    }
}
