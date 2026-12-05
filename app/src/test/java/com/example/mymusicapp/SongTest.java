package com.example.mymusicapp;

import static org.junit.Assert.assertEquals;

import com.example.mymusicapp.model.Song;

import org.junit.Test;

/** A7: Song chọn đúng nguồn phát và khoá (dùng cho yêu thích / playlist / đồng bộ). */
public class SongTest {
    @Test public void playUriPrefersUri() {
        Song s = new Song(1, "A", "B", "/sdcard/a.mp3", "content://media/1", null, 0, Song.Source.OFFLINE);
        assertEquals("content://media/1", s.getPlayUri());
    }

    @Test public void playUriFallsBackToPath() {
        Song s = new Song("A", "B", "https://x/a.mp3", null, 0);
        assertEquals("https://x/a.mp3", s.getPlayUri());
    }

    @Test public void keyUsesFirebaseIdWhenPresent() {
        Song s = new Song(0, "A", "B", "u", "u", null, 0, Song.Source.ONLINE);
        s.setFirebaseId("abc");
        assertEquals("fb:abc", s.getKey());
    }

    @Test public void keyFallsBackToTitleArtist() {
        Song s = new Song("A", "B", null, null, 0);
        assertEquals("A|B", s.getKey());
    }
}
