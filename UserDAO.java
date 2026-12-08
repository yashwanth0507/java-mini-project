package dao;

import model.User;
import util.DBConnection;
import util.PasswordUtil;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;

public class UserDAO {

    // Returns the User if the username and password are correct, otherwise null.
    // Old plain-text passwords are accepted once and then replaced by a hash.
    public User login(String username, String password) throws SQLException {
        String sql = "SELECT user_id, username, role, password FROM users WHERE username = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);

            int id;
            String name;
            String role;
            String stored;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                id = rs.getInt("user_id");
                name = rs.getString("username");
                role = rs.getString("role");
                stored = rs.getString("password");
            }

            boolean correct;
            boolean upgrade = false;
            if (PasswordUtil.isHashed(stored)) {
                correct = PasswordUtil.verify(password, stored);
            } else {
                // Legacy plain-text password
                correct = MessageDigest.isEqual(
                        stored.getBytes(StandardCharsets.UTF_8),
                        password.getBytes(StandardCharsets.UTF_8));
                upgrade = correct;
            }

            if (!correct) {
                return null;
            }
            if (upgrade) {
                upgradePassword(con, id, password);
            }
            return new User(id, name, role);
        }
    }

    private void upgradePassword(Connection con, int userId, String password) throws SQLException {
        String sql = "UPDATE users SET password = ? WHERE user_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, PasswordUtil.hash(password));
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }
}