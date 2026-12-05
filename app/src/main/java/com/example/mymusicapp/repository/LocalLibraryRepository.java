package com.example.mymusicapp.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.example.mymusicapp.db.SongDao;
import com.example.mymusicapp.model.Song;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Thư viện nhạc trên máy có lưu SQLite.
 *  - loadCached(): đọc thẳng từ SQLite -> hiện danh sách ngay, không cần quét lại
 *  - refresh()   : quét MediaStore -> đồng bộ vào SQLite -> trả danh sách ĐỌC LẠI từ SQLite
 * Giao diện luôn hiển thị dữ liệu lấy từ SQLite. Callback chạy trên main thread.
 */
public class LocalLibraryRepository implements SongRepository {

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private final Handler main = new Handler(Looper.getMainLooper());
    private final LocalSongRepository scanner;
    private final SongDao dao;

    public LocalLibraryRepository(Context context) {
        scanner = new LocalSongRepository(context);
        dao = new SongDao(context);
    }

    /** Đọc nhanh từ SQLite (có thể rỗng ở lần chạy đầu tiên). */
    public void loadCached(Callback callback) {
        IO.execute(() -> {
            try {
                List<Song> songs = dao.getAll();
                main.post(() -> callback.onSuccess(songs));
            } catch (Exception e) {
                main.post(() -> callback.onError(e));
            }
        });
    }

    /** Quét MediaStore, đồng bộ vào SQLite, rồi trả danh sách mới nhất từ SQLite. */
    public void refresh(Callback callback) {
        scanner.loadSongs(new Callback() {
            @Override
            public void onSuccess(List<Song> scanned) {
                IO.execute(() -> {
                    try {
                        dao.sync(scanned);
                        List<Song> fromDb = dao.getAll();
                        main.post(() -> callback.onSuccess(fromDb));
                    } catch (Exception e) {
                        main.post(() -> callback.onError(e));
                    }
                });
            }

            @Override
            public void onError(Exception e) {
                callback.onError(e);
            }
        });
    }

    /** Đúng hợp đồng SongRepository: tải bản đầy đủ và mới nhất. */
    @Override
    public void loadSongs(Callback callback) {
        refresh(callback);
    }
}
