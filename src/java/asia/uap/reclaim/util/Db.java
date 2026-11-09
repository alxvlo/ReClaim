package asia.uap.reclaim.util;

import java.sql.Connection;
import java.sql.SQLException;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

/** One place that opens a connection from the Tomcat JNDI pool (jdbc/reclaim) and runs work in a transaction. */
public final class Db {

    public interface Work<T> {
        T run(Connection c) throws SQLException;
    }

    private static volatile DataSource ds;

    private Db() {}

    private static DataSource ds() throws NamingException {
        if (ds == null) {
            ds = (DataSource) ((javax.naming.Context) new InitialContext().lookup("java:comp/env")).lookup("jdbc/reclaim");
        }
        return ds;
    }

    /** Commits when the work returns, rolls back when it throws (RuleException included). */
    public static <T> T tx(Work<T> work) {
        try (Connection c = ds().getConnection()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (RuntimeException | SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException | NamingException e) {
            throw new DbException(e);
        }
    }
}
