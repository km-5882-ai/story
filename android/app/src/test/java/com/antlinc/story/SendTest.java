package com.antlinc.story;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.net.Uri;
import android.util.Base64;
import java.io.FileNotFoundException;
import java.io.InputStream;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowPackageManager;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class SendTest {
    Activity app;
    StoryBridge b;
    static final String NAME = "2026-12-30 어릴 때 제일 좋아하던 음식은 뭐였어요.m4a";

    @Before public void up() {
        app = Robolectric.buildActivity(Activity.class).create().get();
        Robolectric.buildContentProvider(StoryFiles.class).create("com.antlinc.story.files");
        b = new StoryBridge(app);
        b.beginFile(NAME, "audio/mp4");
        assertTrue(b.addToFile(Base64.encodeToString("abc".getBytes(), 0)));
        assertTrue(b.addToFile(Base64.encodeToString("def".getBytes(), 0)));
    }

    void kakao(String cls, String type) throws Exception {
        ShadowPackageManager pm = shadowOf(app.getPackageManager());
        PackageInfo p = new PackageInfo(); p.packageName = StoryBridge.KAKAO;
        pm.installPackage(p);
        ComponentName c = new ComponentName(StoryBridge.KAKAO, cls);
        ActivityInfo a = new ActivityInfo(); a.packageName = c.getPackageName(); a.name = cls; a.exported = true;
        pm.addOrUpdateActivity(a);
        IntentFilter f = new IntentFilter(Intent.ACTION_SEND); f.addCategory(Intent.CATEGORY_DEFAULT); f.addDataType(type);
        pm.addIntentFilterForActivity(c, f);
    }

    @Test public void opensKakaoDirectlyWithReadableFile() throws Exception {
        kakao("com.kakao.talk.Other", "audio/*");
        kakao("com.kakao.talk.activity.RecentExcludeIntentFilterActivity", "audio/*");
        assertEquals("ok", b.sendToKakao());
        Intent i = shadowOf(app).getNextStartedActivity();
        assertEquals(Intent.ACTION_SEND, i.getAction());
        assertEquals("com.kakao.talk.activity.RecentExcludeIntentFilterActivity", i.getComponent().getClassName());
        assertEquals("audio/mp4", i.getType());
        assertTrue((i.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
        Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        try (InputStream in = app.getContentResolver().openInputStream(u)) { assertEquals("abcdef", new String(in.readAllBytes())); }
        try (Cursor c = app.getContentResolver().query(u, null, null, null, null)) {
            assertTrue(c.moveToFirst()); assertEquals(NAME, c.getString(0)); assertEquals(6, c.getLong(1));
        }
    }

    @Test public void fallsBackToGenericType() throws Exception {
        kakao("com.kakao.talk.X", "application/octet-stream");
        assertEquals("ok", b.sendToKakao());
        assertEquals("application/octet-stream", shadowOf(app).getNextStartedActivity().getType());
    }

    @Test public void saysNoneWithoutKakao() {
        assertEquals("none", b.sendToKakao());
        assertNull(shadowOf(app).getNextStartedActivity());
    }

    @Test public void providerRefusesOtherPathsAndWriting() {
        for (String bad : new String[] {"/1/..%2F..%2Fx", "/..%2F..%2Fdatabases/x", "/abc/x"})
            assertThrows(FileNotFoundException.class, () -> new StoryFilesProbe(app).openFile(Uri.parse("content://com.antlinc.story.files" + bad), "r"));
        assertThrows(FileNotFoundException.class, () -> new StoryFilesProbe(app).openFile(StoryFiles.uriOf(app, new java.io.File("/1/a")), "rw"));
    }

    static class StoryFilesProbe extends StoryFiles { StoryFilesProbe(Activity a) { attachInfo(a, new android.content.pm.ProviderInfo()); } }
}
