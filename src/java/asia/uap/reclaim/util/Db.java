package asia.uap.reclaim.util;

import java.sql.Connection;
import java.sql.SQLException;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

/** gets connections from the tomcat pool */
public final class Db {

    private static volatile DataSource pool;

    private Db() {}

    /** gets a connection from the pool */
    public static Connection connect() throws SQLException {
        try {
            if (pool == null) pool = (DataSource) new InitialContext().lookup("java:comp/env/jdbc/reclaim");
            return pool.getConnection();
        } catch (NamingException e) {
            throw new SQLException("The jdbc/reclaim connection pool is not set up in Tomcat", e);
        }
    }

    /** undoes the changes */
    public static void rollback(Connection c) {
        try {
            if (c != null) c.rollback();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /** gives the connection back */
    public static void close(Connection c) {
        try {
            if (c != null) c.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
