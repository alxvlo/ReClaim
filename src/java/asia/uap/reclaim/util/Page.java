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

    public List<Integer> getPageNumbers() {
        List<Integer> n = new ArrayList<>();
        for (int i = 1; i <= getPages(); i++) n.add(i);
        return n;
    }
}
