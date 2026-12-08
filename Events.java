package server;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// Pushes "something changed" messages to every open browser (Server-Sent Events)
public final class Events {
    private static final List<OutputStream> clients = new CopyOnWriteArrayList<>();

    private Events() { }

    public static void add(OutputStream out) {
        clients.add(out);
    }

    public static void broadcast(String type) {
        broadcast(type, null, null);
    }

    public static void broadcast(String type, String message) {
        broadcast(type, message, null);
    }

    // type: "tables", "menu", "bills", "kitchen" or "presence"
    // message: text for the live activity feed (optional)
    // kind: "new" or "ready" makes browsers play a sound and show a notification (optional)
    public static void broadcast(String type, String message, String kind) {
        StringBuilder json = new StringBuilder("{\"type\":\"").append(type)
                .append("\",\"clients\":").append(clients.size());
        if (message != null) {
            json.append(",\"message\":").append(Json.quote(message));
        }
        if (kind != null) {
            json.append(",\"kind\":\"").append(kind).append("\"");
        }
        json.append("}");
        send("event: change\ndata: " + json + "\n\n");
    }

    // Sent every few seconds: keeps connections alive and removes closed browsers
    public static void ping() {
        broadcast("presence");
    }

    private static synchronized void send(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        for (OutputStream out : clients) {
            try {
                out.write(data);
                out.flush();
            } catch (IOException e) {
                clients.remove(out);
                try {
                    out.close();
                } catch (IOException ignored) {
                    // already closed
                }
            }
        }
    }
}
