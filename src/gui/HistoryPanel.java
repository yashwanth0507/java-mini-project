package gui;

import dao.ReportDAO;
import model.Bill;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public class HistoryPanel extends JPanel implements Refreshable {
    private final ReportDAO reportDAO = new ReportDAO();

    private final JTextField billField = new JTextField(8);
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 10);
    private final DefaultTableModel model = Theme.model("Bill No", "Table", "Time", "Total");
    private final JTable table = new JTable(model);
    private final JLabel summaryLabel = Theme.label(" ", Theme.BASE, Theme.MUTED);

    public HistoryPanel() {
        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG);
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        // Top: search controls
        JPanel controls = Theme.card();
        controls.setLayout(new GridLayout(2, 1, 0, 10));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        row1.setOpaque(false);
        row1.add(Theme.label("Find by bill number:", Theme.BOLD, Theme.TEXT));
        Theme.styleField(billField);
        row1.add(billField);
        JButton find = Theme.button("Find bill");
        find.addActionListener(e -> findBill());
        row1.add(find);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        row2.setOpaque(false);
        row2.add(Theme.label("Bills on date (yyyy-MM-dd):", Theme.BOLD, Theme.TEXT));
        Theme.styleField(dateField);
        row2.add(dateField);
        JButton show = Theme.button("Show bills");
        show.addActionListener(e -> loadBills(true));
        row2.add(show);

        controls.add(row1);
        controls.add(row2);
        add(controls, BorderLayout.NORTH);

        // Centre: bills table
        JPanel tableCard = Theme.card();
        tableCard.setLayout(new BorderLayout(0, 10));
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Theme.label("Bills", Theme.HEADING, Theme.TEXT), BorderLayout.WEST);
        head.add(summaryLabel, BorderLayout.EAST);
        tableCard.add(head, BorderLayout.NORTH);

        table.setAutoCreateRowSorter(true);
        Theme.styleTable(table);
        Theme.moneyColumns(table, 3);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    viewSelected();
                }
            }
        });
        tableCard.add(Theme.scroll(table), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bottom.setOpaque(false);
        JButton view = Theme.button("View selected bill");
        view.addActionListener(e -> viewSelected());
        bottom.add(view);
        bottom.add(Theme.label("(or double-click a row)", Theme.BASE, Theme.MUTED));
        tableCard.add(bottom, BorderLayout.SOUTH);
        add(tableCard, BorderLayout.CENTER);

        loadBills(false);
    }

    private void findBill() {
        int id;
        try {
            id = Integer.parseInt(billField.getText().trim());
        } catch (NumberFormatException e) {
            Theme.showInfo(this, "Enter a valid bill number.");
            return;
        }
        showBill(id);
    }

    private void showBill(int id) {
        try {
            Bill bill = reportDAO.getBillById(id);
            if (bill == null) {
                Theme.showInfo(this, "No bill with number " + id + ".");
            } else {
                BillDialog.show(this, bill);
            }
        } catch (Exception ex) {
            Theme.showError(this, "Could not load the bill: " + ex.getMessage());
        }
    }

    private void viewSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Theme.showInfo(this, "Select a bill in the table first.");
            return;
        }
        int id = (Integer) model.getValueAt(table.convertRowIndexToModel(row), 0);
        showBill(id);
    }

    private void loadBills(boolean showErrors) {
        LocalDate date;
        try {
            date = LocalDate.parse(dateField.getText().trim());
        } catch (DateTimeParseException e) {
            if (showErrors) {
                Theme.showInfo(this, "Use the date format yyyy-MM-dd, for example 2026-12-05.");
            }
            return;
        }
        try {
            List<Object[]> rows = reportDAO.getBillRowsByDate(date);
            model.setRowCount(0);
            double sum = 0;
            for (Object[] r : rows) {
                model.addRow(r);
                sum += (Double) r[3];
            }
            summaryLabel.setText(rows.size() + " bill(s) on " + date + "   |   Total Rs." + Theme.money(sum));
        } catch (Exception ex) {
            Theme.showError(this, "Could not load the bills: " + ex.getMessage());
        }
    }

    @Override
    public void refresh() {
        loadBills(false);
    }
}
