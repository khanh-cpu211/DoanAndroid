package com.example.mymusicapp.repository;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;

import com.example.mymusicapp.model.Song;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Quét nhạc trên máy qua Content Provider (MediaStore), chạy nền, trả kết quả về main thread. */
public class LocalSongRepository implements SongRepository {

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Uri ALBUM_ART = Uri.parse("content://media/external/audio/albumart");
    private static final long MIN_DURATION_MS = 5000; // bỏ âm thanh thông báo ngắn

    private final Context appContext;
    private final Handler main = new Handler(Looper.getMainLooper());

    public LocalSongRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    @Override
    public void loadSongs(Callback callback) {
        IO.execute(() -> {
            try {
                List<Song> songs = query();
                main.post(() -> callback.onSuccess(songs));
            } catch (Exception e) {
                main.post(() -> callback.onError(e));
            }
        });
    }

    private List<Song> query() {
        List<Song> result = new ArrayList<>();
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ALBUM_ID
        };
        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0 AND "
                + MediaStore.Audio.Media.DURATION + " > ?";
        String[] args = { String.valueOf(MIN_DURATION_MS) };

        try (Cursor c = appContext.getContentResolver().query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, selection, args,
                MediaStore.Audio.Media.TITLE + " ASC")) {
            if (c == null) return result;
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String title = c.getString(1);
                String artist = c.getString(2);
                long duration = c.getLong(3);
                long albumId = c.getLong(4);

                if (artist == null || MediaStore.UNKNOWN_STRING.equals(artist)) {
                    artist = "Không rõ ca sĩ";
                }
                String uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString();
                String cover = albumId > 0
                        ? ContentUris.withAppendedId(ALBUM_ART, albumId).toString() : null;

                result.add(new Song(id, title, artist, uri, uri, cover, duration,
                        Song.Source.OFFLINE));
            }
        }
        return result;
    }
}
