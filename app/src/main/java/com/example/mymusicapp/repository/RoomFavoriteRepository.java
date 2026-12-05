package com.example.mymusicapp.repository;

import android.content.Context;


import com.example.mymusicapp.model.FavoriteSong;
import com.example.mymusicapp.model.Song;

import java.util.ArrayList;
import java.util.List;

public class RoomFavoriteRepository implements FavoriteRepository {
    private final FavoriteDAO favoriteDAO;

    public RoomFavoriteRepository(Context context) {
        this.favoriteDAO = AppDatabase.getInstance(context).favoriteDAO();
    }

    @Override
    public boolean isFavorite(Song song) {
        if (song == null) return false;
        return favoriteDAO.isFavorite(song.getKey());
    }

    @Override
    public boolean toggle(Song song) {
        if (song == null) return false;
        String key = song.getKey();
        if (favoriteDAO.isFavorite(key)) {
            favoriteDAO.deleteByKey(key);
            CloudSyncRepository.removeFavorite(key);          // B8
            song.setFavorite(false);
            return false;
        } else {
            FavoriteSong f = FavoriteSong.fromSong(song);
            favoriteDAO.insert(f);
            CloudSyncRepository.pushFavorite(f);              // B8
            song.setFavorite(true);
            return true;
        }
    }

    public List<Song> getAllFavoriteSongs() {
        List<Song> result = new ArrayList<>();
        for (FavoriteSong favSong : favoriteDAO.getAllFavorites()) {
            result.add(favSong.toSong());
        }
        return result;
    }
}
