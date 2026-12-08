package gui;

import model.User;

import javax.swing.*;
import java.awt.*;

public class MainFrame extends JFrame {

    public MainFrame(User user) {
        super("Restaurant Billing System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1180, 740);
        setMinimumSize(new Dimension(1000, 640));
        setLocationRelativeTo(null);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.PRIMARY);
        header.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
        header.add(Theme.label("Restaurant Billing System", Theme.TITLE, Color.WHITE), BorderLayout.WEST);

        JPanel userBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        userBox.setOpaque(false);
        userBox.add(Theme.label(user.getUsername() + "  |  " + user.getRole(), Theme.BASE, Color.WHITE));
        JButton logout = Theme.secondaryButton("Logout");
        logout.addActionListener(e -> {
            dispose();
            new LoginFrame().setVisible(true);
        });
        userBox.add(logout);
        header.add(userBox, BorderLayout.EAST);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.BOLD);
        tabs.addTab("New Order", new OrderPanel());
        if (user.isAdmin()) {
            tabs.addTab("Menu Management", new MenuPanel());
        }
        tabs.addTab("Bill History", new HistoryPanel());
        if (user.isAdmin()) {
            tabs.addTab("Sales Reports", new ReportsPanel());
        }
        // Reload data whenever a tab is opened
        tabs.addChangeListener(e -> {
            Component selected = tabs.getSelectedComponent();
            if (selected instanceof Refreshable) {
                ((Refreshable) selected).refresh();
            }
        });

        setLayout(new BorderLayout());
        add(header, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
    }
}
