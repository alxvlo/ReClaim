package asia.uap.reclaim.util;

import java.util.ArrayList;
import java.util.List;

/** One page of rows plus what a pager needs. Pages are 1-based. */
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

    /** Page 1, the current page and two either side, the last page; 0 marks a gap ("..."). At most 9 entries however many pages. */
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
