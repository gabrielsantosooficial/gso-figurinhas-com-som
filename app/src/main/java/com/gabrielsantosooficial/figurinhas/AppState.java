package com.gabrielsantosooficial.figurinhas;

import android.app.AlarmManager;
import android.graphics.BitmapFactory;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;

/**
 * Estado local do app: primeira abertura, votos e notificações locais.
 *
 * Honestidade técnica: sem servidor/FCM/OneSignal não existe push do ADM
 * para outros celulares, e votos não somam entre aparelhos. Aqui fica tudo
 * que o Android permite nativamente neste aparelho, pronto para plugar um
 * servidor depois sem refazer as telas.
 */
final class AppState {
    static final String CHANNEL_URL =
            "https://whatsapp.com/channel/0029VbEouYx7oQhjwUR0nF1i";
    static final String ROBOT_WHATSAPP = "557996516656";
    private static final String PREFS = "gabriel_oficial_v7";
    private static final String NOTIF_CHANNEL = "gabriel_oficial_avisos";
    // Somente o hash SHA-256 (com sal) da senha do ADM. Nunca a senha.
    private static final String ADMIN_HASH =
            "932136f19c5bc12aff96fa2cad583af44ec47529d0c0ef961703a87c26cf3ecb";
    private static final String ADMIN_SALT = "gabriel-santos-oficial-adm-v7:";

    private AppState() {
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isFirstRun(Context c) {
        return !prefs(c).getBoolean("welcome_done", false);
    }

    static void markWelcomeDone(Context c) {
        prefs(c).edit().putBoolean("welcome_done", true).apply();
    }

    static void resetWelcome(Context c) {
        prefs(c).edit().remove("welcome_done")
                .remove("channel_choice").apply();
    }

    // ---------- som de abertura ----------

    static boolean openingSoundEnabled(Context c) {
        return prefs(c).getBoolean("opening_sound", true);
    }

    static void setOpeningSoundEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("opening_sound", enabled).apply();
    }

    static void markChannelChoice(Context c, boolean followed) {
        prefs(c).edit().putBoolean("channel_choice", followed).apply();
    }

    // ---------- ADM ----------

    static boolean checkAdminPassword(String typed) {
        if (typed == null) return false;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((ADMIN_SALT + typed.trim())
                    .getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format("%02x", b));
            return MessageDigest.isEqual(
                    hex.toString().getBytes(StandardCharsets.UTF_8),
                    ADMIN_HASH.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    /** Segundos restantes de espera após tentativas erradas (0 = livre). */
    static long adminLockSeconds(Context c) {
        long until = prefs(c).getLong("admin_lock_until", 0);
        long left = (until - System.currentTimeMillis()) / 1000L;
        return Math.max(0, left);
    }

    static void adminFailedAttempt(Context c) {
        SharedPreferences p = prefs(c);
        int fails = p.getInt("admin_fails", 0) + 1;
        SharedPreferences.Editor e = p.edit().putInt("admin_fails", fails);
        if (fails >= 5) {
            e.putLong("admin_lock_until", System.currentTimeMillis() + 60000L);
            e.putInt("admin_fails", 0);
        }
        e.apply();
    }

    static void adminSuccess(Context c) {
        prefs(c).edit().remove("admin_fails").remove("admin_lock_until").apply();
    }

    // ---------- votos (neste aparelho) ----------

    static String voteKey(PackStore.PackRef ref, Sticker sticker) {
        return ref.pack.identifier + "/" + sticker.imageFileName;
    }

    static Map<String, Integer> votes(Context c) {
        Map<String, Integer> result = new HashMap<>();
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) {
            if (e.getKey().startsWith("vote:") && e.getValue() instanceof Integer) {
                result.put(e.getKey().substring(5), (Integer) e.getValue());
            }
        }
        return result;
    }

    static int voteCount(Context c, String key) {
        return prefs(c).getInt("vote:" + key, 0);
    }

    static boolean hasVoted(Context c, String key) {
        return prefs(c).getBoolean("voted:" + key, false);
    }

    /** Vota (ou retira o voto, se já tinha votado nesta figurinha). */
    static boolean toggleVote(Context c, String key) {
        boolean voted = hasVoted(c, key);
        int count = voteCount(c, key);
        SharedPreferences.Editor e = prefs(c).edit();
        if (voted) {
            e.putBoolean("voted:" + key, false);
            e.putInt("vote:" + key, Math.max(0, count - 1));
        } else {
            e.putBoolean("voted:" + key, true);
            e.putInt("vote:" + key, count + 1);
        }
        e.apply();
        return !voted;
    }

    static void resetVotes(Context c) {
        SharedPreferences.Editor e = prefs(c).edit();
        for (String key : prefs(c).getAll().keySet()) {
            if (key.startsWith("vote:") || key.startsWith("voted:")) e.remove(key);
        }
        e.apply();
    }

    // ---------- diagnóstico de som ----------

    static void saveSoundDiagnostic(Context c, String diagnostic) {
        prefs(c).edit().putString("last_sound_diagnostic",
                diagnostic == null ? "" : diagnostic).apply();
    }

    static String lastSoundDiagnostic(Context c) {
        String value = prefs(c).getString("last_sound_diagnostic", "");
        return value == null || value.isEmpty()
                ? "Nenhuma figurinha gerada ainda nesta versão." : value;
    }

    // ---------- notificações (nativas, estilo Play Store) ----------
    //
    // A notificação é a nativa do Android, igual à de app baixado na
    // Play Store: permissão do sistema, aparece na bandeja, com som.
    // Para o ADM disparar para TODOS os celulares é preciso push
    // (OneSignal/Firebase) com a conta dele; sem App ID/chaves não há
    // push real e nenhuma chave de servidor entra no APK. Aqui fica
    // pronto: canal com som personalizado, permissão pedida só no ADM,
    // envio imediato/programado neste aparelho e aviso de figurinhas
    // novas. Passo a passo em NOTIFICACOES-ONESIGNAL.md no projeto.

    static boolean notificationsGranted(Context c) {
        if (Build.VERSION.SDK_INT < 33) return true;
        return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                == PackageManager.PERMISSION_GRANTED;
    }

    static final String NOTIF_CHANNEL_V10 = OneSignalManager.CHANNEL_ID;

    private static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager)
                    c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            // canal antigo sem som personalizado: aposenta
            try {
                nm.deleteNotificationChannel(NOTIF_CHANNEL);
            } catch (Exception ignored) {
            }
            if (nm.getNotificationChannel(NOTIF_CHANNEL_V10) == null) {
                NotificationChannel channel = new NotificationChannel(
                        NOTIF_CHANNEL_V10, "Gabriel Santos Oficial",
                        NotificationManager.IMPORTANCE_HIGH);
                channel.setDescription("Figurinhas novas, votações e avisos do canal");
                Uri sound = Uri.parse("android.resource://" + c.getPackageName()
                        + "/" + R.raw.abertura);
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                channel.setSound(sound, attrs);
                channel.enableVibration(true);
                channel.setShowBadge(true);
                nm.createNotificationChannel(channel);
            }
        }
    }

    static String oneSignalAppId(Context c) {
        return prefs(c).getString("onesignal_app_id", "").trim();
    }

    static void setOneSignalAppId(Context c, String appId) {
        prefs(c).edit().putString("onesignal_app_id",
                appId == null ? "" : appId.trim()).apply();
    }

    static boolean notifyNewStickersEnabled(Context c) {
        return prefs(c).getBoolean("notify_new_stickers", true);
    }

    static void setNotifyNewStickersEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("notify_new_stickers", enabled).apply();
    }

    /**
     * Aviso local de figurinhas novas: se a contagem de figurinhas do
     * app aumentou desde a última abertura e a permissão foi dada,
     * notifica com o som personalizado.
     */
    static void checkNewStickersNotification(Context c, int totalStickers) {
        int known = prefs(c).getInt("known_sticker_count", -1);
        prefs(c).edit().putInt("known_sticker_count", totalStickers).apply();
        if (known >= 0 && totalStickers > known
                && notifyNewStickersEnabled(c) && notificationsGranted(c)) {
            postNotification(c, "Figurinha nova no app!",
                    "Tem figurinha nova esperando você. Abra o app, "
                            + "adicione ao WhatsApp e vote nas melhores.");
        }
    }

    static boolean postNotification(Context c, String title, String body) {
        if (!notificationsGranted(c)) return false;
        ensureChannel(c);
        Intent open = new Intent(c, HomeActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 7, open,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, NOTIF_CHANNEL_V10)
                : new Notification.Builder(c);
        Notification notification = builder
                .setSmallIcon(R.mipmap.ic_launcher)
                .setPriority(Notification.PRIORITY_HIGH)
                .setDefaults(Notification.DEFAULT_VIBRATE)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setLargeIcon(BitmapFactory.decodeResource(c.getResources(), R.drawable.foto_gabriel))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        NotificationManager nm = (NotificationManager)
                c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;
        nm.notify((int) (System.currentTimeMillis() % 100000), notification);
        return true;
    }

    /** Agenda notificação local neste aparelho (sem servidor). */
    static boolean scheduleNotification(Context c, String title, String body,
                                        long delayMs) {
        Intent intent = new Intent(c, NotifyReceiver.class);
        intent.putExtra("title", title);
        intent.putExtra("body", body);
        PendingIntent pi = PendingIntent.getBroadcast(c, 8, intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return false;
        long when = System.currentTimeMillis() + delayMs;
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, when, pi);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Programa notificação local para um horário (epoch ms). */
    static boolean scheduleNotificationAt(Context c, String title, String body,
                                          long whenEpochMs) {
        if (whenEpochMs <= System.currentTimeMillis()) {
            return postNotification(c, title, body);
        }
        return scheduleNotification(c, title, body,
                whenEpochMs - System.currentTimeMillis());
    }

    public static final class NotifyReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            postNotification(context,
                    intent.getStringExtra("title") == null
                            ? "Gabriel Santos Oficial" : intent.getStringExtra("title"),
                    intent.getStringExtra("body") == null
                            ? "" : intent.getStringExtra("body"));
        }
    }
}
