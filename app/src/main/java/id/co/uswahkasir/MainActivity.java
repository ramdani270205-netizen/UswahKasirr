package id.co.uswahkasir;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

public class MainActivity extends Activity {
    private static final String APP_URL = "file:///android_asset/index.html";
    private static final String UPDATE_URL = "https://raw.githubusercontent.com/ramdani270205-netizen/UswahKasirr/main/index.html";
    private static final int MAX_UPDATE_BYTES = 5 * 1024 * 1024;
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(2, 132, 199));
        getWindow().setNavigationBarColor(Color.rgb(255, 255, 255));
        getWindow().getDecorView().setSystemUiVisibility(0);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.WHITE);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (request != null && APP_URL.equals(request.getUrl().toString())) {
                    File updatedApp = getUpdatedAppFile();
                    if (updatedApp.isFile()) {
                        try {
                            return new WebResourceResponse(
                                "text/html",
                                "UTF-8",
                                new FileInputStream(updatedApp)
                            );
                        } catch (Exception ignored) {
                            // Fall back to the APK's built-in page if the update cannot be read.
                        }
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }
        });
        setContentView(webView);

        if (savedInstanceState == null) {
            webView.loadUrl(APP_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }

        // Download updates in the background. They are applied on the next app launch,
        // avoiding a page reload while a transaction may be in progress.
        Thread updateThread = new Thread(this::downloadAppUpdate, "uswah-app-updater");
        updateThread.setDaemon(true);
        updateThread.start();
    }

    private File getUpdatedAppFile() {
        File directory = new File(getFilesDir(), "web-update");
        return new File(directory, "index.html");
    }

    private void downloadAppUpdate() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(UPDATE_URL).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setUseCaches(false);
            connection.setRequestProperty("Cache-Control", "no-cache");
            connection.setRequestProperty("User-Agent", "UswahKasir-Android-Updater");
            connection.connect();

            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return;

            byte[] downloaded;
            try (InputStream input = connection.getInputStream()) {
                downloaded = readLimited(input, MAX_UPDATE_BYTES);
            }
            if (!looksLikeHtml(downloaded)) return;

            File target = getUpdatedAppFile();
            byte[] current = null;
            if (target.isFile()) {
                try (InputStream input = new FileInputStream(target)) {
                    current = readLimited(input, MAX_UPDATE_BYTES);
                }
            } else {
                try (InputStream input = getAssets().open("index.html")) {
                    current = readLimited(input, MAX_UPDATE_BYTES);
                }
            }
            if (current != null && sha256(current).equals(sha256(downloaded))) return;

            File directory = target.getParentFile();
            if (!directory.exists() && !directory.mkdirs()) return;
            File temporary = new File(directory, "index.html.download");
            try (FileOutputStream output = new FileOutputStream(temporary)) {
                output.write(downloaded);
                output.getFD().sync();
            }

            if (target.exists() && !target.delete()) {
                temporary.delete();
                return;
            }
            if (!temporary.renameTo(target)) temporary.delete();
        } catch (Exception ignored) {
            // Offline, server unavailable, or invalid update: keep the last working version.
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private byte[] readLimited(InputStream input, int limit) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > limit) throw new IllegalStateException("Update file is too large");
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }

    private boolean looksLikeHtml(byte[] data) {
        String start = new String(data, 0, Math.min(data.length, 300),
            java.nio.charset.StandardCharsets.UTF_8).trim().toLowerCase();
        return start.startsWith("<!doctype html") || start.startsWith("<html");
    }

    private String sha256(byte[] data) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder result = new StringBuilder();
        for (byte value : digest) result.append(String.format("%02x", value & 0xff));
        return result.toString();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
