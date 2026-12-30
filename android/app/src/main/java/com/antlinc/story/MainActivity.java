package com.antlinc.story;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;

/** 웹앱과 같은 화면을 띄우는 단 하나의 화면. 녹음은 이 앱의 WebView 저장소에 남는다. */
public class MainActivity extends Activity {
    // 녹음은 주소별로 저장된다. 이 주소를 바꾸면 전에 녹음한 이야기가 사라져 보이니 바꾸지 말 것.
    static final String HOST = "appassets.androidplatform.net";
    static final String HOME = "https://" + HOST + "/index.html";
    private static final int MIC = 1;

    private WebView web;
    private StoryBridge bridge;
    private PermissionRequest waiting;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bg));
        setContentView(web);
        web.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            return v.onApplyWindowInsets(in);
        });
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        bridge = new StoryBridge(this);
        web.addJavascriptInterface(bridge, "StoryApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return local(r.getUrl()); }
            // 화면을 그리는 쪽이 메모리 부족 등으로 꺼지면 다시 연다. 녹음은 2초마다 저장돼 있어 되살아난다.
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { recreate(); return true; }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !HOST.equals(r.getUrl().getHost()); }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest r) { runOnUiThread(() -> askMic(r)); }
            @Override public void onPermissionRequestCanceled(PermissionRequest r) { if (waiting == r) waiting = null; }
        });
        web.loadUrl(HOME);
    }

    /** 앱 안에 든 파일만 내준다. */
    private WebResourceResponse local(Uri u) {
        if ("blob".equals(u.getScheme()) || "data".equals(u.getScheme())) return null;
        String name = u.getLastPathSegment();
        if (HOST.equals(u.getHost()) && ("index.html".equals(name) || "icon-192.png".equals(name))) {
            try {
                boolean html = name.endsWith("html");
                return new WebResourceResponse(html ? "text/html" : "image/png", html ? "utf-8" : null, getAssets().open(name));
            } catch (IOException ignored) { }
        }
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }

    private void askMic(PermissionRequest r) {
        boolean mic = false;
        for (String x : r.getResources()) mic |= PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(x);
        if (!mic || !HOST.equals(r.getOrigin().getHost())) { r.deny(); return; }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) grant(r);
        else { waiting = r; requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, MIC); }
    }

    private static void grant(PermissionRequest r) { r.grant(new String[] {PermissionRequest.RESOURCE_AUDIO_CAPTURE}); }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        PermissionRequest r = waiting; waiting = null;
        if (code != MIC || r == null) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) grant(r); else r.deny();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        web.evaluateJavascript("window.appBack ? appBack() : false", v -> { if (!"true".equals(v)) moveTaskToBack(true); });
    }

    @Override protected void onDestroy() {
        bridge.close();
        web.destroy();
        super.onDestroy();
    }
}
