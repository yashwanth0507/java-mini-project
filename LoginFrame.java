package gui;

import dao.UserDAO;
import model.User;

import javax.swing.*;
import java.awt.*;

public class LoginFrame extends JFrame {
    private final JTextField usernameField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JLabel messageLabel = new JLabel(" ");
    private final UserDAO userDAO = new UserDAO();
    private int attempts = 0;

    public LoginFrame() {
        super("Restaurant Billing System - Login");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(820, 480);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel root = new JPanel(new GridLayout(1, 2));

        // Left: brand banner
        JPanel left = new JPanel(new GridBagLayout());
        left.setBackground(Theme.PRIMARY);
        JPanel brand = new JPanel(new GridLayout(3, 1, 0, 6));
        brand.setOpaque(false);
        Font big = new Font("Segoe UI", Font.BOLD, 38);
        brand.add(Theme.label("Restaurant", big, Color.WHITE));
        brand.add(Theme.label("Billing System", big, Color.WHITE));
        brand.add(Theme.label("Orders, bills and reports in one place.", Theme.BASE, Theme.ACCENT));
        left.add(brand);

        // Right: login form
        JPanel right = new JPanel(new GridBagLayout());
        right.setBackground(Color.WHITE);
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setPreferredSize(new Dimension(300, 330));

        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        int r = 0;

        g.gridy = r++;
        g.insets = new Insets(0, 0, 4, 0);
        form.add(Theme.label("Sign in", Theme.TITLE, Theme.TEXT), g);

        g.gridy = r++;
        g.insets = new Insets(0, 0, 22, 0);
        form.add(Theme.label("Enter your staff credentials", Theme.BASE, Theme.MUTED), g);

        g.gridy = r++;
        g.insets = new Insets(0, 0, 4, 0);
        form.add(Theme.label("Username", Theme.BOLD, Theme.TEXT), g);

        Theme.styleField(usernameField);
        g.gridy = r++;
        g.insets = new Insets(0, 0, 12, 0);
        form.add(usernameField, g);

        g.gridy = r++;
        g.insets = new Insets(0, 0, 4, 0);
        form.add(Theme.label("Password", Theme.BOLD, Theme.TEXT), g);

        Theme.styleField(passwordField);
        g.gridy = r++;
        g.insets = new Insets(0, 0, 8, 0);
        form.add(passwordField, g);

        messageLabel.setFont(Theme.BASE);
        messageLabel.setForeground(Theme.DANGER);
        g.gridy = r++;
        g.insets = new Insets(0, 0, 12, 0);
        form.add(messageLabel, g);

        JButton loginButton = Theme.button("Login");
        loginButton.addActionListener(e -> doLogin());
        g.gridy = r++;
        g.insets = new Insets(0, 0, 0, 0);
        form.add(loginButton, g);

        right.add(form);
        root.add(left);
        root.add(right);
        setContentPane(root);
        getRootPane().setDefaultButton(loginButton);
    }

    private void doLogin() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword()).trim();
        if (username.isEmpty() || password.isEmpty()) {
            messageLabel.setText("Enter username and password.");
            return;
        }
        try {
            User user = userDAO.login(username, password);
            if (user != null) {
                dispose();
                new MainFrame(user).setVisible(true);
                return;
            }
            attempts++;
            if (attempts >= 3) {
                JOptionPane.showMessageDialog(this,
                        "Too many failed attempts. The application will close.",
                        "Login failed", JOptionPane.ERROR_MESSAGE);
                System.exit(0);
            }
            messageLabel.setText("Invalid credentials. Attempts left: " + (3 - attempts));
            passwordField.setText("");
        } catch (Exception ex) {
            messageLabel.setText("Login failed.");
            Theme.showError(this, "Database error: " + ex.getMessage());
        }
    }
}
