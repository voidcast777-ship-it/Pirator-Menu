package com.darkangel.piratormenu;

import android.content.Context;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

/** Builds the WebView that runs the editor (index.html in assets). */
final class Editor {
    static final String URL = "https://appassets.androidplatform.net/assets/index.html";

    static class Bridge {
        private final Context c;
        private final Runnable hide;
        Bridge(Context c, Runnable hide) { this.c = c; this.hide = hide; }
        @JavascriptInterface public void saveExport(String name, String base64) {
            ExportHandler.handle(c, name, base64, hide);
        }
        @JavascriptInterface public boolean isNative() { return true; }
    }

    static WebView create(Context ctx, Runnable hideOnExport) {
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(ctx.getApplicationContext()))
                .build();
        WebView w = new WebView(ctx);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        w.setBackgroundColor(0xFF0A141D);
        w.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
        });
        w.addJavascriptInterface(new Bridge(ctx.getApplicationContext(), hideOnExport), "AndroidBridge");
        w.loadUrl(URL);
        return w;
    }
}
