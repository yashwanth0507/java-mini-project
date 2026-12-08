package gui;

import dao.ReportDAO;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public class ReportsPanel extends JPanel implements Refreshable {
    private final ReportDAO reportDAO = new ReportDAO();

    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 10);
    private final JSpinner yearSpinner = new JSpinner(
            new SpinnerNumberModel(LocalDate.now().getYear(), 2000, 2100, 1));
    private final JSpinner monthSpinner = new JSpinner(
            new SpinnerNumberModel(LocalDate.now().getMonthValue(), 1, 12, 1));

    private final JLabel reportTitle = Theme.label("Report", Theme.HEADING, Theme.TEXT);
    private final JLabel billsValue = valueLabel();
    private final JLabel salesValue = valueLabel();
    private final JLabel discountValue = valueLabel();
    private final JLabel gstValue = valueLabel();

    private final DefaultTableModel bestModel = Theme.model("Rank", "Item", "Qty sold", "Revenue");
    private final JTable bestTable = new JTable(bestModel);

    // Remembers which report is on screen so it can be reloaded when the tab is reopened
    private Runnable lastReport;

    public ReportsPanel() {
        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG);
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        // Controls
        JPanel controls = Theme.card();
        controls.setLayout(new GridLayout(2, 1, 0, 10));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        row1.setOpaque(false);
        row1.add(Theme.label("Daily report - date (yyyy-MM-dd):", Theme.BOLD, Theme.TEXT));
        Theme.styleField(dateField);
        row1.add(dateField);
        JButton daily = Theme.button("Show daily report");
        daily.addActionListener(e -> showDaily());
        row1.add(daily);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        row2.setOpaque(false);
        row2.add(Theme.label("Monthly report - year:", Theme.BOLD, Theme.TEXT));
        yearSpinner.setEditor(new JSpinner.NumberEditor(yearSpinner, "#"));
        yearSpinner.setPreferredSize(new Dimension(80, 34));
        row2.add(yearSpinner);
        row2.add(Theme.label("month:", Theme.BOLD, Theme.TEXT));
        monthSpinner.setPreferredSize(new Dimension(60, 34));
        row2.add(monthSpinner);
        JButton monthly = Theme.button("Show monthly report");
        monthly.addActionListener(e -> showMonthly());
        row2.add(monthly);

        controls.add(row1);
        controls.add(row2);

        // Summary cards
        JPanel stats = new JPanel(new GridLayout(1, 4, 12, 0));
        stats.setOpaque(false);
        stats.add(statCard("Bills issued", billsValue));
        stats.add(statCard("Total sales (Rs.)", salesValue));
        stats.add(statCard("Discounts given (Rs.)", discountValue));
        stats.add(statCard("GST collected (Rs.)", gstValue));

        JPanel statsWrap = new JPanel(new BorderLayout(0, 8));
        statsWrap.setOpaque(false);
        statsWrap.add(reportTitle, BorderLayout.NORTH);
        statsWrap.add(stats, BorderLayout.CENTER);

        JPanel north = new JPanel(new BorderLayout(0, 14));
        north.setOpaque(false);
        north.add(controls, BorderLayout.NORTH);
        north.add(statsWrap, BorderLayout.CENTER);
        add(north, BorderLayout.NORTH);

        // Best sellers
        JPanel bestCard = Theme.card();
        bestCard.setLayout(new BorderLayout(0, 10));
        bestCard.add(Theme.label("Best-selling items", Theme.HEADING, Theme.TEXT), BorderLayout.NORTH);
        Theme.styleTable(bestTable);
        bestTable.getColumnModel().getColumn(0).setMaxWidth(70);
        Theme.alignRight(bestTable, 2);
        Theme.moneyColumns(bestTable, 3);
        bestCard.add(Theme.scroll(bestTable), BorderLayout.CENTER);
        add(bestCard, BorderLayout.CENTER);

        lastReport = () -> loadDaily(LocalDate.now());
        refresh();
    }

    private static JLabel valueLabel() {
        return Theme.label("0", Theme.BIG, Theme.PRIMARY);
    }

    private static JPanel statCard(String title, JLabel value) {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 4));
        card.add(Theme.label(title, Theme.BASE, Theme.MUTED), BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private void showDaily() {
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(dateField.getText().trim());
        } catch (DateTimeParseException e) {
            Theme.showInfo(this, "Use the date format yyyy-MM-dd, for example 2026-12-05.");
            return;
        }
        final LocalDate day = parsed;
        lastReport = () -> loadDaily(day);
        lastReport.run();
    }

    private void showMonthly() {
        final int year = (Integer) yearSpinner.getValue();
        final int month = (Integer) monthSpinner.getValue();
        lastReport = () -> loadMonthly(year, month);
        lastReport.run();
    }

    private void loadDaily(LocalDate date) {
        try {
            showSummary("Daily report: " + date, reportDAO.getDailySummary(date));
        } catch (Exception ex) {
            Theme.showError(this, "Could not load the report: " + ex.getMessage());
        }
    }

    private void loadMonthly(int year, int month) {
        try {
            showSummary("Monthly report: " + String.format("%02d", month) + "/" + year,
                    reportDAO.getMonthlySummary(year, month));
        } catch (Exception ex) {
            Theme.showError(this, "Could not load the report: " + ex.getMessage());
        }
    }

    private void showSummary(String title, double[] s) {
        reportTitle.setText(title);
        billsValue.setText(String.valueOf((int) s[0]));
        salesValue.setText(Theme.money(s[1]));
        discountValue.setText(Theme.money(s[2]));
        gstValue.setText(Theme.money(s[3]));
    }

    private void loadBestSellers() {
        try {
            List<Object[]> rows = reportDAO.getBestSellerRows(10);
            bestModel.setRowCount(0);
            for (Object[] r : rows) {
                bestModel.addRow(r);
            }
        } catch (Exception ex) {
            Theme.showError(this, "Could not load best sellers: " + ex.getMessage());
        }
    }

    @Override
    public void refresh() {
        lastReport.run();
        loadBestSellers();
    }
}
