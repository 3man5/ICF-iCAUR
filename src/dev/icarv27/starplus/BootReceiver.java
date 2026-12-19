package dev.icarv27.starplus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        boolean enabled = context.getSharedPreferences(StarService.PREFS, Context.MODE_PRIVATE)
                .getBoolean(StarService.KEY_ENABLED, false);
        if (!enabled) return;
        Intent i = new Intent(context, StarService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i);
            else context.startService(i);
        } catch (Throwable t) {
            android.util.Log.w("ICF", "boot start failed", t);
        }
    }
}
