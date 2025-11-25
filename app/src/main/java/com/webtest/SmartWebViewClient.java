package com.webtest;

import android.graphics.Bitmap;
import android.net.Uri;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.util.regex.Pattern;

public class SmartWebViewClient extends WebViewClient {
    private final MainActivity activity;
    private final String originalDomain;
    // Regex for video files: .m3u8, .mp4, .mkv, .webm
    // Exclude segments: .ts, .m4s
    private static final Pattern VIDEO_PATTERN = Pattern.compile(".*\\.(m3u8|mp4|mkv|webm|mpd)(\\?.*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SEGMENT_PATTERN = Pattern.compile(".*\\.(ts|m4s)(\\?.*)?$", Pattern.CASE_INSENSITIVE);

    public SmartWebViewClient(MainActivity activity, String originalDomain) {
        this.activity = activity;
        this.originalDomain = originalDomain;
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        String url = request.getUrl().toString();
        String host = request.getUrl().getHost();

        if (host != null && !host.contains(originalDomain)) {
            activity.showRedirectionDialog(url);
            return true; // Block loading until user approves
        }
        return false;
    }

    @Override
    public void onPageStarted(WebView view, String url, Bitmap favicon) {
        super.onPageStarted(view, url, favicon);
        activity.logStatus("Loading: " + url);
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        super.onPageFinished(view, url);
        activity.logStatus("Page Finished: " + url);

        // Inject JS to check for Cloudflare DOM elements
        // Cookie check is done in Java (CookieManager) to support HttpOnly cookies
        String js = "javascript:(function() {" +
                "   try {" +
                "       var cfForm = document.getElementById('challenge-form');" +
                "       var cfSpinner = document.getElementById('cf-spinner');" +
                "       var isDetected = (cfForm != null || cfSpinner != null);" +
                "       window.Android.onCloudflareDetected(isDetected);" +
                "       if (!isDetected) {" +
                "           window.Android.onHtmlExtracted(document.documentElement.outerHTML, '');" +
                "       }" +
                "   } catch (e) {" +
                "       console.error('JS Error:', e);" +
                "   }" +
                "})()";
        view.evaluateJavascript(js, null);
    }

    @Override
    public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
        super.onReceivedError(view, errorCode, description, failingUrl);
        activity.logStatus("Error: " + description + " (" + errorCode + ")");
    }

    @Override
    public void onReceivedHttpError(WebView view, WebResourceRequest request,
            android.webkit.WebResourceResponse errorResponse) {
        super.onReceivedHttpError(view, request, errorResponse);
        activity.logStatus("HTTP Error: " + errorResponse.getStatusCode());
    }

    @Override
    public void onLoadResource(WebView view, String url) {
        super.onLoadResource(view, url);
        if (VIDEO_PATTERN.matcher(url).matches() && !SEGMENT_PATTERN.matcher(url).matches()) {
            activity.onVideoDetected(url);
        }
    }
}
