package asia.uap.reclaim.util;

import java.sql.Connection;
import java.sql.SQLException;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

/**
 * Connections from the Tomcat connection pool jdbc/reclaim (the course's database-pooling sample; the pool is set up in Tomcat's
 * conf/context.xml by scripts/configure-tomcat.ps1, so no password is in the code).
 *
 * A change is written the way the course's bobbit PostThread does it:
 * <pre>
 * Connection c = null;
 * try {
 *     c = Db.connect();
 *     c.setAutoCommit(false);   // don't save yet: the change and its activity-log row are saved together
 *     ...
 *     c.commit();               // save both
 * } catch (SQLException e) {
 *     Db.rollback(c);           // something failed: undo both
 *     throw new ServletException(e);
 * } finally {
 *     Db.close(c);              // give the connection back to the pool
 * }
 * </pre>
 * A read uses try-with-resources, which closes the connection by itself: {@code try (Connection c = Db.connect()) { ... }}.
 */
public final class Db {

    private static volatile DataSource pool;

    private Db() {}

    /** A connection from the pool. Close it when done. A missing pool is reported as an SQLException, like a database that is down. */
    public static Connection connect() throws SQLException {
        try {
            if (pool == null) pool = (DataSource) new InitialContext().lookup("java:comp/env/jdbc/reclaim");
            return pool.getConnection();
        } catch (NamingException e) {
            throw new SQLException("The jdbc/reclaim connection pool is not set up in Tomcat", e);
        }
    }

    /** Undoes everything since setAutoCommit(false). Does nothing when the connection never opened. */
    public static void rollback(Connection c) {
        try {
            if (c != null) c.rollback();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /** Gives the connection back to the pool. Does nothing when it never opened. */
    public static void close(Connection c) {
        try {
            if (c != null) c.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
