package dao;

import model.Bill;
import model.MenuItem;
import model.OrderItem;
import util.DBConnection;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ReportDAO {

    // Loads a saved bill with its items, exactly as it was when issued. Returns null if not found.
    public Bill getBillById(int billId) throws SQLException {
        String billSql = "SELECT b.order_id, b.subtotal, b.tax, b.discount, b.total, "
                + "o.table_no, o.order_date "
                + "FROM bills b JOIN orders o ON b.order_id = o.order_id WHERE b.bill_id = ?";
        String itemSql = "SELECT oi.item_id, m.name, m.category, oi.price, oi.quantity "
                + "FROM order_items oi JOIN menu m ON oi.item_id = m.item_id "
                + "WHERE oi.order_id = ? ORDER BY oi.id";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(billSql)) {
            ps.setInt(1, billId);

            int orderId = 0;
            int tableNo = 0;
            double subtotal = 0, tax = 0, discount = 0, total = 0;
            LocalDateTime date = null;

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                orderId = rs.getInt("order_id");
                tableNo = rs.getInt("table_no");
                subtotal = rs.getDouble("subtotal");
                tax = rs.getDouble("tax");
                discount = rs.getDouble("discount");
                total = rs.getDouble("total");
                date = rs.getTimestamp("order_date").toLocalDateTime();
            }

            List<OrderItem> items = new ArrayList<>();
            try (PreparedStatement ips = con.prepareStatement(itemSql)) {
                ips.setInt(1, orderId);
                try (ResultSet rs = ips.executeQuery()) {
                    while (rs.next()) {
                        MenuItem mi = new MenuItem(rs.getInt("item_id"), rs.getString("name"),
                                rs.getString("category"), rs.getDouble("price"));
                        items.add(new OrderItem(mi, rs.getInt("quantity")));
                    }
                }
            }
            return new Bill(billId, orderId, tableNo, items, subtotal, discount, tax, total, date);
        }
    }

    // One text line per bill issued on the given date (used by the console version)
    public List<String> getBillsByDate(LocalDate date) throws SQLException {
        List<String> rows = new ArrayList<>();
        for (Object[] r : getBillRowsByDate(date)) {
            rows.add(String.format("%-8d %-7d %-8.8s %10.2f", (Integer) r[0], (Integer) r[1], (String) r[2], (Double) r[3]));
        }
        return rows;
    }

    // One row per bill on the given date: {bill no, table no, time, total} (used by the GUI)
    public List<Object[]> getBillRowsByDate(LocalDate date) throws SQLException {
        List<Object[]> rows = new ArrayList<>();
        String sql = "SELECT b.bill_id, o.table_no, o.order_date, b.total "
                + "FROM bills b JOIN orders o ON b.order_id = o.order_id "
                + "WHERE DATE(o.order_date) = ? ORDER BY b.bill_id";
        DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("HH:mm:ss");
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String time = rs.getTimestamp("order_date").toLocalDateTime().format(timeFormat);
                    rows.add(new Object[]{rs.getInt("bill_id"), rs.getInt("table_no"), time, rs.getDouble("total")});
                }
            }
        }
        return rows;
    }

    // Returns {number of bills, total sales, total discount, total GST} for one day
    public double[] getDailySummary(LocalDate date) throws SQLException {
        String sql = "SELECT COUNT(*) AS cnt, COALESCE(SUM(b.total),0) AS sales, "
                + "COALESCE(SUM(b.discount),0) AS disc, COALESCE(SUM(b.tax),0) AS gst "
                + "FROM bills b JOIN orders o ON b.order_id = o.order_id "
                + "WHERE DATE(o.order_date) = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            return readSummary(ps);
        }
    }

    // Same figures for a whole month
    public double[] getMonthlySummary(int year, int month) throws SQLException {
        String sql = "SELECT COUNT(*) AS cnt, COALESCE(SUM(b.total),0) AS sales, "
                + "COALESCE(SUM(b.discount),0) AS disc, COALESCE(SUM(b.tax),0) AS gst "
                + "FROM bills b JOIN orders o ON b.order_id = o.order_id "
                + "WHERE YEAR(o.order_date) = ? AND MONTH(o.order_date) = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, year);
            ps.setInt(2, month);
            return readSummary(ps);
        }
    }

    private double[] readSummary(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            rs.next();
            return new double[]{rs.getInt("cnt"), rs.getDouble("sales"),
                    rs.getDouble("disc"), rs.getDouble("gst")};
        }
    }

    // Top items by quantity sold, one text line each (used by the console version)
    public List<String> getBestSellers(int limit) throws SQLException {
        List<String> rows = new ArrayList<>();
        for (Object[] r : getBestSellerRows(limit)) {
            rows.add(String.format("%-5d %-25s %8d %12.2f", (Integer) r[0], (String) r[1], (Integer) r[2], (Double) r[3]));
        }
        return rows;
    }

    // Top items by quantity sold: {rank, item name, quantity, revenue} (used by the GUI)
    public List<Object[]> getBestSellerRows(int limit) throws SQLException {
        List<Object[]> rows = new ArrayList<>();
        String sql = "SELECT m.name, SUM(oi.quantity) AS qty, SUM(oi.quantity * oi.price) AS revenue "
                + "FROM order_items oi JOIN menu m ON oi.item_id = m.item_id "
                + "GROUP BY m.item_id, m.name ORDER BY qty DESC, revenue DESC LIMIT ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                int rank = 1;
                while (rs.next()) {
                    rows.add(new Object[]{rank++, rs.getString("name"), rs.getInt("qty"), rs.getDouble("revenue")});
                }
            }
        }
        return rows;
    }

    // Latest persisted orders, with a bill id and total when the order was completed.
    public List<Object[]> getRecentActivityRows(int limit) throws SQLException {
        List<Object[]> rows = new ArrayList<Object[]>();
        String sql = "SELECT o.order_id, o.table_no, o.order_date, b.bill_id, b.total "
                + "FROM orders o LEFT JOIN bills b ON b.order_id = o.order_id "
                + "ORDER BY o.order_date DESC, o.order_id DESC LIMIT ?";
        DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);
        DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, Math.min(limit, 50)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int billId = rs.getInt("bill_id");
                    if (rs.wasNull()) billId = 0;
                    java.time.LocalDateTime orderedAt = rs.getTimestamp("order_date").toLocalDateTime();
                    rows.add(new Object[]{rs.getInt("order_id"), rs.getInt("table_no"),
                            orderedAt.format(dateFormat), orderedAt.format(timeFormat), billId, rs.getDouble("total")});
                }
            }
        }
        return rows;
    }
}
