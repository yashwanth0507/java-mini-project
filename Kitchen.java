package server;

import model.OrderItem;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

// Kitchen order tickets (order copies). Kept in memory and shared by every browser.
public final class Kitchen {

    public static final class Ticket {
        public final int id;
        public final int table;
        public final long createdAt;
        public final List<String> names;
        public final List<Integer> qtys;
        public String status = "NEW";   // NEW, PREPARING, READY

        Ticket(int id, int table, List<String> names, List<Integer> qtys) {
            this.id = id;
            this.table = table;
            this.names = names;
            this.qtys = qtys;
            this.createdAt = System.currentTimeMillis();
        }

        public long seconds() {
            return Math.max(0, (System.currentTimeMillis() - createdAt) / 1000);
        }

        // The printable order copy: items and quantities only, no prices
        public String toText() {
            String dbl = "=".repeat(32);
            String line = "-".repeat(32);
            String time = Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault())
                    .toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"));
            StringBuilder sb = new StringBuilder();
            sb.append(dbl).append("\n");
            sb.append("        ORDER COPY (KOT)\n");
            sb.append(dbl).append("\n");
            sb.append("Ticket #").append(id).append("     Table ").append(table).append("\n");
            sb.append("Time   : ").append(time).append("\n");
            sb.append(line).append("\n");
            for (int i = 0; i < names.size(); i++) {
                sb.append(String.format("%3d x %s\n", qtys.get(i), names.get(i)));
            }
            sb.append(dbl).append("\n");
            return sb.toString();
        }
    }

    private static final List<Ticket> tickets = new ArrayList<Ticket>();
    // How much of each item was already sent to the kitchen, per table
    private static final Map<Integer, Map<Integer, Integer>> sent = new HashMap<Integer, Map<Integer, Integer>>();
    private static int nextId = 1;

    private Kitchen() { }

    // Creates a ticket with only the items that were not sent before. Returns null if nothing is new.
    public static synchronized Ticket send(int table, List<OrderItem> items) {
        Map<Integer, Integer> already = sent.get(table);
        if (already == null) {
            already = new HashMap<Integer, Integer>();
            sent.put(table, already);
        }
        List<String> names = new ArrayList<String>();
        List<Integer> qtys = new ArrayList<Integer>();
        for (OrderItem oi : items) {
            int itemId = oi.getMenuItem().getId();
            Integer beforeObj = already.get(itemId);
            int before = beforeObj == null ? 0 : beforeObj;
            int delta = oi.getQuantity() - before;
            if (delta > 0) {
                names.add(oi.getMenuItem().getName());
                qtys.add(delta);
                already.put(itemId, oi.getQuantity());
            }
        }
        if (names.isEmpty()) {
            return null;
        }
        Ticket t = new Ticket(nextId++, table, names, qtys);
        tickets.add(t);
        return t;
    }

    // status: PREPARING, READY or SERVED (served tickets are removed). Returns null if not found.
    public static synchronized Ticket setStatus(int id, String status) {
        for (Iterator<Ticket> it = tickets.iterator(); it.hasNext();) {
            Ticket t = it.next();
            if (t.id == id) {
                t.status = status;
                if (status.equals("SERVED")) {
                    it.remove();
                }
                return t;
            }
        }
        return null;
    }

    public static synchronized List<Ticket> active() {
        return new ArrayList<Ticket>(tickets);
    }

    public static synchronized int count(int table, String status) {
        int n = 0;
        for (Ticket t : tickets) {
            if (t.table == table && t.status.equals(status)) {
                n++;
            }
        }
        return n;
    }

    // True if every item of the order was already sent to the kitchen
    public static synchronized boolean allSent(int table, List<OrderItem> items) {
        Map<Integer, Integer> already = sent.get(table);
        if (already == null) {
            return false;
        }
        for (OrderItem oi : items) {
            Integer s = already.get(oi.getMenuItem().getId());
            if (s == null || s < oi.getQuantity()) {
                return false;
            }
        }
        return true;
    }

    // Called when a table is billed or cleared
    public static synchronized void closeTable(int table) {
        sent.remove(table);
        for (Iterator<Ticket> it = tickets.iterator(); it.hasNext();) {
            if (it.next().table == table) {
                it.remove();
            }
        }
    }
}
