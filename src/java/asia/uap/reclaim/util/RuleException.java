package asia.uap.reclaim.util;

/** A business rule said no. The message is meant for the user; the transaction rolls back. */
public class RuleException extends RuntimeException {
    public RuleException(String message) {
        super(message);
    }
}
