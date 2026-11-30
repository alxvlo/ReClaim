package asia.uap.reclaim.dao;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/** small JDBC helpers */
final class Sql {

    private Sql() {}

    static void bind(PreparedStatement ps, List<Object> args) throws SQLException {
        for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
    }

    /** makes "%text%" for LIKE */
    static String like(String text) {
        return "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
