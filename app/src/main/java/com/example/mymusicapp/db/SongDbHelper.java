package com.example.mymusicapp.db;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * Cơ sở dữ liệu SQLite lưu thư viện nhạc trên máy (cache của MediaStore).
 * File DB: /data/data/<package>/databases/music_library.db
 *
 * Dùng SQLite thuần của Android SDK (SQLiteOpenHelper) nên KHÔNG đụng tới Room
 * của Người B (AppDatabase) - hai database nằm ở hai file riêng.
 */
public class SongDbHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "music_library.db";
    public static final int DB_VERSION = 1;

    private static SongDbHelper instance;

    public static synchronized SongDbHelper getInstance(Context context) {
        if (instance == null) instance = new SongDbHelper(context.getApplicationContext());
        return instance;
    }

    private SongDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE songs ("
                + "media_id   INTEGER PRIMARY KEY, "   // _ID của MediaStore
                + "title      TEXT    NOT NULL, "
                + "artist     TEXT, "
                + "uri        TEXT    NOT NULL, "      // content://media/external/audio/media/<id>
                + "cover_url  TEXT, "
                + "duration   INTEGER NOT NULL DEFAULT 0, "  // ms
                + "scanned_at INTEGER NOT NULL)");     // lần quét gần nhất thấy bài này
        db.execSQL("CREATE INDEX idx_songs_title ON songs(title COLLATE NOCASE)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Đây chỉ là bộ nhớ đệm của MediaStore nên xoá đi tạo lại là an toàn
        db.execSQL("DROP TABLE IF EXISTS songs");
        onCreate(db);
    }
}
