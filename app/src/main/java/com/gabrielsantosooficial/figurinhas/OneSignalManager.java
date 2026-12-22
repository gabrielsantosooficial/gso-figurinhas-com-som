package com.gabrielsantosooficial.figurinhas;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;

import com.onesignal.Continue;
import com.onesignal.OneSignal;

/** Integração OneSignal v5 e canal nativo exclusivo do GSO v20. */
public final class OneSignalManager {
    private static final String APP_ID = "26366f45-92c1-4b16-a441-27b2cf77c2ce";
    public static final String CHANNEL_ID = "gso_updates_v20";
    private static boolean initialized;

    private OneSignalManager() { }

    public static synchronized void initialize(Context context) {
        if (initialized) return;
        ensureNotificationChannel(context);
        OneSignal.initWithContext(context, APP_ID);
        initialized = true;
    }

    private static void ensureNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || manager.getNotificationChannel(CHANNEL_ID) != null) return;

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "GSO • Novidades", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Novas figurinhas e novidades do Gabriel Santos Oficial");
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0, 180, 90, 260});
        channel.setShowBadge(true);
        Uri sound = Uri.parse("android.resource://" + context.getPackageName()
                + "/" + R.raw.abertura);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        channel.setSound(sound, attributes);
        manager.createNotificationChannel(channel);
    }

    /** Exibe o prompt nativo e só conclui a inscrição depois da autorização. */
    public static void requestPermission() {
        if (OneSignal.getNotifications().getPermission()) {
            OneSignal.getUser().getPushSubscription().optIn();
            return;
        }
        OneSignal.getNotifications().requestPermission(true, Continue.with(result -> {
            if (result.isSuccess() && Boolean.TRUE.equals(result.getData())) {
                OneSignal.getUser().getPushSubscription().optIn();
            }
        }));
    }

    public static void disablePush() {
        OneSignal.getUser().getPushSubscription().optOut();
    }

    public static boolean hasPermission() {
        return OneSignal.getNotifications().getPermission();
    }

    public static boolean isSubscribed() {
        return OneSignal.getUser().getPushSubscription().getOptedIn();
    }
}
