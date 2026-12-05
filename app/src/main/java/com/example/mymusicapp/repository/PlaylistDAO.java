package com.example.mymusicapp.repository;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.mymusicapp.model.Playlist;
import com.example.mymusicapp.model.PlaylistSong;

import java.util.List;

@Dao
public interface PlaylistDAO {

    @Insert
    long insertPlaylist(Playlist playlist);

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    void deletePlaylist(long playlistId);

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    void deleteSongsByPlaylist(long playlistId);

    @Query("SELECT * FROM playlists ORDER BY createAt DESC")
    List<Playlist> getAllPlaylists();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void addSongToPlaylist(PlaylistSong playlistSong);

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songKey = :songKey")
    void removeSongFromPlaylist(long playlistId, String songKey);

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY addedAt DESC")
    List<PlaylistSong> getSongInPlaylist(long playlistId);

    @Query("SELECT COUNT(*) FROM playlist_songs WHERE playlistId = :playlistId")
    int getSongCount(long playlistId);

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    Playlist getPlaylistById(long playlistId);

    // B8: tìm playlist theo thời điểm tạo (id trên Firestore) khi tải từ mây về
    @Query("SELECT * FROM playlists WHERE createAt = :createAt LIMIT 1")
    Playlist getPlaylistByCreateAt(long createAt);

    // B5: sửa (đổi tên) playlist
    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    void renamePlaylist(long playlistId, String name);
}
