package asia.uap.reclaim.util;

import java.util.ArrayList;
import java.util.List;

/** one page of rows */
public class Page<T> {

    private final List<T> items;
    private final int total, page, size;

    public Page(List<T> items, int total, int page, int size) {
        this.items = items;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<T> getItems() { return items; }
    public int getTotal() { return total; }
    public int getPage() { return page; }
    public int getPages() { return Math.max(1, (total + size - 1) / size); }

    public boolean isHasPrev() { return page > 1; }
    public boolean isHasNext() { return page < getPages(); }

    /** the page numbers for the pager, 0 is a gap */
    public List<Integer> getPageNumbers() {
        List<Integer> n = new ArrayList<>();
        int last = getPages();
        for (int i = 1; i <= last; i++) {
            if (i == 1 || i == last || Math.abs(i - page) <= 2) n.add(i);
            else if (n.get(n.size() - 1) != 0) n.add(0);
        }
        return n;
    }
}
