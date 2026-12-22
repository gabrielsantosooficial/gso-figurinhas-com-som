package com.gabrielsantosooficial.figurinhas;

import android.content.Context;

import com.onesignal.OneSignal;

/**
 * Centraliza a integração OneSignal v5.
 * // onesignal:managed v1
 */
public final class OneSignalManager {
    private static final String APP_ID = "26366f45-92c1-4b16-a441-27b2cf77c2ce";
    private static boolean initialized;

    private OneSignalManager() { }

    public static synchronized void initialize(Context context) {
        if (initialized) return;
        OneSignal.initWithContext(context, APP_ID);
        initialized = true;
    }

    public static void requestPermission() {
        // optIn também sincroniza a inscrição OneSignal quando a permissão
        // Android já foi concedida manualmente nas Configurações.
        OneSignal.getUser().getPushSubscription().optIn();
    }

    public static boolean hasPermission() {
        return OneSignal.getNotifications().getPermission();
    }

    public static boolean isSubscribed() {
        return OneSignal.getUser().getPushSubscription().getOptedIn();
    }
}
