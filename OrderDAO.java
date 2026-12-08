package dao;

import model.Bill;
import model.OrderItem;
import util.DBConnection;

import java.sql.*;

public class OrderDAO {

    // Saves the order, its items and the bill together. If anything fails, nothing is saved.
    public int saveBill(Bill bill) throws SQLException {
        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                int orderId;
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO orders (table_no) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, bill.getTableNo());
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        orderId = rs.getInt(1);
                    }
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO order_items (order_id, item_id, quantity) VALUES (?, ?, ?)")) {
                    for (OrderItem oi : bill.getItems()) {
                        ps.setInt(1, orderId);
                        ps.setInt(2, oi.getMenuItem().getId());
                        ps.setInt(3, oi.getQuantity());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                int billId;
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO bills (order_id, subtotal, tax, discount, total) VALUES (?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, orderId);
                    ps.setDouble(2, bill.getSubtotal());
                    ps.setDouble(3, bill.getTax());
                    ps.setDouble(4, bill.getDiscount());
                    ps.setDouble(5, bill.getTotal());
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        billId = rs.getInt(1);
                    }
                }

                con.commit();
                bill.setOrderId(orderId);
                bill.setBillId(billId);
                return billId;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }
}