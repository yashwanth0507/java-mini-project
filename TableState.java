package server;

import model.MenuItem;
import model.OrderItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Open (not yet billed) orders for each table. Kept in memory and shared by every browser.
public final class TableState {
    public static final int TABLE_COUNT = 12;

    private static final Map<Integer, LinkedHashMap<Integer, OrderItem>> orders = new HashMap<>();
    private static final Map<Integer, Long> openedAt = new HashMap<>();

    private TableState() { }

    public static boolean isValid(int table) {
        return table >= 1 && table <= TABLE_COUNT;
    }

    public static synchronized List<OrderItem> items(int table) {
        LinkedHashMap<Integer, OrderItem> m = orders.get(table);
        return m == null ? new ArrayList<OrderItem>() : new ArrayList<OrderItem>(m.values());
    }

    public static synchronized void add(int table, MenuItem item, int qty) {
        LinkedHashMap<Integer, OrderItem> m = orders.get(table);
        if (m == null) {
            m = new LinkedHashMap<Integer, OrderItem>();
            orders.put(table, m);
        }
        OrderItem old = m.get(item.getId());
        int newQty = (old == null ? 0 : old.getQuantity()) + qty;
        if (newQty > 99) {
            newQty = 99;
        }
        m.put(item.getId(), new OrderItem(item, newQty));
        if (!openedAt.containsKey(table)) {
            openedAt.put(table, System.currentTimeMillis());
        }
    }

    // Sets the quantity of one line; 0 removes it
    public static synchronized void setQty(int table, int itemId, int qty) {
        LinkedHashMap<Integer, OrderItem> m = orders.get(table);
        if (m == null || !m.containsKey(itemId)) {
            return;
        }
        if (qty <= 0) {
            m.remove(itemId);
        } else {
            m.put(itemId, new OrderItem(m.get(itemId).getMenuItem(), Math.min(qty, 99)));
        }
        if (m.isEmpty()) {
            clear(table);
        }
    }

    public static synchronized void clear(int table) {
        orders.remove(table);
        openedAt.remove(table);
    }

    // Removes and returns the whole order (used when a bill is generated)
    public static synchronized List<OrderItem> take(int table) {
        List<OrderItem> list = items(table);
        clear(table);
        return list;
    }

    // Puts an order back if saving the bill failed
    public static synchronized void restore(int table, List<OrderItem> list) {
        for (OrderItem oi : list) {
            add(table, oi.getMenuItem(), oi.getQuantity());
        }
    }

    public static synchronized long minutesOpen(int table) {
        Long t = openedAt.get(table);
        return t == null ? 0 : (System.currentTimeMillis() - t) / 60000;
    }
}
