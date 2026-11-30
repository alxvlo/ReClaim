package asia.uap.reclaim.model;

import java.util.ArrayList;
import java.util.List;

/** A claim explanation as typed. It should hold a private detail only the owner would know. */
public class ClaimForm {

    private final String explanation;

    public ClaimForm(String explanation) {
        this.explanation = explanation;
    }

    public String getExplanation() { return explanation; }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (explanation.length() < 20) errors.add("Explain in at least 20 characters how you know this item is yours.");
        if (explanation.length() > 1000) errors.add("Explanation must be 1000 characters or fewer.");
        return errors;
    }
}
