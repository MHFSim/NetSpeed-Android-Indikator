package at.netspeed.app;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Berechnet Download/Upload robust aus den System-Zählern.
 *
 * Neuere Android-Versionen liefern bei TrafficStats innerhalb von ca. 1 Sekunde
 * zwischengespeicherte (alte) Werte. Deshalb wird oft abgefragt und nur dann ein
 * Messpunkt gespeichert, wenn sich der Zähler wirklich geändert hat. Die Geschwindigkeit
 * ergibt sich aus den Messpunkten der letzten {@link #WINDOW_MS} Millisekunden.
 */
final class RateMeter {
    static final long WINDOW_MS = 2000;
    /** Bleibt der Zähler so lange gleich, ist wirklich kein Verkehr (nicht nur Cache). */
    private static final long IDLE_SAMPLE_MS = 1500;
    private static final long KEEP_MS = 6000;
    private static final long MIN_SPAN_MS = 800;

    private static final class Sample {
        final long t, rx, tx;
        Sample(long t, long rx, long tx) { this.t = t; this.rx = rx; this.tx = tx; }
    }

    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private long down;
    private long up;

    void reset() {
        samples.clear();
        down = 0;
        up = 0;
    }

    /** Wird oft aufgerufen (z. B. alle 200 ms) mit den aktuellen Zählerständen. */
    void add(long now, long rx, long tx) {
        Sample last = samples.peekLast();
        if (last != null) {
            if (rx < last.rx || tx < last.tx) {
                reset(); // Zähler zurückgesetzt (z. B. Netzwechsel), neu beginnen
                last = null;
            }
        }
        boolean changed = last == null || rx != last.rx || tx != last.tx;
        boolean idleLongEnough = last != null && now - last.t >= IDLE_SAMPLE_MS;
        if (!changed && !idleLongEnough) {
            return;
        }
        samples.addLast(new Sample(now, rx, tx));

        Iterator<Sample> it = samples.iterator();
        while (samples.size() > 2 && it.hasNext()) {
            Sample s = it.next();
            if (now - s.t > KEEP_MS) it.remove(); else break;
        }
        compute(now);
    }

    private void compute(long now) {
        Sample newest = samples.peekLast();
        if (newest == null) return;

        // Ältesten Messpunkt suchen, der höchstens WINDOW_MS zurückliegt,
        // bzw. den letzten davor, damit das Fenster voll abgedeckt ist.
        Sample start = null;
        for (Sample s : samples) {
            if (newest.t - s.t >= WINDOW_MS) {
                start = s;
            } else {
                if (start == null) start = s;
                break;
            }
        }
        if (start == null || start == newest) {
            return;
        }
        long span = newest.t - start.t;
        if (span < MIN_SPAN_MS) {
            return;
        }
        down = (newest.rx - start.rx) * 1000 / span;
        up = (newest.tx - start.tx) * 1000 / span;
    }

    long down() { return down; }
    long up() { return up; }
}
