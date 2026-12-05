package com.example.mymusicapp.model;

import java.io.Serializable;

/**
 * Model bài hát dùng chung cho cả offline và online. (BƯỚC 0 - đã chốt, hạn chế sửa)
 *
 *  - OFFLINE: uri = content://media/external/audio/media/<id>
 *  - ONLINE : path/uri = URL mp3, firebaseId = id document trên Firestore
 */
public class Song implements Serializable {

    public enum Source { OFFLINE, ONLINE }

    private long id;                 // _ID của MediaStore (offline), 0 nếu online
    private String title, artist;
    private String path;             // đường dẫn file hoặc URL (giữ lại cho tương thích code cũ)
    private String uri;              // content:// hoặc https:// (ưu tiên dùng để phát)
    private String coverUrl;         // URL / content:// ảnh bìa, có thể null
    private String firebaseId;       // dành cho Người B (online / đồng bộ)
    private long duration;           // ms
    private boolean favorite;
    private Source source = Source.OFFLINE;

    /** Constructor cũ - giữ nguyên để code cũ không bị vỡ. */
    public Song(String title, String artist, String path, String coverUrl, long duration) {
        this.title = title; this.artist = artist; this.path = path;
        this.coverUrl = coverUrl; this.duration = duration;
    }

    /** Constructor đầy đủ. */
    public Song(long id, String title, String artist, String path, String uri,
                String coverUrl, long duration, Source source) {
        this(title, artist, path, coverUrl, duration);
        this.id = id; this.uri = uri; this.source = source;
    }

    public long getId() { return id; }
    public String getTitle() { return title; }
    public String getArtist() { return artist; }
    public String getPath() { return path; }
    public String getUri() { return uri; }
    public String getCoverUrl() { return coverUrl; }
    public String getFirebaseId() { return firebaseId; }
    public void setFirebaseId(String firebaseId) { this.firebaseId = firebaseId; }
    public long getDuration() { return duration; }
    public Source getSource() { return source; }
    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean f) { favorite = f; }

    /** Chuỗi để MediaPlayer phát: ưu tiên uri, không có thì dùng path. */
    public String getPlayUri() {
        return (uri != null && !uri.isEmpty()) ? uri : path;
    }

    /** Khóa duy nhất của bài hát, dùng để lưu yêu thích / playlist. */
    public String getKey() {
        if (firebaseId != null && !firebaseId.isEmpty()) return "fb:" + firebaseId;
        String p = getPlayUri();
        return p != null ? p : (title + "|" + artist);
    }
}