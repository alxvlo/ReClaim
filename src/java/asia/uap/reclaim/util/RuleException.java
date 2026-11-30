package asia.uap.reclaim.util;

/** thrown when a rule is broken */
public class RuleException extends RuntimeException {
    public RuleException(String message) {
        super(message);
    }
}
