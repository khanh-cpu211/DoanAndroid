package com.example.mymusicapp.repository;

import android.content.Context;

import androidx.annotation.Nullable;

import com.example.mymusicapp.model.FavoriteSong;
import com.example.mymusicapp.model.Playlist;
import com.example.mymusicapp.model.PlaylistSong;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * BƯỚC B8 - Đồng bộ yêu thích và playlist lên Firestore.
 *
 * Room vẫn là nơi lưu chính (app chạy được cả khi offline / chưa đăng nhập).
 * Khi ĐÃ đăng nhập, mỗi thay đổi được đẩy thêm lên Firestore:
 *
 *   users/{uid}/favorites/{hash(songKey)}  -> FavoriteSong
 *   users/{uid}/playlists/{createAt}       -> CloudPlaylist (tên + danh sách bài)
 *
 * Lúc mở app sau khi đăng nhập, MainActivity gọi pullAndMerge(): tải dữ liệu trên mây
 * về gộp vào Room, rồi đẩy những gì chỉ có ở máy lên mây (gộp 2 chiều, không xoá gì).
 *
 * Chưa đăng nhập -> mọi hàm push/remove không làm gì.
 */
public final class CloudSyncRepository {

    public interface Callback {
        void onDone(boolean success, @Nullable String error);
    }

    /** Một playlist trên Firestore. Firestore tự chuyển đổi nhờ field public + constructor rỗng. */
    public static class CloudPlaylist {
        public String name;
        public long createAt;
        public List<PlaylistSong> songs = new ArrayList<>();
        public CloudPlaylist() {}
    }

    private CloudSyncRepository() {}

    // ---------------------------------------------------------------- tiện ích

    @Nullable
    private static String uid() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        return u != null ? u.getUid() : null;
    }

    public static boolean isSignedIn() { return uid() != null; }

    private static CollectionReference col(String uid, String name) {
        return FirebaseFirestore.getInstance().collection("users").document(uid).collection(name);
    }

    /** songKey có thể chứa "/" (content://...) nên không dùng trực tiếp làm id document. */
    static String docId(String songKey) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] h = md.digest(songKey.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(songKey.hashCode());
        }
    }

    // ---------------------------------------------------------------- yêu thích

    public static void pushFavorite(FavoriteSong f) {
        String uid = uid();
        if (uid == null || f == null) return;
        col(uid, "favorites").document(docId(f.songKey)).set(f);
    }

    public static void removeFavorite(String songKey) {
        String uid = uid();
        if (uid == null || songKey == null) return;
        col(uid, "favorites").document(docId(songKey)).delete();
    }

    // ---------------------------------------------------------------- playlist

    /** Đẩy toàn bộ playlist (tên + bài) lên mây. Gọi sau mỗi lần tạo/đổi tên/thêm/bớt bài. */
    public static void pushPlaylist(Context context, long playlistId) {
        String uid = uid();
        if (uid == null) return;
        PlaylistDAO dao = AppDatabase.getInstance(context).playlistDAO();
        Playlist p = dao.getPlaylistById(playlistId);
        if (p == null) return;
        CloudPlaylist cp = new CloudPlaylist();
        cp.name = p.name;
        cp.createAt = p.createAt;
        cp.songs = new ArrayList<>(dao.getSongInPlaylist(playlistId));
        col(uid, "playlists").document(String.valueOf(p.createAt)).set(cp);
    }

    public static void removePlaylist(long createAt) {
        String uid = uid();
        if (uid == null) return;
        col(uid, "playlists").document(String.valueOf(createAt)).delete();
    }

    // ---------------------------------------------------------------- gộp 2 chiều

    public static void pullAndMerge(Context context, Callback callback) {
        String uid = uid();
        if (uid == null) { callback.onDone(false, null); return; }
        Context app = context.getApplicationContext();

        Task<QuerySnapshot> favTask = col(uid, "favorites").get();
        Task<QuerySnapshot> plTask = col(uid, "playlists").get();

        Tasks.whenAllComplete(favTask, plTask).addOnCompleteListener(t -> {
            if (!favTask.isSuccessful() || !plTask.isSuccessful()) {
                Exception e = favTask.getException() != null ? favTask.getException() : plTask.getException();
                callback.onDone(false, e != null ? e.getMessage() : null);
                return;
            }
            AppDatabase db = AppDatabase.getInstance(app);
            FavoriteDAO favDao = db.favoriteDAO();
            PlaylistDAO plDao = db.playlistDAO();

            // 1) Mây -> máy
            for (DocumentSnapshot d : favTask.getResult().getDocuments()) {
                FavoriteSong f = d.toObject(FavoriteSong.class);
                if (f != null && f.songKey != null) favDao.insert(f);
            }
            for (DocumentSnapshot d : plTask.getResult().getDocuments()) {
                CloudPlaylist cp = d.toObject(CloudPlaylist.class);
                if (cp == null || cp.name == null) continue;
                Playlist local = plDao.getPlaylistByCreateAt(cp.createAt);
                long localId;
                if (local == null) {
                    Playlist p = new Playlist(cp.name);
                    p.createAt = cp.createAt;
                    localId = plDao.insertPlaylist(p);
                } else {
                    localId = local.id;
                }
                if (cp.songs != null) {
                    for (PlaylistSong ps : cp.songs) {
                        if (ps == null || ps.songKey == null) continue;
                        ps.playlistId = localId;
                        plDao.addSongToPlaylist(ps);
                    }
                }
            }

            // 2) Máy -> mây (những gì tạo lúc chưa đăng nhập)
            for (FavoriteSong f : favDao.getAllFavorites()) pushFavorite(f);
            for (Playlist p : plDao.getAllPlaylists()) pushPlaylist(app, p.id);

            callback.onDone(true, null);
        });
    }
}
