package ru.aqara.tv;

import android.app.Activity;
import android.net.wifi.WifiManager;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** First-stage diagnostic shell: discovers HomeKit HAP accessories on the local LAN. */
public class MainActivity extends Activity {
    private NsdManager nsd;
    private WifiManager.MulticastLock multicastLock;
    private NsdManager.DiscoveryListener listener;
    private LinearLayout results;
    private TextView status;
    private final List<String> seen = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility( ViewFlags.LAYOUT_STABLE | ViewFlags.LAYOUT_HIDE_NAVIGATION | ViewFlags.LAYOUT_FULLSCREEN | ViewFlags.HIDE_NAVIGATION | ViewFlags.FULLSCREEN | ViewFlags.IMMERSIVE_STICKY );
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 24, 36, 24);
        root.setBackgroundColor(Color.rgb(16,19,24));
        TextView title = text("Aqara TV", 30, Color.WHITE);
        root.addView(title);
        status = text("Поиск HomeKit-устройств в локальной сети…", 18, Color.LTGRAY);
        root.addView(status);
        ScrollView scroll = new ScrollView(this);
        results = new LinearLayout(this); results.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        WifiManager wifi = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifi != null) {
            multicastLock = wifi.createMulticastLock("AqaraTV-mDNS");
            multicastLock.setReferenceCounted(false);
            multicastLock.acquire();
        }
        startDiscovery();
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); t.setPadding(0, 14, 0, 14); return t;
    }

    private void startDiscovery() {
        nsd = (NsdManager) getSystemService(Context.NSD_SERVICE);
        listener = new NsdManager.DiscoveryListener() {
            @Override public void onDiscoveryStarted(String type) { runOnUiThread(() -> status.setText("Ищу службу _hap._tcp…")); }
            @Override public void onServiceFound(NsdServiceInfo service) {
                // Resolve the service to obtain its current host and port; do not assume a fixed port.
                nsd.resolveService(service, new NsdManager.ResolveListener() {
                    @Override public void onResolveFailed(NsdServiceInfo s, int error) {
                        add("Найдено: " + s.getServiceName() + " (не удалось разрешить адрес, код " + error + ")");
                    }
                    @Override public void onServiceResolved(NsdServiceInfo s) {
                        String host = s.getHost() == null ? "адрес неизвестен" : s.getHost().getHostAddress();
                        add("Устройство: " + s.getServiceName() + "\nАдрес: " + host + ":" + s.getPort() + "\nТип: " + s.getServiceType());
                    }
                });
            }
            @Override public void onServiceLost(NsdServiceInfo service) { add("Устройство исчезло из сети: " + service.getServiceName()); }
            @Override public void onDiscoveryStopped(String type) { }
            @Override public void onStartDiscoveryFailed(String type, int error) { runOnUiThread(() -> status.setText("Ошибка запуска поиска: " + error)); stop(); }
            @Override public void onStopDiscoveryFailed(String type, int error) { stop(); }
        };
        try { nsd.discoverServices("_hap._tcp.", NsdManager.PROTOCOL_DNS_SD, listener); }
        catch (Exception e) { status.setText("Не удалось запустить mDNS: " + e.getMessage()); }
    }

    private void add(String line) {
        runOnUiThread(() -> {
            if (!seen.contains(line)) { seen.add(line); TextView item = text(line, 19, Color.WHITE); item.setBackgroundColor(Color.rgb(32,39,49)); results.addView(item); }
            status.setText("Поиск завершён/продолжается. Найдено записей: " + seen.size());
        });
    }
    private void stop() { try { if (nsd != null && listener != null) nsd.stopServiceDiscovery(listener); } catch (Exception ignored) {} }
    @Override protected void onDestroy() {
        stop();
        if (multicastLock != null && multicastLock.isHeld()) multicastLock.release();
        super.onDestroy();
    }

    private static final class ViewFlags {
        static final int LAYOUT_STABLE = 0x00000100, LAYOUT_HIDE_NAVIGATION = 0x00000200, LAYOUT_FULLSCREEN = 0x00000400;
        static final int HIDE_NAVIGATION = 0x00000002, FULLSCREEN = 0x00000004, IMMERSIVE_STICKY = 0x00001000;
    }
}
