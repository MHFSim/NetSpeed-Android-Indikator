package at.netspeed.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;

/**
 * Zeichnet das Statusleisten-Symbol: oben Download, unten Upload,
 * jeweils mit kleinem Pfeil links. Weiß auf transparent, Android färbt es passend ein.
 */
final class SpeedIcon {
    private static final int SIZE = 96;
    private static final int HALF = SIZE / 2;
    private static final float ARROW_W = 15f;
    private static final float GAP = 2f;
    private static final float MAX_TEXT = 50f;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect bounds = new Rect();
    private final Path path = new Path();

    SpeedIcon() {
        text.setColor(Color.WHITE);
        text.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        text.setTextAlign(Paint.Align.LEFT);
        arrow.setColor(Color.WHITE);
        arrow.setStyle(Paint.Style.FILL);
    }

    Icon render(long downBps, long upBps) {
        Bitmap bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        drawLine(c, Format.compact(downBps), 0, true);
        drawLine(c, Format.compact(upBps), HALF, false);
        return Icon.createWithBitmap(bmp);
    }

    private void drawLine(Canvas c, String value, int top, boolean down) {
        float centerY = top + HALF / 2f;

        // Pfeil
        float aTop = centerY - 10f;
        float aBottom = centerY + 10f;
        path.reset();
        if (down) {
            path.moveTo(0f, aTop);
            path.lineTo(ARROW_W, aTop);
            path.lineTo(ARROW_W / 2f, aBottom);
        } else {
            path.moveTo(0f, aBottom);
            path.lineTo(ARROW_W, aBottom);
            path.lineTo(ARROW_W / 2f, aTop);
        }
        path.close();
        c.drawPath(path, arrow);

        // Text so groß wie möglich, aber in die Breite passend
        float left = ARROW_W + GAP;
        float maxWidth = SIZE - left;
        text.setTextSize(MAX_TEXT);
        float w = text.measureText(value);
        if (w > maxWidth) {
            text.setTextSize(MAX_TEXT * maxWidth / w);
        }
        text.getTextBounds("0", 0, 1, bounds);
        float baseline = centerY + bounds.height() / 2f;
        c.drawText(value, left, baseline, text);
    }
}
