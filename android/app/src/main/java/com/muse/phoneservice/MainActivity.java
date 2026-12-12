package com.muse.phoneservice;

import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.File;
import java.text.DecimalFormat;

/**
 * Panduan Servis HP — WebView offline (assets/index.html) + jembatan tool asli:
 * info perangkat, baterai, penyimpanan/RAM. Semua tool di sini memakai API
 * Android resmi dan tidak butuh root. Reboot ke recovery/download TIDAK bisa
 * dilakukan aplikasi biasa (butuh izin sistem/root), jadi di panduan hanya
 * diberikan kombinasi tombol + perintah ADB untuk dijalankan dari PC.
 */
public class MainActivity extends AppCompatActivity {

    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                // Link eksternal (http/https) dibuka di browser, bukan di WebView.
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    return true;
                }
                return false;
            }
        });
        webView.setWebChromeClient(new WebChromeClient());
        webView.addJavascriptInterface(new ToolBridge(this), "AndroidTool");
        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    public static class ToolBridge {
        private final Context ctx;

        ToolBridge(Context ctx) {
            this.ctx = ctx;
        }

        private static String fmt(long bytes) {
            if (bytes <= 0) return "0 B";
            String[] u = {"B", "KB", "MB", "GB", "TB"};
            int i = (int) (Math.log(bytes) / Math.log(1024));
            return new DecimalFormat("#.#").format(bytes / Math.pow(1024, i)) + " " + u[i];
        }

        @JavascriptInterface
        public String getDeviceInfo() {
            try {
                JSONObject o = new JSONObject();
                o.put("Merek", Build.MANUFACTURER + " " + Build.BRAND);
                o.put("Model", Build.MODEL);
                o.put("Perangkat", Build.DEVICE);
                o.put("Android", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
                o.put("Patch keamanan", Build.VERSION.SECURITY_PATCH);
                o.put("Chipset / hardware", Build.HARDWARE);
                o.put("CPU", Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "-");
                o.put("Jumlah core CPU", Runtime.getRuntime().availableProcessors());
                o.put("RAM total", fmt(getTotalRam()));
                ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                o.put("RAM tersedia", fmt(mi.availMem));
                o.put("RAM hampir habis", mi.lowMemory ? "YA — tutup aplikasi / restart" : "Tidak");
                File path = Environment.getDataDirectory();
                StatFs st = new StatFs(path.getPath());
                long total = st.getBlockCountLong() * st.getBlockSizeLong();
                long free = st.getAvailableBlocksLong() * st.getBlockSizeLong();
                o.put("Penyimpanan internal total", fmt(total));
                o.put("Penyimpanan internal bebas", fmt(free));
                o.put("Penyimpanan hampir penuh", free < 1024L * 1024 * 1024 ? "YA — di bawah 1 GB, bersihkan dulu" : "Tidak");
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        private long getTotalRam() {
            try {
                ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                return mi.totalMem;
            } catch (Exception e) {
                return 0;
            }
        }

        @JavascriptInterface
        public String getBatteryInfo() {
            try {
                IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
                Intent b = ctx.registerReceiver(null, f);
                JSONObject o = new JSONObject();
                if (b != null) {
                    int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                    int pct = level >= 0 && scale > 0 ? (level * 100 / scale) : -1;
                    o.put("Level baterai", pct >= 0 ? pct + "%" : "-");
                    int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                    String st = "Tidak diketahui";
                    if (status == BatteryManager.BATTERY_STATUS_CHARGING) st = "Mengisi daya";
                    else if (status == BatteryManager.BATTERY_STATUS_DISCHARGING) st = "Dipakai (tidak mengisi)";
                    else if (status == BatteryManager.BATTERY_STATUS_FULL) st = "Penuh";
                    else if (status == BatteryManager.BATTERY_STATUS_NOT_CHARGING) st = "Tidak mengisi";
                    o.put("Status", st);
                    int health = b.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
                    String h = "Tidak diketahui";
                    if (health == BatteryManager.BATTERY_HEALTH_GOOD) h = "Baik";
                    else if (health == BatteryManager.BATTERY_HEALTH_OVERHEAT) h = "Panas berlebih";
                    else if (health == BatteryManager.BATTERY_HEALTH_DEAD) h = "Mati/rusak";
                    else if (health == BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE) h = "Tegangan berlebih";
                    else if (health == BatteryManager.BATTERY_HEALTH_COLD) h = "Terlalu dingin";
                    o.put("Kesehatan baterai", h);
                    int temp = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
                    o.put("Suhu baterai", temp >= 0 ? (temp / 10.0) + " °C" : "-");
                    int volt = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
                    o.put("Tegangan", volt > 0 ? (volt / 1000.0) + " V" : "-");
                    String tech = b.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
                    o.put("Teknologi", tech != null ? tech : "-");
                    int plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                    String ch = "Tidak tercolok";
                    if (plugged == BatteryManager.BATTERY_PLUGGED_USB) ch = "USB";
                    else if (plugged == BatteryManager.BATTERY_PLUGGED_AC) ch = "Charger AC";
                    else if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) ch = "Wireless";
                    o.put("Sumber pengisian", ch);
                }
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void copyText(String text) {
            try {
                ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Panduan Servis HP", text));
                Toast.makeText(ctx, "Disalin: " + text, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(ctx, "Gagal menyalin", Toast.LENGTH_SHORT).show();
            }
        }

        @JavascriptInterface
        public void openLink(String url) {
            try {
                ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception e) {
                Toast.makeText(ctx, "Tidak bisa membuka link", Toast.LENGTH_SHORT).show();
            }
        }

        @JavascriptInterface
        public void showToast(String msg) {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
        }
    }
}
