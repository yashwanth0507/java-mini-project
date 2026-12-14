package dao;

import util.DBConnection;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

public class DashboardDAO {

    // Sales total for each hour (0-23) of the given day
    public double[] getHourlySales(LocalDate date) throws SQLException {
        double[] hours = new double[24];
        String sql = "SELECT HOUR(o.order_date) AS h, COALESCE(SUM(b.total),0) AS t "
                + "FROM bills b JOIN orders o ON b.order_id = o.order_id "
                + "WHERE DATE(o.order_date) = ? GROUP BY HOUR(o.order_date)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    hours[rs.getInt("h")] = rs.getDouble("t");
                }
            }
        }
        return hours;
    }

    // Daily sales, bill count, discounts and GST for an inclusive date interval.
    public Map<LocalDate, double[]> getDailySales(LocalDate startDate, LocalDate endDate) throws SQLException {
        Map<LocalDate, double[]> result = new LinkedHashMap<LocalDate, double[]>();
        for (LocalDate day = startDate; !day.isAfter(endDate); day = day.plusDays(1)) {
            result.put(day, new double[]{0.0, 0.0, 0.0, 0.0});
        }
        String sql = "SELECT DATE(o.order_date) AS d, COUNT(*) AS bills, "
                + "COALESCE(SUM(b.total),0) AS sales, COALESCE(SUM(b.discount),0) AS discounts, "
                + "COALESCE(SUM(b.tax),0) AS gst "
                + "FROM bills b JOIN orders o ON b.order_id = o.order_id "
                + "WHERE o.order_date >= ? AND o.order_date < ? GROUP BY DATE(o.order_date)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setTimestamp(1, java.sql.Timestamp.valueOf(startDate.atStartOfDay()));
            ps.setTimestamp(2, java.sql.Timestamp.valueOf(endDate.plusDays(1).atStartOfDay()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getDate("d").toLocalDate(), new double[]{
                            rs.getInt("bills"), rs.getDouble("sales"),
                            rs.getDouble("discounts"), rs.getDouble("gst")});
                }
            }
        }
        return result;
    }

    // Sales total for each of the last 'days' days, oldest first (missing days are 0)
    public Map<LocalDate, Double> getDailyTotals(LocalDate endDate, int days) throws SQLException {
        LocalDate start = endDate.minusDays(days - 1);
        Map<LocalDate, Double> result = new LinkedHashMap<LocalDate, Double>();
        for (int i = 0; i < days; i++) {
            result.put(start.plusDays(i), 0.0);
        }
        String sql = "SELECT DATE(o.order_date) AS d, COALESCE(SUM(b.total),0) AS t "
                + "FROM bills b JOIN orders o ON b.order_id = o.order_id "
                + "WHERE DATE(o.order_date) BETWEEN ? AND ? GROUP BY DATE(o.order_date)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(start));
            ps.setDate(2, Date.valueOf(endDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getDate("d").toLocalDate(), rs.getDouble("t"));
                }
            }
        }
        return result;
    }
}
