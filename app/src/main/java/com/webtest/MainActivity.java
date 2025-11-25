package com.webtest;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private TextView statusLog;
    private ProgressBar progressBar;
    private static final String TAG = "WebTest";
//    private static final String TARGET_URL = "https://cima4u.info"; // Example Cloudflare site
    private static final String TARGET_URL = "https://cima4u.info/%d9%85%d8%b3%d9%84%d8%b3%d9%84-%d8%ad%d9%84%d9%85-%d8%a7%d8%b4%d8%b1%d9%81-%d8%a7%d9%84%d9%85%d9%88%d8%b3%d9%85-%d8%a7%d9%84%d8%ab%d8%a7%d9%86%d9%8a-%d8%a7%d9%84%d8%ad%d9%84%d9%82%d8%a9-4-%d9%85%d8%aa/?wat=1"; // Example Cloudflare site

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webView);
        statusLog = findViewById(R.id.statusLog);
        progressBar = findViewById(R.id.progressBar);

        setupWebView();

        logStatus("Starting... Loading " + TARGET_URL);
        webView.loadUrl(TARGET_URL);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        // Hardware acceleration for Android TV
        // Switched to SOFTWARE to fix 'No available adapters' and Vulkan errors on some
        // devices/emulators
        webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null);

        // Use a modern Android User Agent to avoid platform mismatch triggers
        settings.setUserAgentString(
                "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");

        // Enable Mixed Content (HTTP/HTTPS)
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);

        // Cookie Manager
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new WebAppInterface(this), "Android");
        webView.setWebViewClient(new SmartWebViewClient(this, Uri.parse(TARGET_URL).getHost()));
    }

    public void logStatus(String message) {
        runOnUiThread(() -> {
            statusLog.setText(message + "\n" + statusLog.getText());
            Log.d(TAG, message);
        });
    }

    public void showRedirectionDialog(String url) {
        runOnUiThread(() -> {
            new AlertDialog.Builder(this)
                    .setTitle("External Link")
                    .setMessage("Do you want to visit: " + url)
                    .setPositiveButton("Yes", (dialog, which) -> webView.loadUrl(url))
                    .setNegativeButton("No", null)
                    .show();
        });
    }

    public void onCloudflareDetected(boolean isDetected) {
        runOnUiThread(() -> {
            if (isDetected) {
                logStatus("Cloudflare Check Detected... Waiting...");
            } else {
                logStatus("Cloudflare Check Passed!");
            }
        });
    }

    public void onHtmlExtracted(String html, String jsCookies) {
        runOnUiThread(() -> {
            String url = webView.getUrl();
            String cookies = android.webkit.CookieManager.getInstance().getCookie(url);
            logStatus("HTML Extracted (" + html.length() + " chars)");
            logStatus("Cookies: " + cookies);

            if (cookies != null && cookies.contains("cf_clearance")) {
                logStatus("SUCCESS: cf_clearance found!");
            } else {
                logStatus("WARNING: cf_clearance NOT found yet.");
            }
        });
    }

    public void onVideoDetected(String url) {
        runOnUiThread(() -> {
            logStatus("VIDEO DETECTED: " + url);
            Toast.makeText(this, "Video Found!", Toast.LENGTH_SHORT).show();
            // Here you would handle the video link
        });
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}