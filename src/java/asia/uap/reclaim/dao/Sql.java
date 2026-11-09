package asia.uap.reclaim.dao;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/** Tiny JDBC helpers shared by the DAOs. */
final class Sql {

    private Sql() {}

    static void bind(PreparedStatement ps, List<Object> args) throws SQLException {
        for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
    }

    /** "%text%" for LIKE, with the LIKE wildcards in the text escaped. */
    static String like(String text) {
        return "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
