package gui;

import javax.swing.*;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public final class Theme {
    private Theme() { }

    public static final Color PRIMARY = new Color(0xC2410C);
    public static final Color PRIMARY_HOVER = new Color(0x9A3412);
    public static final Color ACCENT = new Color(0xFFEDD5);
    public static final Color BG = new Color(0xFAF7F2);
    public static final Color CARD = Color.WHITE;
    public static final Color TEXT = new Color(0x2B2B2B);
    public static final Color MUTED = new Color(0x6B7280);
    public static final Color BORDER = new Color(0xE5DED3);
    public static final Color DANGER = new Color(0xB91C1C);

    public static final Font BASE = new Font("Segoe UI", Font.PLAIN, 14);
    public static final Font BOLD = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font HEADING = new Font("Segoe UI", Font.BOLD, 17);
    public static final Font TITLE = new Font("Segoe UI", Font.BOLD, 22);
    public static final Font BIG = new Font("Segoe UI", Font.BOLD, 26);
    public static final Font MONO = new Font("Consolas", Font.PLAIN, 13);

    public static void installLookAndFeel() {
        try {
            UIManager.put("swing.boldMetal", Boolean.FALSE);
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // keep the default look and feel
        }
        String[] keys = {"Label.font", "TextField.font", "PasswordField.font", "Table.font",
                "ComboBox.font", "Spinner.font", "OptionPane.messageFont", "OptionPane.buttonFont",
                "RadioButton.font", "TextArea.font"};
        for (String key : keys) {
            UIManager.put(key, BASE);
        }
        UIManager.put("TabbedPane.font", BOLD);
    }

    // ---------- small builders ----------
    public static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    public static JPanel card() {
        JPanel p = new JPanel();
        p.setBackground(CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));
        return p;
    }

    public static void styleField(JTextField f) {
        f.setFont(BASE);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
    }

    public static JButton button(String text) {
        return styledButton(text, PRIMARY, PRIMARY_HOVER, Color.WHITE);
    }

    public static JButton secondaryButton(String text) {
        return styledButton(text, new Color(0xE7E0D6), new Color(0xD6CCBE), TEXT);
    }

    public static JButton dangerButton(String text) {
        return styledButton(text, DANGER, new Color(0x991B1B), Color.WHITE);
    }

    private static JButton styledButton(String text, Color bg, Color hover, Color fg) {
        JButton b = new JButton(text);
        b.setUI(new BasicButtonUI());
        b.setFont(BOLD);
        b.setForeground(fg);
        b.setBackground(bg);
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                b.setBackground(hover);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                b.setBackground(bg);
            }
        });
        return b;
    }

    // ---------- tables ----------
    // A read-only table model whose column types follow the data, so numbers sort as numbers
    public static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                if (getRowCount() > 0 && getValueAt(0, column) != null) {
                    return getValueAt(0, column).getClass();
                }
                return Object.class;
            }
        };
    }

    public static void styleTable(JTable t) {
        t.setFont(BASE);
        t.setRowHeight(28);
        t.setShowGrid(false);
        t.setShowHorizontalLines(true);
        t.setGridColor(new Color(0xF0EBE3));
        t.setSelectionBackground(ACCENT);
        t.setSelectionForeground(TEXT);
        t.setFillsViewportHeight(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JTableHeader h = t.getTableHeader();
        h.setReorderingAllowed(false);
        h.setPreferredSize(new Dimension(100, 32));
        h.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, false, false, row, column);
                setBackground(PRIMARY);
                setForeground(Color.WHITE);
                setFont(BOLD);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                return this;
            }
        });
    }

    public static void alignRight(JTable t, int... columns) {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer();
        r.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c : columns) {
            t.getColumnModel().getColumn(c).setCellRenderer(r);
        }
    }

    // Right-aligned columns that show Double values with two decimals
    public static void moneyColumns(JTable t, int... columns) {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                if (value instanceof Double) {
                    setText(String.format("%.2f", (Double) value));
                } else {
                    super.setValue(value);
                }
            }
        };
        r.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c : columns) {
            t.getColumnModel().getColumn(c).setCellRenderer(r);
        }
    }

    public static JScrollPane scroll(JTable t) {
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(BorderFactory.createLineBorder(BORDER));
        sp.getViewport().setBackground(Color.WHITE);
        return sp;
    }

    // ---------- helpers ----------
    public static String money(double v) {
        return String.format("%.2f", v);
    }

    public static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void showInfo(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Restaurant Billing", JOptionPane.INFORMATION_MESSAGE);
    }
}
