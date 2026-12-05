package com.example.mymusicapp.repository;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.mymusicapp.model.FavoriteSong;

import java.util.List;

@Dao
public interface FavoriteDAO {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(FavoriteSong song);

    @Query("DELETE FROM favorite_songs WHERE songKey = :key")
    void deleteByKey(String key);

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_songs WHERE songKey = :key)")
    boolean isFavorite(String key);

    @Query("SELECT * FROM favorite_songs ORDER BY addedAt DESC")
    List<FavoriteSong> getAllFavorites();
}
