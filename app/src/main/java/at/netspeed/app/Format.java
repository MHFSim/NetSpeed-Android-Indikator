package at.netspeed.app;

import java.util.Locale;

/** Formatiert Bytes pro Sekunde für Statusleiste und Benachrichtigung. */
final class Format {
    private Format() {}

    private static final double KB = 1024.0;
    private static final double MB = KB * 1024.0;
    private static final double GB = MB * 1024.0;

    /** Sehr kurz für das Statusleisten-Symbol, z. B. "850K", "4,5M", "45M". */
    static String compact(long bytesPerSecond) {
        double b = Math.max(0, bytesPerSecond);
        if (b < 1000 * KB) {
            return Math.round(b / KB) + "K";
        }
        if (b < 10 * MB) {
            return String.format(Locale.getDefault(), "%.1fM", b / MB);
        }
        if (b < 1000 * MB) {
            return Math.round(b / MB) + "M";
        }
        return String.format(Locale.getDefault(), "%.1fG", b / GB);
    }

    /** Ausgeschrieben für die heruntergezogene Benachrichtigung, z. B. "12,5 MB/s". */
    static String full(long bytesPerSecond) {
        double b = Math.max(0, bytesPerSecond);
        if (b < 1000 * KB) {
            return Math.round(b / KB) + " KB/s";
        }
        if (b < 1000 * MB) {
            return String.format(Locale.getDefault(), "%.1f MB/s", b / MB);
        }
        return String.format(Locale.getDefault(), "%.2f GB/s", b / GB);
    }
}
