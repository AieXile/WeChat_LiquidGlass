package io.github.liuran001.mmliquidglass;

import java.util.ArrayDeque;

// A single worker owns this journal. The unacknowledged suffix is also the
// outbox, so a restart cannot reorder an error and its subsequent recovery.
final class DiagnosticJournal {
    static final int LIMIT = 20;
    private final ArrayDeque<String> rows = new ArrayDeque<>();
    private int pending, dropped;

    DiagnosticJournal(String history, int pending, int dropped) {
        if (!history.isEmpty()) {
            for (String row : history.split("\n")) {
                if (valid(row)) rows.addLast(row);
                if (rows.size() > LIMIT) rows.removeFirst();
            }
        }
        this.pending = Math.max(0, Math.min(rows.size(), pending));
        this.dropped = Math.max(0, dropped);
    }

    static boolean valid(String row) {
        if (row == null || row.length() > LayoutTrace.MAX_DETAIL + 512) return false;
        String[] fields = row.split("\t", -1);
        if (fields.length != 3 || fields[1].isEmpty() || fields[2].isEmpty()
                || !fields[1].equals(clean(fields[1])) || !fields[2].equals(clean(fields[2]))) return false;
        try {
            DiagnosticEvent event = DiagnosticEvent.valueOf(fields[0]);
            return row.length() <= 1024 || (event.tree() && fields[1].length() <= 200
                    && fields[2].length() <= LayoutTrace.MAX_DETAIL + 256);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    static String clean(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isISOControl(c) || c == '\u2028' || c == '\u2029') return "";
        }
        return value;
    }

    static String detail(String value) {
        String safe = clean(value);
        if (safe.length() <= 512) return safe;
        int end = Character.isHighSurrogate(safe.charAt(510)) ? 510 : 511;
        return safe.substring(0, end) + "…";
    }

    void add(DiagnosticEvent event, String state, String line) {
        String row = event.name() + "\t" + state + "\t" + line;
        if (!valid(row)) return;
        if (rows.size() == LIMIT) {
            rows.removeFirst();
            if (pending == LIMIT) {
                dropped++;
                pending--;
            }
        }
        rows.addLast(row);
        pending++;
    }

    int pending() { return pending; }
    int dropped() { return dropped; }
    String history() { return String.join("\n", rows); }

    interface Sender { boolean send(String row); }

    void drain(Sender sender) {
        int delivered = rows.size() - pending;
        for (String row : rows) {
            if (delivered-- > 0) continue;
            if (!sender.send(row)) break;
            pending--;
        }
    }

    String report() {
        if (rows.isEmpty()) return "请先复现问题，再重新打开诊断。";
        StringBuilder text = new StringBuilder(rows.getLast().split("\t")[1]);
        for (String row : rows) {
            String[] fields = row.split("\t");
            if (!DiagnosticEvent.valueOf(fields[0]).tree()) text.append('\n').append(fields[2]);
        }
        return text.toString();
    }
}
