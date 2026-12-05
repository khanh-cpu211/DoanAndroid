package com.example.mymusicapp.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;

import com.example.mymusicapp.model.Song;

import java.util.ArrayList;
import java.util.List;

/** Các câu lệnh SQL trên bảng songs. Mọi hàm phải gọi ở luồng nền. */
public class SongDao {

    private final SongDbHelper helper;

    public SongDao(Context context) {
        helper = SongDbHelper.getInstance(context);
    }

    /** SELECT toàn bộ bài hát, sắp theo tên (không phân biệt hoa thường). */
    public List<Song> getAll() {
        List<Song> list = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT media_id, title, artist, uri, cover_url, duration "
                        + "FROM songs ORDER BY title COLLATE NOCASE ASC", null)) {
            while (c.moveToNext()) {
                String uri = c.getString(3);
                list.add(new Song(c.getLong(0), c.getString(1), c.getString(2),
                        uri, uri, c.getString(4), c.getLong(5), Song.Source.OFFLINE));
            }
        }
        return list;
    }

    /** SELECT COUNT(*): số bài đang lưu. */
    public int count() {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM songs", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /**
     * Đồng bộ DB với kết quả quét MediaStore, trong MỘT transaction:
     *  1) INSERT OR REPLACE mọi bài vừa quét (bài mới thêm, bài cũ cập nhật, scanned_at = now)
     *  2) DELETE các bài có scanned_at < now (tức không còn trên máy)
     */
    public void sync(List<Song> scanned) {
        SQLiteDatabase db = helper.getWritableDatabase();
        final long now = System.currentTimeMillis();
        db.beginTransaction();
        try {
            try (SQLiteStatement st = db.compileStatement(
                    "INSERT OR REPLACE INTO songs "
                            + "(media_id, title, artist, uri, cover_url, duration, scanned_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                for (Song s : scanned) {
                    st.clearBindings();
                    st.bindLong(1, s.getId());
                    st.bindString(2, s.getTitle() != null ? s.getTitle() : "");
                    bindStringOrNull(st, 3, s.getArtist());
                    st.bindString(4, s.getPlayUri());
                    bindStringOrNull(st, 5, s.getCoverUrl());
                    st.bindLong(6, s.getDuration());
                    st.bindLong(7, now);
                    st.executeInsert();
                }
            }
            db.execSQL("DELETE FROM songs WHERE scanned_at < ?", new Object[]{now});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static void bindStringOrNull(SQLiteStatement st, int index, String value) {
        if (value != null) st.bindString(index, value); else st.bindNull(index);
    }
}
