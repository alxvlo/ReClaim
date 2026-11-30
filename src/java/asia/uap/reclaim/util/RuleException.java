package asia.uap.reclaim.util;

/** A business rule said no. The message is for the user, and the transaction rolls back. */
public class RuleException extends RuntimeException {
    public RuleException(String message) {
        super(message);
    }
}
