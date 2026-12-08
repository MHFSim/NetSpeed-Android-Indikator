package at.netspeed.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Startet die Anzeige nach einem Neustart oder App-Update wieder, wenn sie an war. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        if (Prefs.isEnabled(context)) {
            SpeedService.start(context);
        }
    }
}
