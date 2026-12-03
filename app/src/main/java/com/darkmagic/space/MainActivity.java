package com.darkmagic.space;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Droid");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Los enlaces externos se abren en el navegador, nunca dentro de la app.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl()));
                } catch (Exception ignored) { }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private class Bridge {
        @JavascriptInterface
        public String apps() {
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            JSONArray list = new JSONArray();
            for (ResolveInfo info : getPackageManager().queryIntentActivities(main, 0)) {
                try {
                    list.put(new JSONObject()
                            .put("n", info.loadLabel(getPackageManager()).toString())
                            .put("pkg", info.activityInfo.packageName));
                } catch (JSONException ignored) { }
            }
            return list.toString();
        }

        @JavascriptInterface
        public boolean launch(String pkg) {
            final Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
            if (intent == null) return false;
            runOnUiThread(() -> startActivity(intent));
            return true;
        }
    }
}
