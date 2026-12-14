package com.kamal.islamicsearch;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * A conservative shell with no third-party code at all: the page is read out of
 * assets and loaded with a base URL of https://appassets.androidplatform.net/, so
 * it has a normal https origin and its fetch calls behave as they do in a browser.
 * Only framework classes are used, so nothing can be missing at runtime.
 */
public class MainActivity extends Activity {

    private static final String BASE_URL = "https://appassets.androidplatform.net/";
    private static final int REQ_FILE = 1001;

    private WebView web;
    private ValueCallback<Uri[]> pendingFiles;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        /* the composer has to rise with the soft keyboard: the window resizes and
           the WebView with it, so the page's 100dvh follows the visible area */
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        web = new WebView(this);
        web.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.setBackgroundColor(0xFF0B0B0C);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setTextZoom(100);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                return route(req.getUrl());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return route(Uri.parse(url));
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (pendingFiles != null) {
                    pendingFiles.onReceiveValue(null);
                    pendingFiles = null;
                }
                pendingFiles = cb;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                    return true;
                } catch (ActivityNotFoundException e) {
                    pendingFiles = null;
                    return false;
                }
            }
        });

        /* a native key/value store the page can use instead of WebView storage,
           which does not reliably survive the process being killed on some phones */
        web.addJavascriptInterface(new AndroidStore(this), "AndroidStore");
        web.getSettings().setDomStorageEnabled(true);

        String html = readAsset("index.html");
        if (html == null) {
            html = "<html dir=\"rtl\" lang=\"ar\"><body style=\"background:#0b0b0c;color:#ececec;"
                 + "font-family:sans-serif;padding:24px\">تعذر تحميل الصفحة.</body></html>";
        }
        web.loadDataWithBaseURL(BASE_URL, withStoreShim(html), "text/html", "utf-8", null);
    }


    /**
     * The page keeps its keys in localStorage, which on this device does not
     * survive the process being killed. This shim is injected before any of the
     * page's own scripts run and points localStorage at the native store, so the
     * page needs no changes and its data outlives the app.
     */
    private static final String STORE_SHIM =
        "<script>(function(){try{"
      + "if(!window.AndroidStore)return;"
      + "var S=window.AndroidStore;"
      + "var L={"
      + "getItem:function(k){try{return S.getItem(String(k));}catch(e){return null;}},"
      + "setItem:function(k,v){try{S.setItem(String(k),String(v));}catch(e){}},"
      + "removeItem:function(k){try{S.setItem(String(k),'');}catch(e){}},"
      + "clear:function(){},"
      + "key:function(){return null;},"
      + "get length(){return 0;}"
      + "};"
      + "Object.defineProperty(window,'localStorage',{value:L,configurable:true,writable:false});"
      + "}catch(e){}})();</script>";

    private static String withStoreShim(String html) {
        if (html == null) return null;
        int i = html.indexOf("<head>");
        if (i >= 0) return html.substring(0, i + 6) + STORE_SHIM + html.substring(i + 6);
        int j = html.indexOf("<html");
        if (j >= 0) {
            int k = html.indexOf('>', j);
            if (k > 0) return html.substring(0, k + 1) + STORE_SHIM + html.substring(k + 1);
        }
        return STORE_SHIM + html;
    }

    private String readAsset(String name) {
        InputStream in = null;
        try {
            in = getAssets().open(name);
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(4096, in.available()));
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } catch (IOException e) {
            return null;
        } finally {
            if (in != null) { try { in.close(); } catch (IOException ignored) {} }
        }
    }

    /** true means the WebView must not load it. */
    private boolean route(Uri uri) {
        if (uri == null) return true;
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if ("http".equals(scheme) || "https".equals(scheme)) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (Exception ignored) {
                // nothing can open it; stay put
            }
            return true;
        }
        return true;   // file:, content:, intent:, tel:, mailto:, javascript: and the rest
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_FILE) {
            if (pendingFiles != null) {
                Uri[] out = null;
                if (res == Activity.RESULT_OK && data != null) {
                    if (data.getClipData() != null) {
                        int n = data.getClipData().getItemCount();
                        out = new Uri[n];
                        for (int i = 0; i < n; i++) out[i] = data.getClipData().getItemAt(i).getUri();
                    } else if (data.getData() != null) {
                        out = new Uri[]{data.getData()};
                    }
                }
                pendingFiles.onReceiveValue(out);
                pendingFiles = null;
            }
            return;
        }
        super.onActivityResult(req, res, data);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    /** Backed by SharedPreferences in the app's private storage. */
    public static class AndroidStore {
        private final SharedPreferences prefs;

        AndroidStore(Context ctx) {
            prefs = ctx.getSharedPreferences("islamic_search_store", Context.MODE_PRIVATE);
        }

        @JavascriptInterface
        public String getItem(String key) {
            if (key == null) return null;
            try {
                return prefs.getString(key, null);
            } catch (ClassCastException e) {
                return null;
            }
        }

        @JavascriptInterface
        public void setItem(String key, String value) {
            if (key == null) return;
            /* commit, not apply: the user may close the app the instant after saving */
            try {
                prefs.edit().putString(key, value == null ? "" : value).commit();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
