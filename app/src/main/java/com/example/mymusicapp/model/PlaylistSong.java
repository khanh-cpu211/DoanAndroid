package com.example.mymusicapp.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;

@Entity(tableName = "playlist_songs", primaryKeys = {"playlistId", "songKey"})
public class PlaylistSong {

    public long playlistId;

    @NonNull
    public String songKey;

    public long mediaId;
    public String title;
    public String artist;
    public String path;
    public String uri;
    public String coverUrl;
    public String firebaseId;
    public long duration;
    public String source;
    public long addedAt;

    public PlaylistSong() {

    }

    public static PlaylistSong fromSong(long playlistId, Song s) {
        PlaylistSong ps = new PlaylistSong();
        ps.playlistId = playlistId;
        ps.songKey = s.getKey();
        ps.mediaId = s.getId();
        ps.title = s.getTitle();
        ps.artist = s.getArtist();
        ps.path = s.getPath();
        ps.uri = s.getUri();
        ps.coverUrl = s.getCoverUrl();
        ps.firebaseId = s.getFirebaseId();
        ps.duration = s.getDuration();
        ps.source = s.getSource() != null ? s.getSource().name() : "OFFLINE";
        ps.addedAt = System.currentTimeMillis();
        return ps;
    }

    public Song toSong() {
        Song.Source src = "ONLINE".equals(source) ? Song.Source.ONLINE : Song.Source.OFFLINE;
        Song s = new Song(mediaId, title, artist, path, uri, coverUrl, duration, src);
        s.setFirebaseId(firebaseId);
        return s;
    }

}
