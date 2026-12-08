package model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class Bill {
    public static final double GST_RATE = 0.18;           // 18% GST
    public static final double DISCOUNT_THRESHOLD = 1000; // discount applies above this subtotal
    public static final double DISCOUNT_RATE = 0.10;      // 10% discount

    private int billId;
    private int orderId;
    private final int tableNo;
    private final List<OrderItem> items;
    private final double subtotal;
    private final double discount;
    private final double tax;
    private final double total;
    private final LocalDateTime date;

    // Used when creating a new bill: totals are calculated here
    public Bill(int tableNo, List<OrderItem> items) {
        this.tableNo = tableNo;
        this.items = items;
        this.date = LocalDateTime.now();

        double sub = 0;
        for (OrderItem oi : items) {
            sub += oi.getLineTotal();
        }
        this.subtotal = round(sub);
        this.discount = subtotal > DISCOUNT_THRESHOLD ? round(subtotal * DISCOUNT_RATE) : 0;
        this.tax = round((subtotal - discount) * GST_RATE);   // GST on the discounted amount
        this.total = round(subtotal - discount + tax);
    }

    // Used when loading an old bill from the database: totals are the stored values
    public Bill(int billId, int orderId, int tableNo, List<OrderItem> items,
                double subtotal, double discount, double tax, double total, LocalDateTime date) {
        this.billId = billId;
        this.orderId = orderId;
        this.tableNo = tableNo;
        this.items = items;
        this.subtotal = subtotal;
        this.discount = discount;
        this.tax = tax;
        this.total = total;
        this.date = date;
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    public int getBillId() { return billId; }
    public int getOrderId() { return orderId; }
    public int getTableNo() { return tableNo; }
    public List<OrderItem> getItems() { return items; }
    public double getSubtotal() { return subtotal; }
    public double getDiscount() { return discount; }
    public double getTax() { return tax; }
    public double getTotal() { return total; }

    public void setBillId(int billId) { this.billId = billId; }
    public void setOrderId(int orderId) { this.orderId = orderId; }

    // The bill as plain text (used by the console print, the Swing app and the web app)
    public String toText() {
        String line = "-".repeat(46);
        String dbl = "=".repeat(46);

        // The GST percentage is worked out from the saved amounts, so bills issued
        // at an older rate (for example 5%) still print the rate they were charged at
        double taxable = subtotal - discount;
        int gstPercent = taxable > 0 ? (int) Math.round(tax / taxable * 100) : 0;

        StringBuilder sb = new StringBuilder();
        sb.append(dbl).append("\n");
        sb.append("            RESTAURANT BILL\n");
        sb.append(dbl).append("\n");
        sb.append("Bill No : ").append(billId).append("    Table : ").append(tableNo).append("\n");
        sb.append("Date    : ").append(date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"))).append("\n");
        sb.append(line).append("\n");
        sb.append(String.format("%-20s %4s %9s %9s\n", "Item", "Qty", "Price", "Amount"));
        sb.append(line).append("\n");
        for (OrderItem oi : items) {
            String name = oi.getMenuItem().getName();
            if (name.length() > 20) name = name.substring(0, 20);
            sb.append(String.format("%-20s %4d %9.2f %9.2f\n", name, oi.getQuantity(),
                    oi.getMenuItem().getPrice(), oi.getLineTotal()));
        }
        sb.append(line).append("\n");
        sb.append(String.format("%-35s %10.2f\n", "Subtotal", subtotal));
        if (discount > 0) {
            sb.append(String.format("%-35s %10.2f\n", "Discount (10%)", -discount));
        }
        sb.append(String.format("%-35s %10.2f\n", "GST (" + gstPercent + "%)", tax));
        sb.append(line).append("\n");
        sb.append(String.format("%-35s %10.2f\n", "GRAND TOTAL (Rs.)", total));
        sb.append(dbl).append("\n");
        sb.append("        Thank you! Visit again.\n");
        sb.append(dbl).append("\n");
        return sb.toString();
    }

    public void print() {
        System.out.println();
        System.out.print(toText());
    }
}
