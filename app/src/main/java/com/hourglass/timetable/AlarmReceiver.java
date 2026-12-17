package com.hourglass.timetable;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;

import androidx.core.app.NotificationCompat;

public class AlarmReceiver extends BroadcastReceiver {
    public static final String ACTION_STOP = "com.hourglass.timetable.ACTION_STOP_ALARM";
    public static final int NOTIF_ID = 7701;
    public static final int REMINDER_NOTIF_ID = 7702;

    private static Ringtone activeRingtone = null;
    private static Vibrator activeVibrator = null;
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Runnable autoStopTask = null;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopActiveAlarm(context);
            return;
        }

        String label = intent != null ? intent.getStringExtra("label") : null;
        String time = intent != null ? intent.getStringExtra("time") : null;
        boolean gentleOnly = intent != null && intent.getBooleanExtra("gentle", false);
        if (label == null) label = "นาฬิกาปลุก";
        if (time == null) time = "";

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.putExtra("stop_alarm", !gentleOnly);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                context, gentleOnly ? 1 : 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (gentleOnly) {
            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, MainActivity.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_hourglass)
                    .setContentTitle("⏳ เตือนล่วงหน้า · " + time)
                    .setContentText(label)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setSilent(true)
                    .setAutoCancel(true)
                    .setContentIntent(openPi);
            if (nm != null) nm.notify(REMINDER_NOTIF_ID, builder.build());
            try {
                Vibrator v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
                if (v != null) v.vibrate(new long[]{0, 200, 120, 200}, -1);
            } catch (Exception ignored) {}
            return;
        }

        stopActiveAlarm(context);

        Intent stopIntent = new Intent(context, AlarmReceiver.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getBroadcast(
                context, 99, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, MainActivity.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_hourglass)
                .setContentTitle("⏰ " + time + " · " + label)
                .setContentText("แตะ 'ปิดเสียงปลุก' เพื่อหยุดเสียง")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setOngoing(true)
                .setAutoCancel(false)
                .addAction(0, "ปิดเสียงปลุก", stopPi)
                .setContentIntent(openPi);

        if (nm != null) nm.notify(NOTIF_ID, builder.build());

        try {
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            Ringtone r = RingtoneManager.getRingtone(context.getApplicationContext(), alarmUri);
            if (r != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    r.setLooping(true);
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    r.setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build());
                }
                activeRingtone = r;
                r.play();
            }
        } catch (Exception ignored) {}

        try {
            Vibrator v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) {
                activeVibrator = v;
                v.vibrate(new long[]{0, 500, 400, 500}, 0);
            }
        } catch (Exception ignored) {}

        final Context appCtx = context.getApplicationContext();
        autoStopTask = () -> stopActiveAlarm(appCtx);
        handler.postDelayed(autoStopTask, 60000L);
    }

    public static void stopActiveAlarm(Context context) {
        if (autoStopTask != null) {
            handler.removeCallbacks(autoStopTask);
            autoStopTask = null;
        }
        try {
            if (activeRingtone != null) {
                if (activeRingtone.isPlaying()) activeRingtone.stop();
                activeRingtone = null;
            }
        } catch (Exception ignored) {}
        try {
            if (activeVibrator != null) {
                activeVibrator.cancel();
                activeVibrator = null;
            }
        } catch (Exception ignored) {}
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NOTIF_ID);
        } catch (Exception ignored) {}
    }
}
