package com.maxwel.glasshome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.UserManager;

/**
 * The TV firmware opens its own launcher (or the live TV input) right after power-on,
 * bypassing the default-home setting. Bring Glass Home to the front as early as possible:
 * on LOCKED_BOOT_COMPLETED (sent seconds before BOOT_COMPLETED), then retry a few times
 * in case the firmware launches its own screen on top of ours.
 */
public class BootReceiver extends BroadcastReceiver {
    static final long[] DELAYS = {0, 1500, 4000, 8000};
    static long lastRun;

    @Override
    public void onReceive(Context context, Intent intent) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastRun < 3000) return; // already handling this boot
        lastRun = now;
        final Context app = context.getApplicationContext();
        final PendingResult pr = goAsync();
        Handler h = new Handler(Looper.getMainLooper());
        for (int i = 0; i < DELAYS.length; i++) {
            final boolean last = i == DELAYS.length - 1;
            h.postDelayed(() -> {
                start(app);
                if (last) pr.finish();
            }, DELAYS[i]);
        }
    }

    static void start(Context c) {
        try {
            UserManager um = c.getSystemService(UserManager.class);
            if (um != null && !um.isUserUnlocked()) return; // activity needs unlocked storage
            Intent i = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .setClassName(c.getPackageName(), MainActivity.class.getName())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            c.startActivity(i);
        } catch (Exception ignored) {
        }
    }
}
