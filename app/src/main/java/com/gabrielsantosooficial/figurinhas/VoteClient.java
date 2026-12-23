package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Votação GLOBAL. Não existe fallback para SharedPreferences:
 * se a API falhar, a interface informa que não conseguiu votar.
 */
final class VoteClient {
    private static final String API =
            "https://ynnfpfayymavqpbqwmfk.supabase.co/functions/v1/gso-sticker-hub";
    private static final String PREFS = "gso_global_voting";
    private static final String DEVICE_KEY = "anonymous_device_id";
    private static final Map<String, Integer> COUNTS =
            Collections.synchronizedMap(new HashMap<>());
    private static final Set<String> MINE =
            Collections.synchronizedSet(new HashSet<>());
    private static final Set<String> LOADED =
            Collections.synchronizedSet(new HashSet<>());
    private static final Set<String> LOADING =
            Collections.synchronizedSet(new HashSet<>());

    interface Callback {
        void onComplete(boolean success, String message);
    }

    private VoteClient() { }

    static String deviceId(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = prefs.getString(DEVICE_KEY, "");
        if (id == null || id.length() < 16) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString(DEVICE_KEY, id).apply();
        }
        return id;
    }

    static void invalidate() { synchronized (LOADED) { LOADED.clear(); } }

    static boolean isLoaded(List<String> keys) {
        synchronized (LOADED) { return LOADED.containsAll(keys); }
    }

    static void load(Context context, List<String> keys, Callback callback) {
        List<String> missing = new ArrayList<>();
        synchronized (LOADED) {
            for (String key : keys) if (!LOADED.contains(key)) missing.add(key);
        }
        if (missing.isEmpty()) {
            if (callback != null) callback.onComplete(true, "");
            return;
        }
        synchronized (LOADING) {
            List<String> fresh = new ArrayList<>();
            for (String key : missing) if (LOADING.add(key)) fresh.add(key);
            if (fresh.isEmpty()) return;
            missing = fresh;
        }
        final List<String> requestKeys = missing;
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            boolean ok = true;
            String error = "Não foi possível carregar a votação global.";
            try {
                for (int start = 0; start < requestKeys.size(); start += 100) {
                    List<String> batch = requestKeys.subList(start,
                            Math.min(start + 100, requestKeys.size()));
                    StringBuilder joined = new StringBuilder();
                    for (String key : batch) {
                        if (joined.length() > 0) joined.append(",");
                        joined.append(key);
                    }
                    String query = "deviceId=" + enc(deviceId(app))
                            + "&keys=" + enc(joined.toString());
                    JSONObject response = request("GET", API + "?" + query, null);
                    if (!response.optBoolean("ok")) throw new IllegalStateException("Resposta inválida");
                    JSONObject votes = response.optJSONObject("votes");
                    if (votes != null) {
                        for (String key : batch) COUNTS.put(key, votes.optInt(key, 0));
                    }
                    JSONArray mine = response.optJSONArray("mine");
                    if (mine != null) {
                        Set<String> voted = new HashSet<>();
                        for (int i = 0; i < mine.length(); i++) voted.add(mine.optString(i));
                        for (String key : batch) {
                            if (voted.contains(key)) MINE.add(key);
                            else MINE.remove(key);
                        }
                    }
                    synchronized (LOADED) { LOADED.addAll(batch); }
                }
            } catch (Exception e) {
                ok = false;
                error = e.getMessage() == null ? error : error + " " + e.getMessage();
            } finally {
                synchronized (LOADING) { LOADING.removeAll(requestKeys); }
                if (callback != null) callback.onComplete(ok, error);
            }
        }, "gso-global-votes-load").start();
    }

    static int count(String key) {
        Integer value = COUNTS.get(key);
        return value == null ? 0 : value;
    }

    static boolean hasVoted(String key) {
        return MINE.contains(key);
    }

    static int totalVotes() {
        int total = 0;
        synchronized (COUNTS) {
            for (Integer value : COUNTS.values()) if (value != null) total += value;
        }
        return total;
    }

    static void toggle(Context context, String key, Callback callback) {
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            String message = "Não foi possível registrar seu voto no servidor.";
            try {
                JSONObject body = new JSONObject();
                body.put("action", "vote");
                body.put("stickerId", key);
                body.put("deviceId", deviceId(app));
                JSONObject response = request("POST", API, body);
                if (!response.optBoolean("ok")) throw new IllegalStateException("Servidor recusou o voto");
                boolean voted = response.optBoolean("voted");
                COUNTS.put(key, response.optInt("votes", 0));
                if (voted) MINE.add(key); else MINE.remove(key);
                LOADED.add(key);
                ok = true;
                message = "";
            } catch (Exception e) {
                message = e.getMessage() == null ? message : message + " " + e.getMessage();
            }
            if (callback != null) callback.onComplete(ok, message);
        }, "gso-global-vote-toggle").start();
    }

    private static JSONObject request(String method, String url, JSONObject body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(18000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Cache-Control", "no-cache");
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
        }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream();
        String response;
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            response = new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            connection.disconnect();
        }
        if (status < 200 || status >= 300)
            throw new IllegalStateException("HTTP " + status);
        return new JSONObject(response);
    }

    private static String enc(String value) throws Exception {
        return URLEncoder.encode(value, "UTF-8");
    }
}
