package ru.aqara.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.rtsp.RtspMediaSource;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

/** Android TV RTSP playback client for a trusted local HomeKit-to-RTSP bridge. */
public class MainActivity extends Activity {
    private static final String PREFS = "aqara_tv";
    private static final String KEY_STREAM_URL = "stream_url";
    private static final int BG = Color.rgb(13, 17, 23);
    private static final int WHITE = Color.WHITE;
    private static final int MUTED = Color.rgb(177, 188, 202);

    private SharedPreferences prefs;
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView status;
    private TextView address;
    private WifiManager.MulticastLock multicastLock;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN |
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        acquireMulticastLock();
        buildUi();
        createPlayer();
        String url = prefs.getString(KEY_STREAM_URL, "");
        updateAddress(url);
        if (!url.isEmpty()) play(url);
        else setStatus("Укажи RTSP-адрес видеопотока в настройках.");
    }

    private void acquireMulticastLock() {
        WifiManager wifi = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifi != null) {
            multicastLock = wifi.createMulticastLock("AqaraTV");
            multicastLock.setReferenceCounted(false);
            multicastLock.acquire();
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(24, 14, 24, 14);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("Aqara TV", 25, WHITE);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button settings = new Button(this);
        settings.setText("Настройки");
        settings.setTextSize(15);
        settings.setOnClickListener(v -> showSettings());
        header.addView(settings);
        root.addView(header);

        address = label("RTSP: не настроен", 13, MUTED);
        root.addView(address);

        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        LinearLayout.LayoutParams videoParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        videoParams.topMargin = 8;
        videoParams.bottomMargin = 8;
        root.addView(playerView, videoParams);

        status = label("Ожидание видеопотока", 15, MUTED);
        status.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(status);
        setContentView(root);
    }

    private TextView label(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(4, 8, 4, 8);
        return t;
    }

    private void createPlayer() {
        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_BUFFERING) setStatus("Подключаюсь к видеопотоку…");
                else if (state == Player.STATE_READY) setStatus("Видео подключено");
                else if (state == Player.STATE_ENDED) setStatus("Поток завершён");
            }
            @Override public void onPlayerError(PlaybackException error) {
                String message = error.getCause() == null ? error.getMessage() : error.getCause().getMessage();
                setStatus("Ошибка видеопотока: " + (message == null ? error.errorCodeName : message));
            }
        });
    }

    private void play(String url) {
        if (url == null || url.trim().isEmpty()) {
            setStatus("Сначала укажи RTSP-адрес.");
            return;
        }
        String clean = url.trim();
        if (!clean.startsWith("rtsp://")) {
            setStatus("Нужен адрес, начинающийся с rtsp://");
            return;
        }
        updateAddress(clean);
        setStatus("Подключаюсь к камере…");
        try {
            MediaItem item = MediaItem.fromUri(clean);
            RtspMediaSource source = new RtspMediaSource.Factory()
                .setForceUseRtpTcp(true)
                .createMediaSource(item);
            player.setMediaSource(source);
            player.prepare();
            player.play();
        } catch (Exception e) {
            setStatus("Не удалось открыть поток: " + e.getMessage());
        }
    }

    private void showSettings() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(prefs.getString(KEY_STREAM_URL, ""));
        input.setHint("rtsp://IP-АДРЕС:8554/путь");
        input.setTextSize(17);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        new AlertDialog.Builder(this)
            .setTitle("Адрес видеопотока")
            .setMessage("Вставь RTSP-адрес, который выдаёт Scrypted / Rebroadcast. Это не IP-адрес самого звонка.")
            .setView(input)
            .setNegativeButton("Отмена", (d, w) -> { })
            .setNeutralButton("Открыть", (d, w) -> {
                String url = input.getText().toString().trim();
                prefs.edit().putString(KEY_STREAM_URL, url).apply();
                play(url);
            })
            .setPositiveButton("Сохранить", (d, w) -> {
                String url = input.getText().toString().trim();
                prefs.edit().putString(KEY_STREAM_URL, url).apply();
                updateAddress(url);
                setStatus(url.isEmpty() ? "RTSP-адрес не задан." : "Адрес сохранён.");
            })
            .show();
    }

    private void updateAddress(String url) {
        if (address != null) address.setText(url == null || url.isEmpty() ? "RTSP: не настроен" : "Источник: " + url);
    }

    private void setStatus(String value) {
        if (status != null) status.setText(value);
    }

    @Override protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override protected void onDestroy() {
        if (player != null) {
            player.release();
            player = null;
        }
        if (multicastLock != null && multicastLock.isHeld()) multicastLock.release();
        super.onDestroy();
    }
}
