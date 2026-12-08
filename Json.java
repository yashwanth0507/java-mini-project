package server;

import java.util.Locale;

// A tiny JSON writer, so no external library is needed
public final class Json {
    private Json() { }

    public static String quote(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    static String value(Object v) {
        if (v == null) {
            return "null";
        }
        if (v instanceof String) {
            return quote((String) v);
        }
        if (v instanceof Double || v instanceof Float) {
            return String.format(Locale.ROOT, "%.2f", ((Number) v).doubleValue());
        }
        if (v instanceof Number || v instanceof Boolean) {
            return v.toString();
        }
        if (v instanceof Obj || v instanceof Arr) {
            return v.toString();
        }
        return quote(v.toString());
    }

    public static final class Obj {
        private final StringBuilder sb = new StringBuilder("{");
        private boolean first = true;

        public Obj put(String key, Object v) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(quote(key)).append(':').append(value(v));
            return this;
        }

        @Override
        public String toString() {
            return sb.toString() + "}";
        }
    }

    public static final class Arr {
        private final StringBuilder sb = new StringBuilder("[");
        private boolean first = true;

        public Arr add(Object v) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(value(v));
            return this;
        }

        @Override
        public String toString() {
            return sb.toString() + "]";
        }
    }
}
