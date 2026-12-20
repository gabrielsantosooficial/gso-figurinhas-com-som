package com.gabrielsantosooficial.figurinhas;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Atualização do app sem loja: consulta um manifesto JSON numa URL fixa,
 * avisa "Nova atualização disponível", baixa o APK com progresso e abre o
 * instalador do Android.
 *
 * Manifesto esperado (publicado junto do APK, sempre no mesmo link):
 * {"versionCode":10,"versionName":"10.0","apkUrl":"https://.../app.apk",
 *  "notes":"o que mudou","sha256":"opcional, recomendado"}
 *
 * Sem a URL do manifesto configurada no ADM, nada é consultado e o app
 * funciona normalmente. Falha de rede nunca trava nem quebra a abertura.
 */
final class UpdateManager {

    interface Callback {
        void onResult(UpdateInfo info, String error);
    }

    static final class UpdateInfo {
        int versionCode;
        String versionName;
        String apkUrl;
        String notes;
        String sha256;
    }

    private static final long CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000;
    private static final long DISMISS_INTERVAL_MS = 24L * 60 * 60 * 1000;

    private UpdateManager() {
    }

    static String manifestUrl(Context c) {
        return AppState.prefs(c).getString("update_manifest_url", "").trim();
    }

    static void setManifestUrl(Context c, String url) {
        AppState.prefs(c).edit()
                .putString("update_manifest_url", url == null ? "" : url.trim())
                .remove("update_last_check")
                .apply();
    }

    static int currentVersionCode(Context c) {
        try {
            PackageInfo info = c.getPackageManager()
                    .getPackageInfo(c.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) {
                return (int) info.getLongVersionCode();
            }
            return info.versionCode;
        } catch (Exception e) {
            return 10;
        }
    }

    static String currentVersionName(Context c) {
        try {
            PackageInfo info = c.getPackageManager()
                    .getPackageInfo(c.getPackageName(), 0);
            return info.versionName == null ? "10.0" : info.versionName;
        } catch (Exception e) {
            return "10.0";
        }
    }

    /** Checagem automática: no máximo a cada 6 h, só com URL configurada. */
    static void checkIfDue(Activity activity, Callback callback) {
        String url = manifestUrl(activity);
        if (url.isEmpty()) return;
        long last = AppState.prefs(activity).getLong("update_last_check", 0);
        if (System.currentTimeMillis() - last < CHECK_INTERVAL_MS) return;
        check(activity, false, callback);
    }

    /** Checagem manual (ADM): sempre consulta. */
    static void check(Activity activity, boolean manual, Callback callback) {
        final String url = manifestUrl(activity);
        if (url.isEmpty()) {
            if (manual && callback != null) {
                callback.onResult(null, "sem-url");
            }
            return;
        }
        new Thread(() -> {
            UpdateInfo info = null;
            String error = null;
            try {
                String json = fetchText(url);
                JSONObject obj = new JSONObject(json);
                info = new UpdateInfo();
                info.versionCode = obj.optInt("versionCode", 0);
                info.versionName = obj.optString("versionName", "");
                info.apkUrl = obj.optString("apkUrl", "");
                info.notes = obj.optString("notes", "");
                info.sha256 = obj.optString("sha256", "");
                if (info.versionCode <= 0 || info.apkUrl.isEmpty()) {
                    info = null;
                    error = "manifesto inválido";
                }
            } catch (Exception e) {
                error = "sem conexão ou link inválido";
            }
            AppState.prefs(activity).edit()
                    .putLong("update_last_check", System.currentTimeMillis())
                    .apply();
            final UpdateInfo result = info;
            final String failure = error;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || callback == null) return;
                if (result != null
                        && result.versionCode > currentVersionCode(activity)) {
                    if (!manual && isDismissed(activity, result.versionCode)) {
                        callback.onResult(null, null);
                        return;
                    }
                    callback.onResult(result, null);
                } else {
                    callback.onResult(null, failure);
                }
            });
        }).start();
    }

    private static boolean isDismissed(Context c, int versionCode) {
        SharedPreferences p = AppState.prefs(c);
        return p.getInt("update_dismissed_version", 0) == versionCode
                && System.currentTimeMillis()
                - p.getLong("update_dismissed_at", 0) < DISMISS_INTERVAL_MS;
    }

    static void dismiss(Context c, int versionCode) {
        AppState.prefs(c).edit()
                .putInt("update_dismissed_version", versionCode)
                .putLong("update_dismissed_at", System.currentTimeMillis())
                .apply();
    }

    private static String fetchText(String urlString) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("Cache-Control", "no-cache");
        try (InputStream in = conn.getInputStream();
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    /** Baixa o APK com progresso e abre o instalador do Android. */
    static void downloadAndInstall(Activity activity, UpdateInfo info) {
        if (Build.VERSION.SDK_INT >= 26
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            Sheets.message(activity, "Permitir instalar a atualização",
                    "Para atualizar por aqui, o Android pede uma permissão "
                            + "única: permitir que este app instale a nova "
                            + "versão. Toque em \"Abrir permissão\", ative a "
                            + "chave e volte — depois toque em atualizar "
                            + "de novo.",
                    "Abrir permissão", () -> {
                        try {
                            Intent intent = new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activity.getPackageName()));
                            activity.startActivity(intent);
                        } catch (Exception e) {
                            Sheets.banner(activity,
                                    "Não consegui abrir a permissão.");
                        }
                    });
            return;
        }

        Sheets.Progress dialog = Sheets.progress(activity,
                "Baixando a nova versão", "Preparando…");

        new Thread(() -> {
            try {
                File dir = new File(activity.getCacheDir(), "updates");
                if (!dir.mkdirs() && !dir.isDirectory()) {
                    throw new IllegalStateException("sem espaço para baixar");
                }
                File apk = new File(dir, "gabriel-santos-oficial.apk");
                download(info.apkUrl, apk, percent ->
                        activity.runOnUiThread(() -> {
                            dialog.setProgress(percent);
                            dialog.setMessage("Baixando… " + percent + "%");
                        }));
                if (info.sha256 != null && !info.sha256.trim().isEmpty()
                        && !info.sha256.trim().equalsIgnoreCase(sha256(apk))) {
                    PackStore.deleteQuietly(apk);
                    throw new IllegalStateException(
                            "o arquivo baixado não conferiu; tente de novo");
                }
                activity.runOnUiThread(() -> {
                    dialog.dismiss();
                    install(activity, apk);
                });
            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    dialog.dismiss();
                    Sheets.banner(activity, "Não consegui baixar a atualização: "
                                    + e.getMessage());
                });
            }
        }).start();
    }

    private interface Progress {
        void on(int percent);
    }

    private static void download(String urlString, File out, Progress progress)
            throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        try (InputStream in = conn.getInputStream();
             FileOutputStream fileOut = new FileOutputStream(out)) {
            long total = conn.getContentLength();
            long done = 0;
            byte[] buffer = new byte[16384];
            int read;
            int lastPercent = -1;
            while ((read = in.read(buffer)) != -1) {
                fileOut.write(buffer, 0, read);
                done += read;
                if (total > 0) {
                    int percent = (int) (done * 100 / total);
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        progress.on(percent);
                    }
                }
            }
        } finally {
            conn.disconnect();
        }
        if (!out.isFile() || out.length() == 0) {
            throw new IllegalStateException("download vazio");
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) != -1) md.update(buffer, 0, read);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : md.digest()) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    private static void install(Activity activity, File apk) {
        try {
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".fileprovider", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri,
                    "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Exception e) {
            Sheets.banner(activity, "Baixei a atualização, mas não consegui abrir o instalador.");
        }
    }
}
