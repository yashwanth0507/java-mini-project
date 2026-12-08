import dao.MenuDAO;
import dao.OrderDAO;
import dao.ReportDAO;
import dao.UserDAO;
import model.Bill;
import model.MenuItem;
import model.OrderItem;
import model.User;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    private static final Scanner sc = new Scanner(System.in);
    private static final MenuDAO menuDAO = new MenuDAO();
    private static final OrderDAO orderDAO = new OrderDAO();
    private static final ReportDAO reportDAO = new ReportDAO();

    public static void main(String[] args) {
        System.out.println("===== RESTAURANT BILLING SYSTEM =====");
        User user = login();
        if (user == null) {
            System.out.println("Too many failed attempts. Exiting.");
            return;
        }
        System.out.println("\nWelcome, " + user.getUsername() + " (" + user.getRole() + ")");
        if (user.isAdmin()) {
            adminMenu();
        } else {
            cashierMenu();
        }
        System.out.println("Goodbye!");
    }

    // ---------- Login ----------
    private static User login() {
        UserDAO userDAO = new UserDAO();
        for (int attempt = 1; attempt <= 3; attempt++) {
            System.out.print("Username: ");
            String username = sc.nextLine().trim();
            System.out.print("Password: ");
            String password = sc.nextLine().trim();
            try {
                User user = userDAO.login(username, password);
                if (user != null) return user;
                System.out.println("Invalid credentials. Attempts left: " + (3 - attempt));
            } catch (Exception e) {
                System.out.println("Database error: " + e.getMessage());
                return null;
            }
        }
        return null;
    }

    // ---------- Admin ----------
    private static void adminMenu() {
        while (true) {
            System.out.println("\n--- ADMIN MENU ---");
            System.out.println("1. View menu");
            System.out.println("2. Add item");
            System.out.println("3. Update item");
            System.out.println("4. Delete item");
            System.out.println("5. New order / billing");
            System.out.println("6. Bill history & reports");
            System.out.println("0. Logout");
            int choice = readInt("Choice: ");
            try {
                switch (choice) {
                    case 1: viewMenu(); break;
                    case 2: addItem(); break;
                    case 3: updateItem(); break;
                    case 4: deleteItem(); break;
                    case 5: newOrder(); break;
                    case 6: reportsMenu(); break;
                    case 0: return;
                    default: System.out.println("Invalid choice.");
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    // ---------- Cashier ----------
    private static void cashierMenu() {
        while (true) {
            System.out.println("\n--- CASHIER MENU ---");
            System.out.println("1. View menu");
            System.out.println("2. New order / billing");
            System.out.println("3. Find a bill by number");
            System.out.println("0. Logout");
            int choice = readInt("Choice: ");
            try {
                switch (choice) {
                    case 1: viewMenu(); break;
                    case 2: newOrder(); break;
                    case 3: findBill(); break;
                    case 0: return;
                    default: System.out.println("Invalid choice.");
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    // ---------- Order and billing ----------
    private static void newOrder() throws Exception {
        int tableNo = readInt("Table number: ");
        if (tableNo <= 0) {
            System.out.println("Invalid table number.");
            return;
        }

        List<OrderItem> items = new ArrayList<>();
        viewMenu();

        while (true) {
            int id = readInt("\nItem ID to add (0 to finish): ");
            if (id == 0) break;

            MenuItem item = menuDAO.getById(id);
            if (item == null) {
                System.out.println("No item with that ID.");
                continue;
            }
            int qty = readInt("Quantity: ");
            if (qty <= 0) {
                System.out.println("Quantity must be at least 1.");
                continue;
            }

            // If the item is already in the order, increase its quantity
            boolean found = false;
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).getMenuItem().getId() == id) {
                    items.set(i, new OrderItem(item, items.get(i).getQuantity() + qty));
                    found = true;
                    break;
                }
            }
            if (!found) {
                items.add(new OrderItem(item, qty));
            }
            System.out.println(item.getName() + " x" + qty + " added.");
        }

        if (items.isEmpty()) {
            System.out.println("No items selected. Order cancelled.");
            return;
        }

        Bill bill = new Bill(tableNo, items);
        System.out.print("Generate bill for Rs." + bill.getTotal() + " ? (y/n): ");
        String confirm = sc.nextLine().trim();
        if (!confirm.equalsIgnoreCase("y")) {
            System.out.println("Order cancelled.");
            return;
        }

        orderDAO.saveBill(bill);
        bill.print();
    }

    // ---------- Bill history and reports ----------
    private static void reportsMenu() throws Exception {
        while (true) {
            System.out.println("\n--- BILL HISTORY & REPORTS ---");
            System.out.println("1. Find a bill by number");
            System.out.println("2. List bills for a date");
            System.out.println("3. Daily sales report");
            System.out.println("4. Monthly sales report");
            System.out.println("5. Best-selling items");
            System.out.println("0. Back");
            int choice = readInt("Choice: ");
            switch (choice) {
                case 1: findBill(); break;
                case 2: listBillsForDate(); break;
                case 3: dailyReport(); break;
                case 4: monthlyReport(); break;
                case 5: bestSellers(); break;
                case 0: return;
                default: System.out.println("Invalid choice.");
            }
        }
    }

    private static void findBill() throws Exception {
        int billId = readInt("Bill number: ");
        Bill bill = reportDAO.getBillById(billId);
        if (bill == null) {
            System.out.println("No bill with that number.");
        } else {
            bill.print();
        }
    }

    private static void listBillsForDate() throws Exception {
        LocalDate date = readDate();
        if (date == null) return;
        List<String> rows = reportDAO.getBillsByDate(date);
        if (rows.isEmpty()) {
            System.out.println("No bills on " + date + ".");
            return;
        }
        System.out.println("\nBills on " + date);
        System.out.printf("%-8s %-7s %-8s %10s%n", "Bill No", "Table", "Time", "Total");
        for (String row : rows) {
            System.out.println(row);
        }
    }

    private static void dailyReport() throws Exception {
        LocalDate date = readDate();
        if (date == null) return;
        System.out.println("\nDAILY SALES REPORT - " + date);
        printSummary(reportDAO.getDailySummary(date));
    }

    private static void monthlyReport() throws Exception {
        int year = readInt("Year (e.g. 2026): ");
        int month = readInt("Month (1-12): ");
        if (month < 1 || month > 12 || year < 2000) {
            System.out.println("Invalid year or month.");
            return;
        }
        System.out.println("\nMONTHLY SALES REPORT - " + String.format("%02d", month) + "/" + year);
        printSummary(reportDAO.getMonthlySummary(year, month));
    }

    private static void printSummary(double[] s) {
        System.out.println("-".repeat(34));
        System.out.printf("Bills issued       : %d%n", (int) s[0]);
        System.out.printf("Total sales (Rs.)  : %.2f%n", s[1]);
        System.out.printf("Discounts given    : %.2f%n", s[2]);
        System.out.printf("GST collected      : %.2f%n", s[3]);
        System.out.println("-".repeat(34));
    }

    private static void bestSellers() throws Exception {
        List<String> rows = reportDAO.getBestSellers(5);
        if (rows.isEmpty()) {
            System.out.println("No sales yet.");
            return;
        }
        System.out.println("\nTOP 5 BEST-SELLING ITEMS");
        System.out.printf("%-5s %-25s %8s %12s%n", "Rank", "Item", "Qty sold", "Revenue");
        for (String row : rows) {
            System.out.println(row);
        }
    }

    // ---------- Menu operations ----------
    private static void viewMenu() throws Exception {
        System.out.println("\nID   Name                      Category        Price");
        for (MenuItem item : menuDAO.getAllItems()) {
            System.out.println(item);
        }
    }

    private static void addItem() throws Exception {
        System.out.print("Name: ");
        String name = sc.nextLine().trim();
        System.out.print("Category: ");
        String category = sc.nextLine().trim();
        double price = readDouble("Price: ");
        if (name.isEmpty() || category.isEmpty() || price <= 0) {
            System.out.println("Invalid input. Item not added.");
            return;
        }
        System.out.println(menuDAO.addItem(new MenuItem(name, category, price)) ? "Item added." : "Failed.");
    }

    private static void updateItem() throws Exception {
        int id = readInt("Item ID to update: ");
        MenuItem item = menuDAO.getById(id);
        if (item == null) {
            System.out.println("No item with that ID.");
            return;
        }
        System.out.print("New name (" + item.getName() + "), Enter to keep: ");
        String name = sc.nextLine().trim();
        System.out.print("New category (" + item.getCategory() + "), Enter to keep: ");
        String category = sc.nextLine().trim();
        System.out.print("New price (" + item.getPrice() + "), Enter to keep: ");
        String priceText = sc.nextLine().trim();

        if (!name.isEmpty()) item.setName(name);
        if (!category.isEmpty()) item.setCategory(category);
        if (!priceText.isEmpty()) {
            try {
                item.setPrice(Double.parseDouble(priceText));
            } catch (NumberFormatException e) {
                System.out.println("Invalid price. Keeping the old one.");
            }
        }
        System.out.println(menuDAO.updateItem(item) ? "Item updated." : "Failed.");
    }

    private static void deleteItem() throws Exception {
        int id = readInt("Item ID to delete: ");
        try {
            System.out.println(menuDAO.deleteItem(id) ? "Item deleted." : "No item with that ID.");
        } catch (java.sql.SQLException e) {
            System.out.println("Cannot delete: this item is used in existing orders.");
        }
    }

    // ---------- Input helpers ----------
    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(sc.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }

    private static double readDouble(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Double.parseDouble(sc.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid amount.");
            }
        }
    }

    // Enter alone means today; returns null if the text is not a valid date
    private static LocalDate readDate() {
        System.out.print("Date (yyyy-MM-dd, Enter for today): ");
        String text = sc.nextLine().trim();
        if (text.isEmpty()) return LocalDate.now();
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            System.out.println("Invalid date. Use the format yyyy-MM-dd, e.g. 2026-12-05.");
            return null;
        }
    }
}