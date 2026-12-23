package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class CloudStickerClient {
    private static final String API = "https://ynnfpfayymavqpbqwmfk.supabase.co/functions/v1/gso-sticker-hub";

    interface PublishCallback {
        void onResult(boolean success, JSONObject result, String error);
    }

    private CloudStickerClient() {}

    static void publish(Context context, String title, File webp, File audio,
                        boolean animated, PublishCallback callback) {
        Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                if (webp == null || !webp.isFile() || webp.length() <= 0 || webp.length() > 2L * 1024L * 1024L)
                    throw new IllegalStateException("A figurinha precisa ser WebP e ter até 2 MB.");
                if (audio != null && (!audio.isFile() || audio.length() > 512L * 1024L))
                    throw new IllegalStateException("O áudio precisa ter até 512 KB.");
                JSONObject body = new JSONObject();
                body.put("action", "publish_app");
                body.put("deviceId", VoteClient.deviceId(app));
                body.put("id", "app_" + UUID.randomUUID().toString().replace("-", ""));
                body.put("title", title == null || title.trim().isEmpty() ? "Nova figurinha GSO" : title.trim());
                body.put("animated", animated);
                body.put("webpBase64", Base64.encodeToString(read(webp), Base64.NO_WRAP));
                if (audio != null && audio.isFile()) body.put("audioBase64", Base64.encodeToString(read(audio), Base64.NO_WRAP));
                JSONObject response = request("POST", API, body);
                if (!response.optBoolean("ok")) throw new IllegalStateException(response.optString("error", "O servidor não publicou a figurinha."));
                if (callback != null) callback.onResult(true, response, "");
            } catch (Exception e) {
                if (callback != null) callback.onResult(false, null,
                        e.getMessage() == null ? "Falha ao publicar no GSO." : e.getMessage());
            }
        }, "gso-cloud-publish").start();
    }

    static void broadcast(Context context, String password, String title, String message,
                          PublishCallback callback) {
        new Thread(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("action", "admin_broadcast");
                body.put("password", password == null ? "" : password);
                body.put("title", title == null ? "" : title.trim());
                body.put("message", message == null ? "" : message.trim());
                JSONObject response = request("POST", API, body);
                if (!response.optBoolean("ok"))
                    throw new IllegalStateException(response.optString("error", "O servidor não confirmou o envio."));
                if (callback != null) callback.onResult(true, response, "");
            } catch (Exception e) {
                if (callback != null) callback.onResult(false, null,
                        e.getMessage() == null ? "Falha no envio global." : e.getMessage());
            }
        }, "gso-admin-broadcast").start();
    }

    static JSONArray list(Context context) throws Exception {
        return listEndpoint(context, false);
    }

    static JSONArray listMine(Context context) throws Exception {
        return listEndpoint(context, true);
    }

    private static JSONArray listEndpoint(Context context, boolean mine) throws Exception {
        String url = API + "?deviceId=" + URLEncoder.encode(VoteClient.deviceId(context), "UTF-8")
                + "&source=app" + (mine ? "&mine=1" : "");
        JSONObject response = request("GET", url, null);
        if (!response.optBoolean("ok")) throw new IllegalStateException("Não foi possível carregar a comunidade.");
        JSONArray items = response.optJSONArray("items");
        return items == null ? new JSONArray() : items;
    }

    static void setVisibility(Context context, String id, boolean makePublic,
                              PublishCallback callback) {
        new Thread(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("action", "set_visibility");
                body.put("deviceId", VoteClient.deviceId(context));
                body.put("id", id);
                body.put("visibility", makePublic ? "public" : "private");
                JSONObject response = request("POST", API, body);
                if (!response.optBoolean("ok"))
                    throw new IllegalStateException(response.optString("error", "Não foi possível alterar a visibilidade."));
                if (callback != null) callback.onResult(true, response, "");
            } catch (Exception e) {
                if (callback != null) callback.onResult(false, null,
                        e.getMessage() == null ? "Falha ao alterar a visibilidade." : e.getMessage());
            }
        }, "gso-sticker-visibility").start();
    }

    static File download(String address, File destination, long maxBytes) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(20000);
        connection.setInstanceFollowRedirects(true);
        try {
            int status = connection.getResponseCode();
            if (status != 200) throw new IllegalStateException("Download HTTP " + status);
            if (connection.getContentLength() > maxBytes) throw new IllegalStateException("Arquivo acima do limite.");
            File parent = destination.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.isDirectory())
                throw new IllegalStateException("Sem espaço para salvar.");
            try (InputStream in = connection.getInputStream();
                 java.io.FileOutputStream out = new java.io.FileOutputStream(destination)) {
                byte[] buffer = new byte[8192];
                long total = 0;
                int n;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > maxBytes) throw new IllegalStateException("Arquivo acima do limite.");
                    out.write(buffer, 0, n);
                }
            }
            if (!destination.isFile() || destination.length() == 0) throw new IllegalStateException("Download vazio.");
            return destination;
        } finally {
            connection.disconnect();
        }
    }

    private static byte[] read(File file) throws Exception {
        try (InputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    private static JSONObject request(String method, String address, JSONObject body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(25000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Cache-Control", "no-cache");
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
        }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
        String response;
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            response = new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally { connection.disconnect(); }
        if (status < 200 || status >= 300) {
            try { throw new IllegalStateException(new JSONObject(response).optString("error", "HTTP " + status)); }
            catch (org.json.JSONException ignored) { throw new IllegalStateException("HTTP " + status); }
        }
        return new JSONObject(response);
    }
}
