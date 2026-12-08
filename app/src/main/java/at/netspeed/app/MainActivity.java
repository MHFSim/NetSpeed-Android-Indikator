package at.netspeed.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Einfacher Startbildschirm: Anzeige ein/aus, Berechtigungen, Tipps für Samsung. */
public class MainActivity extends Activity {
    private static final int REQ_NOTIFY = 1;

    private TextView status;
    private Button toggle;
    private Button battery;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean dark;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private View buildUi() {
        int fg = dark ? Color.parseColor("#ECEFF1") : Color.parseColor("#1A1C1E");
        int muted = dark ? Color.parseColor("#9AA4AD") : Color.parseColor("#5F6B75");
        int card = dark ? Color.parseColor("#1C2024") : Color.parseColor("#F4F6F8");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(48), dp(24), dp(24));

        TextView title = new TextView(this);
        title.setText("NetSpeed");
        title.setTextColor(fg);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Download und Upload live in der Statusleiste");
        sub.setTextColor(muted);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        sub.setPadding(0, dp(4), 0, dp(28));
        root.addView(sub);

        status = new TextView(this);
        status.setTextColor(fg);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        status.setPadding(0, 0, 0, dp(16));
        root.addView(status);

        toggle = new Button(this);
        toggle.setAllCaps(false);
        toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        toggle.setOnClickListener(v -> onToggle());
        root.addView(toggle, fullWidth(dp(56)));

        battery = new Button(this);
        battery.setAllCaps(false);
        battery.setText("Akku-Einschränkung aufheben");
        battery.setOnClickListener(v -> askBatteryExemption());
        LinearLayout.LayoutParams bp = fullWidth(dp(52));
        bp.topMargin = dp(12);
        root.addView(battery, bp);

        TextView tips = new TextView(this);
        tips.setTextColor(muted);
        tips.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tips.setLineSpacing(0, 1.25f);
        tips.setPadding(dp(16), dp(16), dp(16), dp(16));
        tips.setText("Oben in der Statusleiste: obere Zeile ▼ = Download, untere Zeile ▲ = Upload.\n\n"
                + "Tipps für Samsung:\n"
                + "• Erscheint das Symbol nicht, in den Einstellungen unter Benachrichtigungen "
                + "die Statusleiste so einstellen, dass alle Benachrichtigungssymbole angezeigt werden.\n"
                + "• Damit Samsung die App nicht beendet: „Akku-Einschränkung aufheben“ tippen "
                + "und „Nicht eingeschränkt“ wählen.\n"
                + "• Nach einem Neustart startet die Anzeige automatisch wieder, wenn sie an war.\n"
                + "• Bei ausgeschaltetem Bildschirm pausiert die Messung, um Akku zu sparen.");
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(card);
        bg.setCornerRadius(dp(16));
        tips.setBackground(bg);
        LinearLayout.LayoutParams tp = fullWidth(LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(28);
        root.addView(tips, tp);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        return scroll;
    }

    private void onToggle() {
        if (SpeedService.isRunning()) {
            Prefs.setEnabled(this, false);
            SpeedService.stop(this);
            handler.postDelayed(this::refresh, 300);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
            return;
        }
        startMeter();
    }

    private void startMeter() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null && !nm.areNotificationsEnabled()) {
            // Ohne Benachrichtigungen kann nichts in der Statusleiste erscheinen
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
            return;
        }
        Prefs.setEnabled(this, true);
        SpeedService.start(this);
        handler.postDelayed(this::refresh, 300);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_NOTIFY) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                startMeter();
            } else {
                status.setText("Ohne Benachrichtigungs-Erlaubnis kann die Anzeige nicht erscheinen.");
            }
        }
    }

    private void askBatteryExemption() {
        PowerManager pm = getSystemService(PowerManager.class);
        try {
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            } else {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        } catch (RuntimeException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void refresh() {
        boolean on = SpeedService.isRunning();
        status.setText(on ? "● Anzeige läuft" : "○ Anzeige ist aus");
        toggle.setText(on ? "Anzeige stoppen" : "Anzeige starten");

        PowerManager pm = getSystemService(PowerManager.class);
        boolean exempt = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        battery.setText(exempt ? "Akku: nicht eingeschränkt ✓" : "Akku-Einschränkung aufheben");
        battery.setGravity(Gravity.CENTER);
    }

    private LinearLayout.LayoutParams fullWidth(int height) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
