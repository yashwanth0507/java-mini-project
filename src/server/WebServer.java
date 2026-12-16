package server;

import dao.DashboardDAO;
import dao.MenuDAO;
import dao.OrderDAO;
import dao.ReportDAO;
import dao.UserDAO;
import model.Bill;
import model.MenuItem;
import model.OrderItem;
import model.User;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// A small web server (plain sockets, no libraries). Serves the web/ folder and a JSON API.
public class WebServer {
    private static final int PORT =
    Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
    private static final Path WEB_ROOT = Paths.get("web").toAbsolutePath().normalize();

    private static final Map<String, User> sessions = new ConcurrentHashMap<String, User>();
    private static final MenuDAO menuDAO = new MenuDAO();
    private static final UserDAO userDAO = new UserDAO();
    private static final OrderDAO orderDAO = new OrderDAO();
    private static final ReportDAO reportDAO = new ReportDAO();
    private static final DashboardDAO dashboardDAO = new DashboardDAO();

    public static void main(String[] args) throws IOException {
        ServerSocket server;
        try {
            server = new ServerSocket(PORT);
        } catch (BindException e) {
            System.out.println("Port " + PORT + " is already in use. Stop the other copy of this program first.");
            return;
        }

        ExecutorService pool = Executors.newCachedThreadPool();
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        });
        timer.scheduleAtFixedRate(Events::ping, 15, 15, TimeUnit.SECONDS);

        printAddresses();
        while (true) {
            Socket socket = server.accept();
            pool.execute(() -> handle(socket));
        }
    }

    private static void printAddresses() {
        System.out.println("Restaurant Billing web app is running.");
        System.out.println("Open on this laptop  : http://localhost:" + PORT);
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address) {
                        System.out.println("Open on other devices: http://" + a.getHostAddress() + ":" + PORT);
                    }
                }
            }
        } catch (SocketException ignored) {
            // addresses are only a convenience
        }
        boolean found = Files.exists(WEB_ROOT.resolve("index.html"));
        System.out.println("Web files folder     : " + WEB_ROOT + (found ? "" : "   <-- index.html NOT FOUND"));
    }

    // ---------- one connection ----------
    private static void handle(Socket socket) {
        boolean keepOpen = false;
        try {
            socket.setSoTimeout(30000);
            InputStream in = new BufferedInputStream(socket.getInputStream());
            OutputStream out = socket.getOutputStream();
            Request req = readRequest(in);
            if (req == null) {
                return;
            }
            if (req.path.startsWith("/api/")) {
                keepOpen = handleApi(req, out, socket);
            } else {
                serveStatic(req, out);
            }
        } catch (Exception e) {
            // a dropped connection is not an error worth reporting
        } finally {
            if (!keepOpen) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // already closed
                }
            }
        }
    }

    // ---------- request parsing ----------
    private static final class Request {
        String path;
        final Map<String, String> params = new HashMap<String, String>();
        final Map<String, String> headers = new HashMap<String, String>();

        String str(String key) {
            String v = params.get(key);
            return v == null ? "" : v.trim();
        }

        int intVal(String key) {
            try {
                return Integer.parseInt(str(key));
            } catch (NumberFormatException e) {
                throw new ApiException(400, "Invalid value for " + key + ".");
            }
        }

        double dbl(String key) {
            try {
                return Double.parseDouble(str(key));
            } catch (NumberFormatException e) {
                throw new ApiException(400, "Invalid number for " + key + ".");
            }
        }
    }

    private static final class ApiException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final int status;

        ApiException(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    private static Request readRequest(InputStream in) throws IOException {
        String line = readLine(in);
        if (line == null || line.isEmpty()) {
            return null;
        }
        String[] parts = line.split(" ");
        if (parts.length < 2) {
            return null;
        }
        Request r = new Request();
        String target = parts[1];
        int q = target.indexOf('?');
        r.path = decode(q >= 0 ? target.substring(0, q) : target);
        if (q >= 0) {
            parseForm(target.substring(q + 1), r.params);
        }
        String h;
        while ((h = readLine(in)) != null && !h.isEmpty()) {
            int c = h.indexOf(':');
            if (c > 0) {
                r.headers.put(h.substring(0, c).trim().toLowerCase(Locale.ROOT), h.substring(c + 1).trim());
            }
        }
        int len = 0;
        String cl = r.headers.get("content-length");
        if (cl != null) {
            try {
                len = Integer.parseInt(cl);
            } catch (NumberFormatException e) {
                len = 0;
            }
        }
        if (len > 0 && len <= 1000000) {
            byte[] body = in.readNBytes(len);
            parseForm(new String(body, StandardCharsets.UTF_8), r.params);
        }
        return r;
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                sb.append((char) b);
            }
            if (sb.length() > 8192) {
                throw new IOException("Header line too long");
            }
        }
        if (b == -1 && sb.length() == 0) {
            return null;
        }
        return sb.toString();
    }

    private static void parseForm(String s, Map<String, String> out) {
        if (s == null || s.isEmpty()) {
            return;
        }
        for (String pair : s.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String k = decode(eq >= 0 ? pair.substring(0, eq) : pair);
            String v = eq >= 0 ? decode(pair.substring(eq + 1)) : "";
            out.put(k, v);
        }
    }

    private static String decode(String s) {
        try {
            return URLDecoder.decode(s, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return s;
        }
    }

    // ---------- responses ----------
    private static void send(OutputStream out, int status, String contentType, byte[] body) throws IOException {
        String head = "HTTP/1.1 " + status + " " + reason(status) + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        out.flush();
    }

    private static void sendJson(OutputStream out, int status, Object json) throws IOException {
        send(out, status, "application/json; charset=utf-8", json.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String reason(int status) {
        switch (status) {
            case 200: return "OK";
            case 204: return "No Content";
            case 400: return "Bad Request";
            case 401: return "Unauthorized";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 409: return "Conflict";
            case 500: return "Internal Server Error";
            default: return "Status";
        }
    }

    private static String contentType(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }

    private static void serveStatic(Request req, OutputStream out) throws IOException {
        String p = req.path.equals("/") ? "/index.html" : req.path;
        Path file;
        try {
            file = WEB_ROOT.resolve(p.substring(1)).normalize();
        } catch (InvalidPathException e) {
            send(out, 404, "text/plain; charset=utf-8", "Not found".getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (!file.startsWith(WEB_ROOT) || !Files.isRegularFile(file)) {
            if (p.equals("/favicon.ico")) {
                send(out, 204, "image/x-icon", new byte[0]);
            } else {
                send(out, 404, "text/plain; charset=utf-8", "Not found".getBytes(StandardCharsets.UTF_8));
            }
            return;
        }
        send(out, 200, contentType(file.toString()), Files.readAllBytes(file));
    }

    // ---------- API ----------
    // Returns true only when the connection must stay open (live events)
    private static boolean handleApi(Request req, OutputStream out, Socket socket) throws IOException {
        try {
            return route(req, out, socket);
        } catch (ApiException e) {
            sendJson(out, e.status, new Json.Obj().put("error", e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(out, 500, new Json.Obj().put("error", "Server error: " + e.getMessage()));
        }
        return false;
    }

    private static String tokenOf(Request req) {
        String token = req.params.get("token");
        String h = req.headers.get("authorization");
        if (h != null && h.startsWith("Bearer ")) {
            token = h.substring(7).trim();
        }
        return token;
    }

    private static User auth(Request req) {
        String token = tokenOf(req);
        User u = token == null ? null : sessions.get(token);
        if (u == null) {
            throw new ApiException(401, "Please sign in again.");
        }
        return u;
    }

    private static void requireAdmin(User u) {
        if (!u.isAdmin()) {
            throw new ApiException(403, "Admin access is required.");
        }
    }

    private static int tableParam(Request req) {
        int no = req.intVal("no");
        if (!TableState.isValid(no)) {
            throw new ApiException(400, "Table must be between 1 and " + TableState.TABLE_COUNT + ".");
        }
        return no;
    }

    private static Json.Obj ok() {
        return new Json.Obj().put("ok", true);
    }

    private static String rs(double v) {
        return "Rs. " + String.format(Locale.ROOT, "%.2f", v);
    }

    private static boolean route(Request req, OutputStream out, Socket socket) throws Exception {
        String p = req.path;

        // --- no sign-in needed ---
        if (p.equals("/api/login")) {
            User u = userDAO.login(req.str("username"), req.str("password"));
            if (u == null) {
                throw new ApiException(401, "Invalid username or password.");
            }
            String token = UUID.randomUUID().toString();
            sessions.put(token, u);
            sendJson(out, 200, new Json.Obj().put("token", token)
                    .put("username", u.getUsername()).put("role", u.getRole()));
            return false;
        }
        if (p.equals("/api/logout")) {
            String t = tokenOf(req);
            if (t != null) {
                sessions.remove(t);
            }
            sendJson(out, 200, ok());
            return false;
        }

        User user = auth(req);

        // Kitchen accounts may only use the kitchen screen
        if ("KITCHEN".equals(user.getRole())
                && !(p.startsWith("/api/kitchen") || p.equals("/api/events") || p.equals("/api/menu"))) {
            throw new ApiException(403, "Kitchen accounts can only use the kitchen screen.");
        }

        // --- live events ---
        if (p.equals("/api/events")) {
            String head = "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\n"
                    + "Cache-Control: no-cache\r\nConnection: keep-alive\r\n\r\n";
            out.write(head.getBytes(StandardCharsets.ISO_8859_1));
            out.write(": connected\n\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            socket.setSoTimeout(0);
            Events.add(out);
            Events.broadcast("presence");
            return true;
        }

        // --- menu ---
        if (p.equals("/api/menu")) {
            Json.Arr arr = new Json.Arr();
            for (MenuItem m : menuDAO.getAllItems()) {
                arr.add(new Json.Obj().put("id", m.getId()).put("name", m.getName())
                        .put("category", m.getCategory()).put("price", m.getPrice()));
            }
            sendJson(out, 200, arr);
            return false;
        }
        if (p.equals("/api/menu/add")) {
            requireAdmin(user);
            MenuItem item = itemFromRequest(req, 0);
            menuDAO.addItem(item);
            Events.broadcast("menu", user.getUsername() + " added " + item.getName() + " to the menu");
            sendJson(out, 200, ok());
            return false;
        }
        if (p.equals("/api/menu/update")) {
            requireAdmin(user);
            MenuItem item = itemFromRequest(req, req.intVal("id"));
            menuDAO.updateItem(item);
            Events.broadcast("menu", user.getUsername() + " updated " + item.getName());
            sendJson(out, 200, ok());
            return false;
        }
        if (p.equals("/api/menu/delete")) {
            requireAdmin(user);
            try {
                menuDAO.deleteItem(req.intVal("id"));
            } catch (SQLException e) {
                throw new ApiException(409, "This item is used in existing bills, so it cannot be deleted.");
            }
            Events.broadcast("menu", user.getUsername() + " removed a menu item");
            sendJson(out, 200, ok());
            return false;
        }

        // --- tables and open orders ---
        if (p.equals("/api/tables")) {
            Json.Arr arr = new Json.Arr();
            for (int no = 1; no <= TableState.TABLE_COUNT; no++) {
                List<OrderItem> items = TableState.items(no);
                double total = items.isEmpty() ? 0.0 : new Bill(no, items).getTotal();
                int count = 0;
                for (OrderItem oi : items) {
                    count += oi.getQuantity();
                }
                int cooking = Kitchen.count(no, "NEW") + Kitchen.count(no, "PREPARING");
                int ready = Kitchen.count(no, "READY");
                boolean toBill = isServed(no, items);
                arr.add(new Json.Obj().put("no", no).put("occupied", !items.isEmpty())
                        .put("items", count).put("total", total).put("mins", TableState.minutesOpen(no))
                        .put("cooking", cooking).put("ready", ready).put("toBill", toBill));
            }
            sendJson(out, 200, arr);
            return false;
        }
        if (p.equals("/api/table")) {
            sendJson(out, 200, orderJson(tableParam(req)));
            return false;
        }
        if (p.equals("/api/order/add")) {
            int no = tableParam(req);
            int qty = req.intVal("qty");
            if (qty < 1 || qty > 99) {
                throw new ApiException(400, "Quantity must be between 1 and 99.");
            }
            MenuItem item = menuDAO.getById(req.intVal("id"));
            if (item == null) {
                throw new ApiException(404, "That menu item no longer exists.");
            }
            TableState.add(no, item, qty);
            Events.broadcast("tables", user.getUsername() + " added " + qty + " x " + item.getName() + " to table " + no);
            sendJson(out, 200, orderJson(no));
            return false;
        }
        if (p.equals("/api/order/set")) {
            int no = tableParam(req);
            int qty = req.intVal("qty");
            if (qty < 0 || qty > 99) {
                throw new ApiException(400, "Quantity must be between 0 and 99.");
            }
            TableState.setQty(no, req.intVal("id"), qty);
            // If the last item was removed, forget what was sent for this table
            if (TableState.items(no).isEmpty()) {
                Kitchen.closeTable(no);
                Events.broadcast("kitchen");
            }
            Events.broadcast("tables", user.getUsername() + " changed the order for table " + no);
            sendJson(out, 200, orderJson(no));
            return false;
        }
        if (p.equals("/api/order/clear")) {
            int no = tableParam(req);
            TableState.clear(no);
            Kitchen.closeTable(no);
            Events.broadcast("tables", user.getUsername() + " cleared table " + no);
            Events.broadcast("kitchen");
            sendJson(out, 200, orderJson(no));
            return false;
        }

        // --- kitchen ---
        if (p.equals("/api/kitchen")) {
            Json.Arr arr = new Json.Arr();
            for (Kitchen.Ticket t : Kitchen.active()) {
                arr.add(ticketJson(t));
            }
            sendJson(out, 200, arr);
            return false;
        }
        if (p.equals("/api/kitchen/send")) {
            if (!"CASHIER".equals(user.getRole())) {
                throw new ApiException(403, "Only the cashier sends orders to the kitchen.");
            }
            int no = tableParam(req);
            List<OrderItem> items = TableState.items(no);
            if (items.isEmpty()) {
                throw new ApiException(400, "Add items to the order first.");
            }
            Kitchen.Ticket t = Kitchen.send(no, items);
            if (t == null) {
                throw new ApiException(400, "Everything in this order was already sent to the kitchen.");
            }
            Events.broadcast("kitchen", user.getUsername() + " sent table " + no
                    + " to the kitchen (ticket #" + t.id + ")", "new");
            Events.broadcast("tables");
            sendJson(out, 200, ticketJson(t));
            return false;
        }
        if (p.equals("/api/kitchen/status")) {
            int id = req.intVal("id");
            String status = req.str("status");
            if (!(status.equals("PREPARING") || status.equals("READY") || status.equals("SERVED"))) {
                throw new ApiException(400, "Invalid status.");
            }
            Kitchen.Ticket t = Kitchen.setStatus(id, status);
            if (t == null) {
                throw new ApiException(404, "That ticket no longer exists.");
            }
            String msg;
            String kind = null;
            if (status.equals("READY")) {
                msg = "Table " + t.table + " order is ready to serve";
                kind = "ready";
            } else if (status.equals("PREPARING")) {
                msg = "Table " + t.table + " order is being prepared";
            } else {
                msg = "Table " + t.table + " order was served";
                kind = "served";
            }
            Events.broadcast("kitchen", msg, kind);
            Events.broadcast("tables");
            sendJson(out, 200, ok());
            return false;
        }

        // --- bills ---
        if (p.equals("/api/bill/generate")) {
            if (!user.isAdmin()) {
                throw new ApiException(403, "Only the admin can generate the bill.");
            }
            int no = tableParam(req);
            List<OrderItem> current = TableState.items(no);
            if (current.isEmpty()) {
                throw new ApiException(400, "The order for this table is empty.");
            }
            if (!isServed(no, current)) {
                throw new ApiException(409, "The bill can be generated only after the whole order is served.");
            }
            List<OrderItem> items = TableState.take(no);
            Bill bill = new Bill(no, items);
            try {
                orderDAO.saveBill(bill);
            } catch (SQLException e) {
                TableState.restore(no, items);
                throw e;
            }
            Kitchen.closeTable(no);
            Events.broadcast("tables");
            Events.broadcast("kitchen");
            Events.broadcast("bills", user.getUsername() + " billed table " + no
                    + " (Bill #" + bill.getBillId() + ", " + rs(bill.getTotal()) + ")");
            sendJson(out, 200, billJson(bill));
            return false;
        }
        if (p.equals("/api/bill/view")) {
            Bill bill = reportDAO.getBillById(req.intVal("id"));
            if (bill == null) {
                throw new ApiException(404, "No bill with that number.");
            }
            sendJson(out, 200, billJson(bill));
            return false;
        }
        if (p.equals("/api/bills")) {
            String d = req.str("date");
            LocalDate date;
            try {
                date = d.isEmpty() ? LocalDate.now() : LocalDate.parse(d);
            } catch (DateTimeParseException e) {
                throw new ApiException(400, "Invalid date.");
            }
            Json.Arr arr = new Json.Arr();
            double sum = 0;
            for (Object[] r : reportDAO.getBillRowsByDate(date)) {
                arr.add(new Json.Obj().put("id", r[0]).put("table", r[1]).put("time", r[2]).put("total", r[3]));
                sum += (Double) r[3];
            }
            sendJson(out, 200, new Json.Obj().put("date", date.toString()).put("bills", arr).put("total", sum));
            return false;
        }

        // --- interval sales report (admin) ---
        if (p.equals("/api/sales-range")) {
            requireAdmin(user);
            LocalDate from;
            LocalDate to;
            try {
                from = LocalDate.parse(req.str("from"));
                to = LocalDate.parse(req.str("to"));
            } catch (DateTimeParseException e) {
                throw new ApiException(400, "Choose a valid start and end date.");
            }
            if (from.isAfter(to)) {
                throw new ApiException(400, "The start date must be on or before the end date.");
            }
            if (from.plusDays(365).isBefore(to)) {
                throw new ApiException(400, "Choose an interval of 366 days or less.");
            }
            Map<LocalDate, double[]> daily = dashboardDAO.getDailySales(from, to);
            Json.Arr days = new Json.Arr();
            int billCount = 0;
            double sales = 0, discounts = 0, gst = 0;
            for (Map.Entry<LocalDate, double[]> entry : daily.entrySet()) {
                double[] values = entry.getValue();
                billCount += (int) values[0];
                sales += values[1];
                discounts += values[2];
                gst += values[3];
                days.add(new Json.Obj().put("date", entry.getKey().toString())
                        .put("bills", (int) values[0]).put("sales", values[1])
                        .put("discount", values[2]).put("gst", values[3]));
            }
            sendJson(out, 200, new Json.Obj().put("from", from.toString()).put("to", to.toString())
                    .put("days", days).put("bills", billCount).put("sales", sales)
                    .put("discount", discounts).put("gst", gst)
                    .put("average", billCount == 0 ? 0.0 : sales / billCount));
            return false;
        }

        // --- dashboard (admin) ---
        if (p.equals("/api/dashboard")) {
            requireAdmin(user);
            LocalDate today = LocalDate.now();
            double[] s = reportDAO.getDailySummary(today);

            Json.Arr hourly = new Json.Arr();
            for (double h : dashboardDAO.getHourlySales(today)) {
                hourly.add(h);
            }
            Json.Arr week = new Json.Arr();
            for (Map.Entry<LocalDate, Double> e : dashboardDAO.getDailyTotals(today, 7).entrySet()) {
                week.add(new Json.Obj().put("date", e.getKey().toString()).put("total", e.getValue()));
            }
            Json.Arr best = new Json.Arr();
            for (Object[] r : dashboardDAO.getPopularItems(5)) {
                best.add(new Json.Obj().put("rank", r[0]).put("name", r[1]).put("qty", r[2]));
            }
            Json.Arr categories = new Json.Arr();
            for (Object[] r : dashboardDAO.getCategoryUnits(6)) {
                categories.add(new Json.Obj().put("name", r[0]).put("qty", r[1]));
            }
            Json.Arr recent = new Json.Arr();
            for (Object[] r : reportDAO.getRecentActivityRows(8)) {
                int billId = (Integer) r[4];
                recent.add(new Json.Obj().put("orderId", r[0]).put("table", r[1])
                        .put("date", r[2]).put("time", r[3]).put("billId", billId)
                        .put("status", billId > 0 ? "Billed" : "Open order").put("total", r[5]));
            }
            sendJson(out, 200, new Json.Obj().put("date", today.toString())
                    .put("bills", (int) s[0]).put("sales", s[1]).put("discount", s[2]).put("gst", s[3])
                    .put("hourly", hourly).put("week", week).put("best", best)
                    .put("categories", categories).put("recent", recent)
                    .put("teamAccounts", dashboardDAO.getUserCount()));
            return false;
        }

        throw new ApiException(404, "Unknown request.");
    }

    private static MenuItem itemFromRequest(Request req, int id) {
        String name = req.str("name");
        String category = req.str("category");
        double price = req.dbl("price");
        if (name.isEmpty() || name.length() > 100) {
            throw new ApiException(400, "Enter a name (up to 100 characters).");
        }
        if (category.isEmpty() || category.length() > 50) {
            throw new ApiException(400, "Enter a category (up to 50 characters).");
        }
        if (!(price > 0) || price > 100000) {
            throw new ApiException(400, "Price must be greater than 0.");
        }
        return new MenuItem(id, name, category, price);
    }

    // Served = every item was sent to the kitchen and no ticket of this table is still open
    private static boolean isServed(int no, List<OrderItem> items) {
        return !items.isEmpty() && Kitchen.allSent(no, items)
                && Kitchen.count(no, "NEW") + Kitchen.count(no, "PREPARING") + Kitchen.count(no, "READY") == 0;
    }

    private static Json.Obj orderJson(int no) {
        List<OrderItem> items = TableState.items(no);
        Json.Arr arr = new Json.Arr();
        for (OrderItem oi : items) {
            arr.add(new Json.Obj().put("id", oi.getMenuItem().getId()).put("name", oi.getMenuItem().getName())
                    .put("qty", oi.getQuantity()).put("price", oi.getMenuItem().getPrice())
                    .put("amount", oi.getLineTotal()));
        }
        Json.Obj o = new Json.Obj().put("no", no).put("items", arr).put("served", isServed(no, items));
        if (items.isEmpty()) {
            o.put("subtotal", 0.0).put("discount", 0.0).put("tax", 0.0).put("total", 0.0);
        } else {
            Bill b = new Bill(no, items);
            o.put("subtotal", b.getSubtotal()).put("discount", b.getDiscount())
                    .put("tax", b.getTax()).put("total", b.getTotal());
        }
        return o;
    }

    private static Json.Obj billJson(Bill bill) {
        return new Json.Obj().put("id", bill.getBillId()).put("table", bill.getTableNo())
                .put("subtotal", bill.getSubtotal()).put("discount", bill.getDiscount())
                .put("tax", bill.getTax()).put("total", bill.getTotal()).put("text", bill.toText());
    }

    private static Json.Obj ticketJson(Kitchen.Ticket t) {
        Json.Arr items = new Json.Arr();
        for (int i = 0; i < t.names.size(); i++) {
            items.add(new Json.Obj().put("name", t.names.get(i)).put("qty", t.qtys.get(i)));
        }
        return new Json.Obj().put("id", t.id).put("table", t.table).put("status", t.status)
                .put("secs", t.seconds()).put("items", items).put("text", t.toText());
    }
}
