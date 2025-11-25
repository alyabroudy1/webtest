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
    // private static final String TARGET_URL = "https://cima4u.info"; // Example
    // Cloudflare site
    private static final String TARGET_URL = "https://www.laroza.now/search.php?keywords=%D8%A7%D9%8A%D9%84%D9%88%D9%84&video-id="; // Example
//    private static final String TARGET_URL = "https://www.faselhds.biz/movies"; // Example
    // Cloudflare
    // site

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
            if (url == null) {
                logStatus("WARNING: WebView URL is null, cannot extract cookies.");
                return;
            }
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
        // Capture values on UI thread
        final String userAgent = webView.getSettings().getUserAgentString();
        final String currentUrl = webView.getUrl();
        final String cookies = (currentUrl != null) ? android.webkit.CookieManager.getInstance().getCookie(currentUrl)
                : null;

        // Run network check on background thread
        new Thread(() -> {
            try {
                java.net.HttpURLConnection connection = (java.net.HttpURLConnection) new java.net.URL(url)
                        .openConnection();
                connection.setRequestMethod("HEAD");

                // Add cookies if available
                if (cookies != null) {
                    connection.setRequestProperty("Cookie", cookies);
                }
                connection.setRequestProperty("User-Agent", userAgent);

                connection.connect();
                long contentLength = connection.getContentLengthLong();
                connection.disconnect();

                // Filter out videos smaller than 5MB (5 * 1024 * 1024 bytes)
                if (contentLength > 0 && contentLength < 5 * 1024 * 1024) {
                    runOnUiThread(() -> logStatus("IGNORED AD (Size: " + contentLength + " bytes): " + url));
                    return;
                }

                // If valid, launch player on UI thread
                runOnUiThread(() -> {
                    logStatus("VIDEO DETECTED (Size: " + (contentLength > 0 ? contentLength : "Unknown") + "): " + url);

                    // Launch PlayerActivity
                    android.content.Intent intent = new android.content.Intent(this, PlayerActivity.class);
                    intent.putExtra("VIDEO_URL", url);
                    intent.putExtra("COOKIES", cookies);

                    startActivity(intent);
                    Toast.makeText(this, "Video Found!", Toast.LENGTH_SHORT).show();
                });

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> logStatus("Error checking video size: " + e.getMessage()));
            }
        }).start();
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