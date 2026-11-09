package asia.uap.reclaim.util;

/** The database could not be reached or a statement failed. AuthFilter turns it into a 503 page. */
public class DbException extends RuntimeException {
    public DbException(Throwable cause) {
        super(cause);
    }
}
