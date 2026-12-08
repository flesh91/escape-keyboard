/*
 * Copyright (C) 2026 Yaroslav Bezzubets
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package org.pocketworkstation.pckeyboard;

import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.preference.PreferenceManager;

import androidx.core.app.NotificationCompat;

/**
 * "Notification to bring up the keyboard" (off by default): an ongoing notification whose tap
 * opens the keyboard in the field the app focused but didn't show it for. The tap opens
 * ShowActivity (which closes the shade and finishes at once); when the app's field starts
 * input again, the keyboard shows itself.
 */
final class KeyboardNotification {
    static final String PREF = "pref_keyboard_notification";
    private static final String CHANNEL = "keyboard";
    private static final int ID = 1001;
    private static final long SHOW_WITHIN_MS = 3000;
    private static long sShowUntil;

    /** Shown or taken away as the setting is. */
    static void update(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (!PreferenceManager.getDefaultSharedPreferences(context).getBoolean(PREF, false)) {
            nm.cancel(ID);
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                    context.getString(R.string.notification_channel_keyboard),
                    NotificationManager.IMPORTANCE_LOW));
        }
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent show = PendingIntent.getActivity(context, 0,
                new Intent(context, ShowActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION), flags);
        PendingIntent settings = PendingIntent.getActivity(context, 1,
                new Intent(context, LatinIMESettings.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags);
        nm.notify(ID, new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.sym_keyboard_ime_picker)
                .setContentTitle(context.getString(R.string.english_ime_name))
                .setContentText(context.getString(R.string.notification_keyboard_text))
                .setContentIntent(show)
                .addAction(0, context.getString(R.string.notification_keyboard_settings), settings)
                .setOngoing(true)
                .setShowWhen(false)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build());
    }

    static void cancel(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(ID);
    }

    /** The field that starts input next (within a few seconds) gets the keyboard shown. */
    static boolean takeShowRequest() {
        boolean wanted = SystemClock.uptimeMillis() < sShowUntil;
        sShowUntil = 0;
        return wanted;
    }

    /** Opened by the notification: closes the shade, then gives the focus back at once. */
    public static class ShowActivity extends Activity {
        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            sShowUntil = SystemClock.uptimeMillis() + SHOW_WITHIN_MS;
            finish();
            overridePendingTransition(0, 0);
        }
    }
}
