package asia.uap.reclaim.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;

/**
 * page, sort, dir and size from the query string. Sort keys are looked up in a whitelist, so request text never ends up in the SQL.
 */
public final class TableParams {

    private final int page, size;
    private final String sort, column;
    private final boolean asc;

    private TableParams(int page, int size, String sort, String column, boolean asc) {
        this.page = page;
        this.size = size;
        this.sort = sort;
        this.column = column;
        this.asc = asc;
    }

    /** @param columns sort key to SQL column expression. defSort must be one of the keys. */
    public static TableParams of(HttpServletRequest req, Map<String, String> columns, String defSort, boolean defAsc) {
        String asked = req.getParameter("sort");
        boolean sorted = asked != null && columns.containsKey(asked); // Map.of throws on a null key
        String sort = sorted ? asked : defSort;
        boolean asc = sorted && req.getParameter("dir") != null ? !"desc".equals(req.getParameter("dir")) : defAsc;
        return new TableParams(clamp(req.getParameter("page"), 1, 100000, 1), clamp(req.getParameter("size"), 1, 100, 10),
                sort, columns.get(sort), asc);
    }

    private static int clamp(String s, int min, int max, int def) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(s)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public int getPage() { return page; }
    public int getSize() { return size; }
    public int getOffset() { return (page - 1) * size; }
    public String getSort() { return sort; }
    public String getDir() { return asc ? "asc" : "desc"; }
    public String getOrderBy() { return " ORDER BY " + column + (asc ? " ASC" : " DESC"); }

    /** The current path plus whichever named filters are set, ending in "?" or "&" so a JSP can append sort and page. */
    public static String base(HttpServletRequest req, String... filters) {
        StringBuilder b = new StringBuilder(req.getContextPath() + req.getServletPath() + "?");
        for (String f : filters) {
            String v = req.getParameter(f);
            if (v != null && !v.isEmpty()) {
                b.append(f).append('=').append(URLEncoder.encode(v, StandardCharsets.UTF_8)).append('&');
            }
        }
        return b.toString();
    }
}
