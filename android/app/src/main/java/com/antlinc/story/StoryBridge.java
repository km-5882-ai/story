package com.antlinc.story;

import android.app.Activity;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.util.Log;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** index.html이 window.StoryApp으로 부르는 기능들. */
public class StoryBridge {
    static final String KAKAO = "com.kakao.talk";
    private static final String TAG = "Story";
    private static final long KEEP_MS = 24L * 60 * 60 * 1000;

    private final Activity app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;      // 아래 셋은 main 스레드에서만 쓴다
    private boolean ttsReady;
    private String pending;
    private volatile long guideUntil;
    private File file;
    private String mime;

    StoryBridge(Activity app) {
        this.app = app;
        tts = new TextToSpeech(app, status -> main.post(() -> {
            if (status != TextToSpeech.SUCCESS || tts == null) return;
            tts.setLanguage(Locale.KOREAN);
            tts.setSpeechRate(.85f);
            ttsReady = true;
            if (pending != null) { say(pending); pending = null; }
        }));
    }

    void close() { if (tts != null) { tts.shutdown(); tts = null; } }

    private void say(String text) {
        if (tts == null) return;
        if (ttsReady) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "story"); else pending = text;
    }

    @JavascriptInterface public void speak(String text) { main.post(() -> say(text)); }

    @JavascriptInterface public void stopSpeaking() {
        if (SystemClock.elapsedRealtime() < guideUntil) return; // 카톡으로 넘어가는 동안의 안내는 끊지 않는다
        main.post(() -> { pending = null; if (tts != null && ttsReady) tts.stop(); });
    }

    @JavascriptInterface public void keepScreenOn(boolean on) {
        main.post(() -> {
            if (on) app.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else app.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        });
    }

    /** 보낼 녹음을 임시 폴더에 옮겨 적기 시작한다. 하루 지난 임시 파일은 지운다. */
    @JavascriptInterface public synchronized void beginFile(String name, String type) {
        File root = StoryFiles.root(app);
        File[] old = root.listFiles();
        if (old != null) for (File d : old) if (System.currentTimeMillis() - d.lastModified() > KEEP_MS) {
            File[] in = d.listFiles();
            if (in != null) for (File f : in) f.delete();
            d.delete();
        }
        File dir = new File(root, Long.toString(System.currentTimeMillis()));
        dir.mkdirs();
        file = new File(dir, name.replaceAll("[/\\\\\\x00]", " "));
        mime = type;
    }

    @JavascriptInterface public synchronized boolean addToFile(String base64) {
        if (file == null) return false;
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            out.write(Base64.decode(base64, Base64.DEFAULT));
            return true;
        } catch (IOException | IllegalArgumentException e) { Log.w(TAG, "write", e); return false; }
    }

    /** @return ok: 카톡을 열었다, none: 카톡이 없다, fail: 열지 못했다 */
    @JavascriptInterface public synchronized String sendToKakao() {
        if (file == null || file.length() == 0) return "fail";
        // 카톡이 어떤 형식 이름으로 받는지 판마다 다를 수 있어 정확한 것부터 차례로 물어본다.
        for (String type : new String[] {mime, "audio/*", "application/octet-stream", "*/*"}) {
            Intent i = intent(type).setPackage(KAKAO);
            ComponentName to = pick(app.getPackageManager().queryIntentActivities(i, 0));
            if (to == null) continue;
            guideUntil = SystemClock.elapsedRealtime() + 6000;
            if (open(i.setComponent(to))) { speak("보낼 분을 고르고, 전송을 누르세요."); return "ok"; }
            guideUntil = 0;
        }
        return app.getPackageManager().getLaunchIntentForPackage(KAKAO) == null ? "none" : "fail";
    }

    /** 카톡이 없을 때 자녀가 고르는 길. */
    @JavascriptInterface public synchronized String sendToOther() {
        return file != null && open(Intent.createChooser(intent(mime), null)) ? "ok" : "fail";
    }

    @JavascriptInterface public void openSettings() {
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.getPackageName(), null)));
    }

    private Intent intent(String type) {
        Uri uri = StoryFiles.uriOf(app, file);
        Intent i = new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri(null, uri));
        return i;
    }

    /** 받는 화면이 여럿이면 하나를 정해 '고르는 창'이 뜨지 않게 한다. */
    private static ComponentName pick(List<ResolveInfo> found) {
        ActivityInfo best = null;
        for (ResolveInfo r : found) {
            ActivityInfo a = r.activityInfo;
            if (a == null || !a.exported) continue;
            // 카톡 채팅방 고르기 화면으로 알려진 이름. 없으면 시스템이 맨 앞에 둔 것.
            if (a.name.endsWith("RecentExcludeIntentFilterActivity")) { best = a; break; }
            if (best == null) best = a;
        }
        return best == null ? null : new ComponentName(best.packageName, best.name);
    }

    private boolean open(Intent i) {
        try { app.startActivity(i); return true; }
        catch (RuntimeException e) { Log.w(TAG, "open", e); return false; }
    }
}
