package gui;

import dao.MenuDAO;
import model.MenuItem;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class MenuPanel extends JPanel implements Refreshable {
    private final MenuDAO menuDAO = new MenuDAO();
    private List<MenuItem> items = new ArrayList<>();

    private final DefaultTableModel model = Theme.model("ID", "Name", "Category", "Price");
    private final JTable table = new JTable(model);
    private final JTextField nameField = new JTextField();
    private final JTextField categoryField = new JTextField();
    private final JTextField priceField = new JTextField();

    public MenuPanel() {
        setLayout(new BorderLayout(16, 0));
        setBackground(Theme.BG);
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        // Left: table
        JPanel tableCard = Theme.card();
        tableCard.setLayout(new BorderLayout(0, 10));
        tableCard.add(Theme.label("Menu items", Theme.HEADING, Theme.TEXT), BorderLayout.NORTH);
        table.setAutoCreateRowSorter(true);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setMaxWidth(55);
        Theme.moneyColumns(table, 3);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            int row = table.getSelectedRow();
            if (row >= 0) {
                MenuItem m = items.get(table.convertRowIndexToModel(row));
                nameField.setText(m.getName());
                categoryField.setText(m.getCategory());
                priceField.setText(Theme.money(m.getPrice()));
            }
        });
        tableCard.add(Theme.scroll(table), BorderLayout.CENTER);
        add(tableCard, BorderLayout.CENTER);

        // Right: form
        JPanel formCard = Theme.card();
        formCard.setLayout(new BorderLayout());
        formCard.setPreferredSize(new Dimension(320, 0));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        int row = 0;
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        g.gridy = row++;
        g.insets = new Insets(0, 0, 4, 0);
        form.add(Theme.label("Item details", Theme.HEADING, Theme.TEXT), g);
        g.gridy = row++;
        g.insets = new Insets(0, 0, 16, 0);
        form.add(Theme.label("Select a row to edit it", Theme.BASE, Theme.MUTED), g);

        Theme.styleField(nameField);
        Theme.styleField(categoryField);
        Theme.styleField(priceField);
        row = addLabeled(form, row, "Name", nameField);
        row = addLabeled(form, row, "Category", categoryField);
        row = addLabeled(form, row, "Price (Rs.)", priceField);

        JButton add = Theme.button("Add new item");
        add.addActionListener(e -> addItem());
        JButton update = Theme.secondaryButton("Update selected");
        update.addActionListener(e -> updateItem());
        JButton delete = Theme.dangerButton("Delete selected");
        delete.addActionListener(e -> deleteItem());
        JButton clear = Theme.secondaryButton("Clear form");
        clear.addActionListener(e -> clearForm());
        row = addButton(form, row, add);
        row = addButton(form, row, update);
        row = addButton(form, row, delete);
        addButton(form, row, clear);

        formCard.add(form, BorderLayout.NORTH);
        add(formCard, BorderLayout.EAST);
        refresh();
    }

    private static int addLabeled(JPanel form, int row, String text, JComponent field) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        g.gridy = row++;
        g.insets = new Insets(0, 0, 4, 0);
        form.add(Theme.label(text, Theme.BOLD, Theme.TEXT), g);
        g.gridy = row++;
        g.insets = new Insets(0, 0, 12, 0);
        form.add(field, g);
        return row;
    }

    private static int addButton(JPanel form, int row, JButton button) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridy = row++;
        g.insets = new Insets(0, 0, 8, 0);
        form.add(button, g);
        return row;
    }

    // Returns null when the price is missing, not a number, or not above zero
    private Double parsePrice() {
        try {
            double v = Double.parseDouble(priceField.getText().trim());
            return v > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void addItem() {
        String name = nameField.getText().trim();
        String category = categoryField.getText().trim();
        Double price = parsePrice();
        if (name.isEmpty() || category.isEmpty() || price == null) {
            Theme.showInfo(this, "Enter a name, a category and a price greater than 0.");
            return;
        }
        try {
            menuDAO.addItem(new MenuItem(name, category, price));
            clearForm();
            refresh();
        } catch (Exception ex) {
            Theme.showError(this, "Could not add the item: " + ex.getMessage());
        }
    }

    private void updateItem() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Theme.showInfo(this, "Select an item in the table to update.");
            return;
        }
        String name = nameField.getText().trim();
        String category = categoryField.getText().trim();
        Double price = parsePrice();
        if (name.isEmpty() || category.isEmpty() || price == null) {
            Theme.showInfo(this, "Enter a name, a category and a price greater than 0.");
            return;
        }
        MenuItem item = items.get(table.convertRowIndexToModel(row));
        item.setName(name);
        item.setCategory(category);
        item.setPrice(price);
        try {
            menuDAO.updateItem(item);
            refresh();
        } catch (Exception ex) {
            Theme.showError(this, "Could not update the item: " + ex.getMessage());
        }
    }

    private void deleteItem() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Theme.showInfo(this, "Select an item in the table to delete.");
            return;
        }
        MenuItem item = items.get(table.convertRowIndexToModel(row));
        int answer = JOptionPane.showConfirmDialog(this,
                "Delete \"" + item.getName() + "\"?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            menuDAO.deleteItem(item.getId());
            clearForm();
            refresh();
        } catch (java.sql.SQLException ex) {
            Theme.showError(this, "This item is used in existing bills, so it cannot be deleted.");
        }
    }

    private void clearForm() {
        nameField.setText("");
        categoryField.setText("");
        priceField.setText("");
        table.clearSelection();
    }

    @Override
    public void refresh() {
        try {
            items = menuDAO.getAllItems();
            model.setRowCount(0);
            for (MenuItem m : items) {
                model.addRow(new Object[]{m.getId(), m.getName(), m.getCategory(), m.getPrice()});
            }
        } catch (Exception ex) {
            Theme.showError(this, "Could not load the menu: " + ex.getMessage());
        }
    }
}
