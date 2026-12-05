package com.example.mymusicapp.repository;

import com.example.mymusicapp.model.Song;

import java.util.List;

/**
 * HỢP ĐỒNG lấy danh sách bài hát. Offline (MediaStore) và online (Firestore)
 * cùng trả về List<Song> nên dùng chung SongAdapter.
 * Callback luôn được gọi trên main thread.
 */
public interface SongRepository {

    interface Callback {
        void onSuccess(List<Song> songs);
        void onError(Exception e);
    }

    void loadSongs(Callback callback);
}
