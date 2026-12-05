package com.example.mymusicapp.repository;

import com.example.mymusicapp.model.Song;

/**
 * HỢP ĐỒNG giữa Người A (giao diện phát nhạc) và Người B (lưu yêu thích).
 *  - Bản dùng thật: RoomFavoriteRepository (Người B, Room).
 *  - PlayerActivity (Người A) chỉ gọi qua interface này nên không phụ thuộc cách lưu.
 */
public interface FavoriteRepository {
    boolean isFavorite(Song song);

    /** Đảo trạng thái yêu thích. @return trạng thái MỚI sau khi đảo. */
    boolean toggle(Song song);
}