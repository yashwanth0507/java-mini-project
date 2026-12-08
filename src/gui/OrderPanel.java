package gui;

import dao.MenuDAO;
import dao.OrderDAO;
import model.Bill;
import model.MenuItem;
import model.OrderItem;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class OrderPanel extends JPanel implements Refreshable {
    private final MenuDAO menuDAO = new MenuDAO();
    private final OrderDAO orderDAO = new OrderDAO();

    private List<MenuItem> menuItems = new ArrayList<>();
    private final List<OrderItem> orderItems = new ArrayList<>();

    private final DefaultTableModel menuModel = Theme.model("ID", "Name", "Category", "Price");
    private final JTable menuTable = new JTable(menuModel);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(menuModel);
    private final JTextField searchField = new JTextField();

    private final DefaultTableModel orderModel = Theme.model("Item", "Qty", "Price", "Amount");
    private final JTable orderTable = new JTable(orderModel);
    private final JSpinner tableSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
    private final JSpinner qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));

    private final JLabel subtotalValue = new JLabel("0.00", SwingConstants.RIGHT);
    private final JLabel discountValue = new JLabel("0.00", SwingConstants.RIGHT);
    private final JLabel gstValue = new JLabel("0.00", SwingConstants.RIGHT);
    private final JLabel totalValue = new JLabel("0.00", SwingConstants.RIGHT);

    public OrderPanel() {
        setLayout(new BorderLayout(16, 0));
        setBackground(Theme.BG);
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        add(buildMenuCard(), BorderLayout.CENTER);
        add(buildOrderCard(), BorderLayout.EAST);
        refresh();
    }

    // ---------- left: menu ----------
    private JPanel buildMenuCard() {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 10));

        JPanel top = new JPanel(new GridLayout(2, 1, 0, 8));
        top.setOpaque(false);
        top.add(Theme.label("Menu", Theme.HEADING, Theme.TEXT));
        JPanel searchRow = new JPanel(new BorderLayout(8, 0));
        searchRow.setOpaque(false);
        searchRow.add(Theme.label("Search:", Theme.BASE, Theme.MUTED), BorderLayout.WEST);
        Theme.styleField(searchField);
        searchRow.add(searchField, BorderLayout.CENTER);
        top.add(searchRow);
        card.add(top, BorderLayout.NORTH);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });

        menuTable.setRowSorter(sorter);
        Theme.styleTable(menuTable);
        menuTable.getColumnModel().getColumn(0).setMaxWidth(55);
        Theme.moneyColumns(menuTable, 3);
        menuTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    addSelected();
                }
            }
        });
        card.add(Theme.scroll(menuTable), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bottom.setOpaque(false);
        bottom.add(Theme.label("Quantity:", Theme.BASE, Theme.TEXT));
        qtySpinner.setPreferredSize(new Dimension(70, 34));
        bottom.add(qtySpinner);
        JButton add = Theme.button("Add to order");
        add.addActionListener(e -> addSelected());
        bottom.add(add);
        bottom.add(Theme.label("(or double-click an item)", Theme.BASE, Theme.MUTED));
        card.add(bottom, BorderLayout.SOUTH);
        return card;
    }

    private void applyFilter() {
        String text = searchField.getText().trim();
        if (text.isEmpty()) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
        }
    }

    // ---------- right: current order ----------
    private JPanel buildOrderCard() {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setPreferredSize(new Dimension(450, 0));

        JPanel top = new JPanel(new GridLayout(2, 1, 0, 8));
        top.setOpaque(false);
        top.add(Theme.label("Current order", Theme.HEADING, Theme.TEXT));
        JPanel tableRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        tableRow.setOpaque(false);
        tableRow.add(Theme.label("Table no:", Theme.BASE, Theme.TEXT));
        tableSpinner.setPreferredSize(new Dimension(70, 34));
        tableSpinner.addChangeListener(e -> updateTotals());
        tableRow.add(tableSpinner);
        top.add(tableRow);
        card.add(top, BorderLayout.NORTH);

        Theme.styleTable(orderTable);
        Theme.alignRight(orderTable, 1);
        Theme.moneyColumns(orderTable, 2, 3);
        orderTable.getColumnModel().getColumn(1).setMaxWidth(55);
        card.add(Theme.scroll(orderTable), BorderLayout.CENTER);

        JPanel totals = new JPanel(new GridLayout(4, 2, 0, 4));
        totals.setOpaque(false);
        addTotalRow(totals, "Subtotal", subtotalValue, false);
        addTotalRow(totals, "Discount (10% above Rs.1000)", discountValue, false);
        addTotalRow(totals, "GST (5%)", gstValue, false);
        addTotalRow(totals, "Grand total (Rs.)", totalValue, true);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        JButton remove = Theme.secondaryButton("Remove");
        remove.addActionListener(e -> removeSelected());
        JButton clear = Theme.secondaryButton("Clear");
        clear.addActionListener(e -> {
            orderItems.clear();
            refreshOrderTable();
        });
        JButton generate = Theme.button("Generate bill");
        generate.addActionListener(e -> generateBill());
        buttons.add(remove);
        buttons.add(clear);
        buttons.add(generate);

        JPanel south = new JPanel(new BorderLayout(0, 12));
        south.setOpaque(false);
        south.add(totals, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.SOUTH);
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    private void addTotalRow(JPanel panel, String text, JLabel value, boolean emphasised) {
        Font font = emphasised ? Theme.HEADING : Theme.BASE;
        panel.add(Theme.label(text, font, Theme.TEXT));
        value.setFont(font);
        value.setForeground(emphasised ? Theme.PRIMARY : Theme.TEXT);
        panel.add(value);
    }

    // ---------- actions ----------
    private void addSelected() {
        int viewRow = menuTable.getSelectedRow();
        if (viewRow < 0) {
            Theme.showInfo(this, "Select a menu item first.");
            return;
        }
        MenuItem item = menuItems.get(menuTable.convertRowIndexToModel(viewRow));
        int qty = (Integer) qtySpinner.getValue();

        boolean found = false;
        for (int i = 0; i < orderItems.size(); i++) {
            if (orderItems.get(i).getMenuItem().getId() == item.getId()) {
                orderItems.set(i, new OrderItem(item, orderItems.get(i).getQuantity() + qty));
                found = true;
                break;
            }
        }
        if (!found) {
            orderItems.add(new OrderItem(item, qty));
        }
        qtySpinner.setValue(1);
        refreshOrderTable();
    }

    private void removeSelected() {
        int row = orderTable.getSelectedRow();
        if (row < 0) {
            Theme.showInfo(this, "Select an item in the order to remove.");
            return;
        }
        orderItems.remove(row);
        refreshOrderTable();
    }

    private void refreshOrderTable() {
        orderModel.setRowCount(0);
        for (OrderItem oi : orderItems) {
            orderModel.addRow(new Object[]{
                    oi.getMenuItem().getName(),
                    oi.getQuantity(),
                    oi.getMenuItem().getPrice(),
                    oi.getLineTotal()});
        }
        updateTotals();
    }

    private void updateTotals() {
        if (orderItems.isEmpty()) {
            subtotalValue.setText("0.00");
            discountValue.setText("0.00");
            gstValue.setText("0.00");
            totalValue.setText("0.00");
            return;
        }
        Bill preview = new Bill((Integer) tableSpinner.getValue(), orderItems);
        subtotalValue.setText(Theme.money(preview.getSubtotal()));
        discountValue.setText("-" + Theme.money(preview.getDiscount()));
        gstValue.setText(Theme.money(preview.getTax()));
        totalValue.setText(Theme.money(preview.getTotal()));
    }

    private void generateBill() {
        if (orderItems.isEmpty()) {
            Theme.showInfo(this, "Add at least one item to the order.");
            return;
        }
        int tableNo = (Integer) tableSpinner.getValue();
        Bill bill = new Bill(tableNo, new ArrayList<>(orderItems));
        int answer = JOptionPane.showConfirmDialog(this,
                "Generate bill for Rs." + Theme.money(bill.getTotal()) + " (Table " + tableNo + ")?",
                "Confirm", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            orderDAO.saveBill(bill);
            orderItems.clear();
            refreshOrderTable();
            BillDialog.show(this, bill);
        } catch (Exception ex) {
            Theme.showError(this, "Could not save the bill: " + ex.getMessage());
        }
    }

    @Override
    public void refresh() {
        try {
            menuItems = menuDAO.getAllItems();
            menuModel.setRowCount(0);
            for (MenuItem m : menuItems) {
                menuModel.addRow(new Object[]{m.getId(), m.getName(), m.getCategory(), m.getPrice()});
            }
        } catch (Exception ex) {
            Theme.showError(this, "Could not load the menu: " + ex.getMessage());
        }
    }
}
