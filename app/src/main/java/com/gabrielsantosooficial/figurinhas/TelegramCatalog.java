package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Sincronização segura do catálogo público publicado pelo bot @GSOFigurinhasBot. */
final class TelegramCatalog {
    static final String API_URL = "https://gso-figurinhas-bot.vercel.app/api/catalog";
    private static final String PREFS = "gso_telegram_catalog";
    private static final String KEY_IDS = "known_ids";
    private static final String KEY_READY = "initialized";
    private static final String KEY_ITEMS = "items_json";
    private static volatile boolean asyncRunning;

    static final class SyncResult {
        final int total;
        final int added;
        final String latestTitle;
        SyncResult(int total, int added, String latestTitle) {
            this.total = total;
            this.added = added;
            this.latestTitle = latestTitle;
        }
    }

    private TelegramCatalog() {}

    static File root(Context context) {
        File dir = new File(context.getFilesDir(), "telegram_catalog");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    static void syncAsync(Context context, Runnable finished) {
        if (asyncRunning) {
            if (finished != null) {
                new Thread(() -> {
                    while (asyncRunning) {
                        try { Thread.sleep(250); } catch (InterruptedException ignored) { return; }
                    }
                    try { finished.run(); } catch (Exception ignored) {}
                }, "gso-telegram-sync-wait").start();
            }
            return;
        }
        asyncRunning = true;
        Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                sync(app);
            } catch (Exception ignored) {
            } finally {
                asyncRunning = false;
                if (finished != null) {
                    try { finished.run(); } catch (Exception ignored) {}
                }
            }
        }, "gso-telegram-sync").start();
    }

    static synchronized SyncResult sync(Context context) throws Exception {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        HttpURLConnection connection = (HttpURLConnection) new URL(API_URL).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Cache-Control", "no-cache");
        int status = connection.getResponseCode();
        if (status != 200) throw new IllegalStateException("Catálogo respondeu HTTP " + status);
        String body;
        try (InputStream in = new BufferedInputStream(connection.getInputStream());
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
                if (out.size() > 4 * 1024 * 1024) throw new IllegalStateException("Catálogo muito grande");
            }
            body = out.toString("UTF-8");
        } finally {
            connection.disconnect();
        }

        JSONObject response = new JSONObject(body);
        if (!response.optBoolean("success", true)) throw new IllegalStateException("Catálogo indisponível");
        JSONArray sourceItems = response.optJSONArray("items");
        if (sourceItems == null) throw new IllegalStateException("Catálogo sem lista de mídias");

        Set<String> known = new HashSet<>(prefs.getStringSet(KEY_IDS, new HashSet<>()));
        boolean initialized = prefs.getBoolean(KEY_READY, false);
        Set<String> updatedIds = new HashSet<>(known);
        JSONArray cachedItems = new JSONArray();
        int total = 0;
        int added = 0;
        String latestTitle = "";

        File directory = root(context);
        for (int i = 0; i < sourceItems.length(); i++) {
            JSONObject item = sourceItems.optJSONObject(i);
            if (item == null || !"telegram".equalsIgnoreCase(item.optString("source"))) continue;
            String id = item.optString("id", "").trim();
            String mediaUrl = item.optString("mediaUrl", "").trim();
            String kind = item.optString("kind", "").trim().toLowerCase();
            if (id.isEmpty() || mediaUrl.isEmpty() || !(kind.equals("video") || kind.equals("photo") || kind.equals("image"))) continue;
            if (!safeBlobUrl(mediaUrl)) continue;

            String extension = extensionFor(item, mediaUrl);
            if (extension == null) continue;
            String base = safeName(id);
            File media = new File(directory, base + extension);
            boolean downloaded = media.isFile() && media.length() > 0;
            if (!downloaded) downloaded = download(mediaUrl, media, 30L * 1024L * 1024L);
            if (!downloaded) continue;

            String audioPath = "";
            String audioUrl = item.optString("audioUrl", "");
            if (!audioUrl.isEmpty() && !"null".equals(audioUrl) && safeBlobUrl(audioUrl)) {
                String audioExt = audioUrl.toLowerCase().contains(".m4a") ? ".m4a" : ".opus";
                File audio = new File(directory, base + audioExt);
                if (!audio.isFile() || audio.length() == 0) download(audioUrl, audio, 12L * 1024L * 1024L);
                if (audio.isFile() && audio.length() > 0) audioPath = audio.getAbsolutePath();
            }

            JSONObject saved = new JSONObject(item.toString());
            saved.put("localPath", media.getAbsolutePath());
            saved.put("audioPath", audioPath);
            cachedItems.put(saved);
            total++;

            if (initialized && !known.contains(id)) {
                added++;
                if (latestTitle.isEmpty()) latestTitle = item.optString("title", "Nova mídia do Telegram");
            }
            updatedIds.add(id);
        }

        // Preserva o histórico local, com limite para não crescer indefinidamente.
        JSONArray previous = new JSONArray(prefs.getString(KEY_ITEMS, "[]"));
        for (int i = 0; i < previous.length() && cachedItems.length() < 100; i++) {
            JSONObject old = previous.optJSONObject(i);
            if (old == null) continue;
            String id = old.optString("id", "");
            boolean exists = false;
            for (int j = 0; j < cachedItems.length(); j++) {
                if (id.equals(cachedItems.optJSONObject(j).optString("id", ""))) { exists = true; break; }
            }
            if (!exists && new File(old.optString("localPath", "")).isFile()) cachedItems.put(old);
        }

        prefs.edit()
                .putStringSet(KEY_IDS, updatedIds)
                .putBoolean(KEY_READY, true)
                .putString(KEY_ITEMS, cachedItems.toString())
                .putLong("last_sync", System.currentTimeMillis())
                .apply();

        if (added > 0 && AppState.notifyNewStickersEnabled(context)
                && AppState.notificationsGranted(context)) {
            String message = added == 1
                    ? latestTitle + " já está disponível no catálogo do app."
                    : added + " novas mídias do Telegram já estão disponíveis no catálogo.";
            AppState.postNotification(context, "Novidade no GSO Figurinhas", message);
        }
        return new SyncResult(total, added, latestTitle);
    }

    static List<JSONObject> getItems(Context context) {
        List<JSONObject> result = new ArrayList<>();
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_ITEMS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item != null && new File(item.optString("localPath", "")).isFile()) result.add(item);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    static long lastSync(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("last_sync", 0);
    }

    private static boolean safeBlobUrl(String value) {
        try {
            Uri uri = Uri.parse(value);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && host != null
                    && (host.endsWith(".public.blob.vercel-storage.com")
                    || host.equals("public.blob.vercel-storage.com"));
        } catch (Exception e) {
            return false;
        }
    }

    private static String extensionFor(JSONObject item, String url) {
        String lower = url.toLowerCase();
        if (lower.contains(".mp4")) return ".mp4";
        if (lower.contains(".webp")) return ".webp";
        if (lower.contains(".png")) return ".png";
        if (lower.contains(".jpeg") || lower.contains(".jpg")) return ".jpg";
        String type = item.optString("mediaType", "").toLowerCase();
        if (type.contains("mp4")) return ".mp4";
        if (type.contains("webp")) return ".webp";
        if (type.contains("png")) return ".png";
        if (type.contains("jpeg")) return ".jpg";
        return type.contains("image") ? ".jpg" : null;
    }

    private static String safeName(String id) {
        return id.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private static boolean download(String address, File destination, long maxBytes) {
        File temp = new File(destination.getParentFile(), destination.getName() + ".part");
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(address).openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(25000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "GSO-Figurinhas-Android/22");
            if (c.getResponseCode() != 200) return false;
            long length = c.getContentLength();
            if (length > maxBytes) return false;
            try (InputStream in = new BufferedInputStream(c.getInputStream());
                 FileOutputStream out = new FileOutputStream(temp)) {
                byte[] buffer = new byte[16384];
                int n;
                long total = 0;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > maxBytes) throw new IllegalStateException("Arquivo acima do limite");
                    out.write(buffer, 0, n);
                }
                out.flush();
            }
            if (!temp.isFile() || temp.length() == 0) return false;
            if (destination.exists()) destination.delete();
            return temp.renameTo(destination);
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
            if (temp.exists()) temp.delete();
        }
    }
}
