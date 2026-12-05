package com.example.mymusicapp.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "favorite_songs")
public class FavoriteSong {

    @PrimaryKey
    @NonNull
    public String songKey;
    public long mediaID, duration, addedAt;
    public String title, artist, path, uri, coverUrl, firebaseID;
    public String source; //"OFFLINE hoặc ONLINE"

    public FavoriteSong() {

    }

    public static FavoriteSong fromSong(Song s) {
        FavoriteSong f = new FavoriteSong();
        f.songKey = s.getKey();
        f.mediaID = s.getId();
        f.title = s.getTitle();
        f.artist = s.getArtist();
        f.path = s.getPath();
        f.uri = s.getUri();
        f.coverUrl = s.getCoverUrl();
        f.firebaseID = s.getFirebaseId();
        f.duration = s.getDuration();
        f.source = s.getSource() != null ? s.getSource().name() : "OFFLINE";
        f.addedAt = System.currentTimeMillis();
        return f;
    }

    public Song toSong() {
        Song.Source src = "ONLINE".equals(source) ? Song.Source.ONLINE : Song.Source.OFFLINE;
        Song s = new Song(mediaID, title, artist, path, uri, coverUrl, duration, src);
        s.setFirebaseId(firebaseID);
        s.setFavorite(true);
        return s;
    }
}
