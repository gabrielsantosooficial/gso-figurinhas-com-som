package com.gabrielsantosooficial.figurinhas;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Biblioteca local sincronizada com as mídias que o bot publica no site GSO. */
public class TelegramMediaActivity extends Activity {
    private LinearLayout content;
    private TextView status;
    private Button refresh;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 18);
        content.setPadding(pad, pad, pad, Ui.dp(this, 28));
        scroll.addView(content);
        setContentView(scroll);
        render();
        syncNow();
    }

    private void render() {
        content.removeAllViews();
        TextView title = Ui.text(this, "Catálogo do Telegram", 25, Ui.INK, true);
        content.addView(title);
        TextView subtitle = Ui.text(this,
                "As fotos e os vídeos publicados pelo @GSOFigurinhasBot aparecem aqui automaticamente.",
                14, Ui.MUTED, false);
        subtitle.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 14));
        content.addView(subtitle);

        LinearLayout top = Ui.card(this);
        top.setLayoutParams(Ui.matchWrap(this, 8));
        status = Ui.text(this, "Catálogo sincronizado neste aparelho.", 13, Ui.MUTED, false);
        top.addView(status);
        refresh = Ui.primary(this, "Sincronizar agora");
        refresh.setLayoutParams(Ui.matchWrap(this, 10));
        refresh.setOnClickListener(v -> syncNow());
        top.addView(refresh);
        content.addView(top);

        List<JSONObject> items = TelegramCatalog.getItems(this);
        TextView count = Ui.text(this, items.size() + (items.size() == 1
                ? " publicação disponível" : " publicações disponíveis"), 18, Ui.INK, true);
        count.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 8));
        content.addView(count);

        if (items.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.text(this, "Ainda não há mídias baixadas", 16, Ui.INK, true));
            TextView body = Ui.text(this,
                    "Toque em Sincronizar agora. Quando o bot publicar uma nova mídia, ela será baixada para esta biblioteca.",
                    14, Ui.MUTED, false);
            body.setPadding(0, Ui.dp(this, 5), 0, 0);
            empty.addView(body);
            content.addView(empty);
            return;
        }

        for (JSONObject item : items) addItem(item);
    }

    private void addItem(JSONObject item) {
        String path = item.optString("localPath", "");
        File file = new File(path);
        if (!file.isFile()) return;
        String kind = item.optString("kind", "").toLowerCase();
        boolean video = "video".equals(kind) || path.toLowerCase().endsWith(".mp4");
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 10));

        ImageView preview = new ImageView(this);
        preview.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 190)));
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bitmap = makePreview(file, video);
        if (bitmap != null) preview.setImageBitmap(bitmap);
        else preview.setBackground(Ui.rounded(Ui.MINT, 18, this));
        card.addView(preview);

        String label = item.optString("title", video ? "Vídeo do Telegram" : "Foto do Telegram");
        TextView name = Ui.text(this, label, 16, Ui.INK, true);
        name.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 3));
        card.addView(name);
        String date = item.optString("createdAt", "");
        String dateLabel = "";
        try {
            SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            parser.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date parsed = parser.parse(date);
            if (parsed != null) dateLabel = new SimpleDateFormat("dd/MM/yyyy · HH:mm", new Locale("pt", "BR")).format(parsed);
        } catch (Exception ignored) {}
        TextView meta = Ui.text(this,
                (video ? "VÍDEO" : "FOTO") + (dateLabel.isEmpty() ? "" : " · " + dateLabel)
                        + (item.optString("audioPath", "").isEmpty() ? "" : " · ÁUDIO"),
                11, Ui.MUTED, true);
        card.addView(meta);

        Button create = Ui.primary(this, video ? "Criar figurinha com som" : "Criar figurinha estática");
        create.setLayoutParams(Ui.matchWrap(this, 12));
        create.setOnClickListener(v -> openInEditor(file, video));
        card.addView(create);
        content.addView(card);
    }

    private Bitmap makePreview(File file, boolean video) {
        try {
            if (video) {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                retriever.setDataSource(file.getAbsolutePath());
                Bitmap frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                retriever.release();
                return frame;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 2;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        } catch (Exception e) {
            return null;
        }
    }

    private void openInEditor(File file, boolean video) {
        Intent intent = new Intent(this, EditorActivity.class);
        intent.putExtra(EditorActivity.EXTRA_TELEGRAM_MEDIA_PATH, file.getAbsolutePath());
        intent.putExtra(EditorActivity.EXTRA_TELEGRAM_MEDIA_KIND, video ? "video" : "photo");
        startActivity(intent);
    }

    private void syncNow() {
        if (refresh != null) refresh.setEnabled(false);
        if (status != null) status.setText("Consultando o catálogo e baixando novidades…");
        TelegramCatalog.syncAsync(this, () -> runOnUiThread(() -> {
            if (isFinishing()) return;
            render();
            if (status != null) status.setText("Última verificação: "
                    + new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        }));
    }
}
