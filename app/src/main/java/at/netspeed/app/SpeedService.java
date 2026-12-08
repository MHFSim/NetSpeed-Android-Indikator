package at.netspeed.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.net.TrafficStats;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

/**
 * Vordergrund-Dienst: misst jede Sekunde Download und Upload und zeigt beides
 * als Symbol ganz oben in der Statusleiste. Bei ausgeschaltetem Bildschirm pausiert er,
 * damit der Akku geschont wird.
 */
public class SpeedService extends Service {
    static final String ACTION_STOP = "at.netspeed.app.STOP";
    private static final String CHANNEL_ID = "speed";
    private static final int NOTIFICATION_ID = 1;
    private static final long INTERVAL_MS = 1000;

    private static volatile boolean running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SpeedIcon speedIcon = new SpeedIcon();
    private NotificationManager nm;
    private Notification.Builder builder;

    private long lastRx = -1;
    private long lastTx = -1;
    private long lastTime;
    private boolean ticking;

    static boolean isRunning() {
        return running;
    }

    static void start(Context context) {
        try {
            context.startForegroundService(new Intent(context, SpeedService.class));
        } catch (RuntimeException ignored) {
            // z. B. wenn Android den Start im Hintergrund gerade nicht erlaubt
        }
    }

    static void stop(Context context) {
        context.stopService(new Intent(context, SpeedService.class));
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            measureAndShow();
            long delay = INTERVAL_MS - (SystemClock.elapsedRealtime() % INTERVAL_MS);
            handler.postDelayed(this, delay);
        }
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                stopTicking();
            } else if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                startTicking();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        nm = getSystemService(NotificationManager.class);
        createChannel();
        builder = createBuilder();

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(screenReceiver, filter);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            Prefs.setEnabled(this, false);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        Notification first = builder
                .setSmallIcon(R.drawable.ic_stat_speed)
                .setContentTitle("↓ 0 KB/s   ↑ 0 KB/s")
                .build();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, first,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIFICATION_ID, first);
            }
        } catch (RuntimeException e) {
            stopSelf();
            return START_NOT_STICKY;
        }

        running = true;
        PowerManager pm = getSystemService(PowerManager.class);
        if (pm == null || pm.isInteractive()) {
            startTicking();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        stopTicking();
        try {
            unregisterReceiver(screenReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void startTicking() {
        if (ticking) return;
        ticking = true;
        lastRx = -1; // Messung neu beginnen, sonst gäbe es einen falschen Sprung
        handler.post(tick);
    }

    private void stopTicking() {
        ticking = false;
        handler.removeCallbacks(tick);
    }

    private void measureAndShow() {
        long rx = TrafficStats.getTotalRxBytes();
        long tx = TrafficStats.getTotalTxBytes();
        long now = SystemClock.elapsedRealtime();
        if (rx == TrafficStats.UNSUPPORTED || tx == TrafficStats.UNSUPPORTED) {
            return;
        }
        if (lastRx < 0) {
            lastRx = rx;
            lastTx = tx;
            lastTime = now;
            show(0, 0);
            return;
        }
        long dt = Math.max(1, now - lastTime);
        long down = Math.max(0, (rx - lastRx) * 1000 / dt);
        long up = Math.max(0, (tx - lastTx) * 1000 / dt);
        lastRx = rx;
        lastTx = tx;
        lastTime = now;
        show(down, up);
    }

    private void show(long down, long up) {
        Icon icon = speedIcon.render(down, up);
        builder.setSmallIcon(icon)
                .setContentTitle("↓ " + Format.full(down) + "   ↑ " + Format.full(up));
        nm.notify(NOTIFICATION_ID, builder.build());
    }

    private void createChannel() {
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "Geschwindigkeitsanzeige", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Zeigt Download und Upload in der Statusleiste");
        ch.setShowBadge(false);
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    private Notification.Builder createBuilder() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, SpeedService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = new Notification.Builder(this, CHANNEL_ID)
                .setContentText("Download   ·   Upload")
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setLocalOnly(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_stat_speed),
                        "Beenden", stop).build());
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b;
    }
}
