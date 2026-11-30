package asia.uap.reclaim.util;

import java.sql.Connection;
import java.sql.SQLException;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

/**
 * Connections from the Tomcat pool jdbc/reclaim, as in the course's database-pooling sample. The pool is defined in Tomcat's
 * conf/context.xml by scripts/configure-tomcat.ps1, so no password lives in the code.
 *
 * A write follows the course's bobbit PostThread:
 * <pre>
 * Connection c = null;
 * try {
 *     c = Db.connect();
 *     c.setAutoCommit(false);   // hold off saving: the change and its activity-log row go in together
 *     ...
 *     c.commit();               // save both
 * } catch (SQLException e) {
 *     Db.rollback(c);           // something failed: undo both
 *     throw new ServletException(e);
 * } finally {
 *     Db.close(c);              // back to the pool
 * }
 * </pre>
 * A read just uses try-with-resources: {@code try (Connection c = Db.connect()) { ... }}.
 */
public final class Db {

    private static volatile DataSource pool;

    private Db() {}

    /** A connection from the pool. Close it when done. A missing pool throws SQLException, the same as a database that is down. */
    public static Connection connect() throws SQLException {
        try {
            if (pool == null) pool = (DataSource) new InitialContext().lookup("java:comp/env/jdbc/reclaim");
            return pool.getConnection();
        } catch (NamingException e) {
            throw new SQLException("The jdbc/reclaim connection pool is not set up in Tomcat", e);
        }
    }

    /** Undoes everything since setAutoCommit(false). Safe to call with null. */
    public static void rollback(Connection c) {
        try {
            if (c != null) c.rollback();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /** Returns the connection to the pool. Safe to call with null. */
    public static void close(Connection c) {
        try {
            if (c != null) c.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
