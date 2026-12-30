package com.antlinc.story;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/** 보내기로 고른 녹음 한 개만, 받는 앱에게 읽기 전용으로 건네준다. */
public class StoryFiles extends ContentProvider {
    static File root(Context c) { return new File(c.getCacheDir(), "send"); }

    static Uri uriOf(Context c, File f) {
        return new Uri.Builder().scheme("content").authority(c.getPackageName() + ".files")
            .appendPath(f.getParentFile().getName()).appendPath(f.getName()).build();
    }

    private File find(Uri u) throws FileNotFoundException {
        List<String> p = u.getPathSegments();
        if (p.size() != 2 || !p.get(0).matches("\\d+") || p.get(1).contains("/") || p.get(1).equals("..")) throw new FileNotFoundException();
        File f = new File(new File(root(getContext()), p.get(0)), p.get(1));
        if (!f.isFile()) throw new FileNotFoundException();
        return f;
    }

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("read only");
        return ParcelFileDescriptor.open(find(u), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri u, String[] cols, String s, String[] a, String o) {
        if (cols == null) cols = new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols, 1);
        try {
            File f = find(u);
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++)
                row[i] = OpenableColumns.DISPLAY_NAME.equals(cols[i]) ? f.getName() : OpenableColumns.SIZE.equals(cols[i]) ? (Object) f.length() : null;
            c.addRow(row);
        } catch (FileNotFoundException ignored) { }
        return c;
    }

    @Override public String getType(Uri u) {
        String n = String.valueOf(u.getLastPathSegment());
        return n.endsWith(".m4a") ? "audio/mp4" : n.endsWith(".ogg") ? "audio/ogg" : n.endsWith(".weba") ? "audio/webm" : "application/octet-stream";
    }

    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
}
