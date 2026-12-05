package com.example.mymusicapp.model;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "playlists")
public class Playlist {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name;
    public long createAt;

    public Playlist() {

    }

    public Playlist(String name) {
        this.name = name;
        this.createAt = System.currentTimeMillis();
    }
}
