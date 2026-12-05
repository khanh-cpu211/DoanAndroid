package com.example.mymusicapp.repository;

import android.content.Context;

import com.example.mymusicapp.model.Playlist;
import com.example.mymusicapp.model.PlaylistSong;
import com.example.mymusicapp.model.Song;

import java.util.ArrayList;
import java.util.List;

public class RoomPlaylistRepository {

    private final PlaylistDAO playlistDAO;
    private final FavoriteDAO favoriteDAO;
    private final Context appContext;

    public RoomPlaylistRepository(Context context) {
        this.appContext = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(context);
        this.playlistDAO = db.playlistDAO();
        this.favoriteDAO = db.favoriteDAO();
    }

    public long createPlaylist(String name) {
        long id = playlistDAO.insertPlaylist(new Playlist(name));
        CloudSyncRepository.pushPlaylist(appContext, id);       // B8
        return id;
    }

    /** B5: sửa tên playlist. */
    public void renamePlaylist(long playlistId, String newName) {
        playlistDAO.renamePlaylist(playlistId, newName);
        CloudSyncRepository.pushPlaylist(appContext, playlistId); // B8
    }

    public void deletePlaylist(long playlistId) {
        Playlist p = playlistDAO.getPlaylistById(playlistId);
        playlistDAO.deleteSongsByPlaylist(playlistId);
        playlistDAO.deletePlaylist(playlistId);
        if (p != null) CloudSyncRepository.removePlaylist(p.createAt); // B8
    }

    public List<Playlist> getAllPlaylists() {
        return playlistDAO.getAllPlaylists();
    }

    public int getSongCount(long playlistId) {
        return playlistDAO.getSongCount(playlistId);
    }

    public void addSongToPlaylist(long playlistId, Song song) {
        if (song != null) {
            playlistDAO.addSongToPlaylist(PlaylistSong.fromSong(playlistId, song));
            CloudSyncRepository.pushPlaylist(appContext, playlistId); // B8
        }
    }

    public void removeSongFromPlaylist(long playlistId, Song song) {
        if (song != null) {
            playlistDAO.removeSongFromPlaylist(playlistId, song.getKey());
            CloudSyncRepository.pushPlaylist(appContext, playlistId); // B8
        }
    }

    public List<Song> getSongInPlaylist(long playlistId) {
        List<Song> songs = new ArrayList<>();
        for (PlaylistSong ps : playlistDAO.getSongInPlaylist(playlistId)) {
            Song s = ps.toSong();
            s.setFavorite(favoriteDAO.isFavorite(s.getKey()));
            songs.add(s);
        }
        return songs;
    }
}
