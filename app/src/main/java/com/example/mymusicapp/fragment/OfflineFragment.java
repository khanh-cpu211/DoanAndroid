package com.example.mymusicapp.fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mymusicapp.R;
import com.example.mymusicapp.adapter.SongAdapter;
import com.example.mymusicapp.model.Playlist;
import com.example.mymusicapp.model.Song;
import com.example.mymusicapp.player.MusicPlayerManager;
import com.example.mymusicapp.repository.LocalLibraryRepository;
import com.example.mymusicapp.repository.RoomFavoriteRepository;
import com.example.mymusicapp.repository.RoomPlaylistRepository;
import com.example.mymusicapp.repository.SongRepository;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Tab "Trên máy".
 *  - Người A: xin quyền, quét MediaStore + cache SQLite (LocalLibraryRepository), phát nhạc.
 *  - Người B: yêu thích (Room), thêm vào Playlist (nút ⋮), tìm kiếm (Searchable).
 */
public class OfflineFragment extends Fragment implements Searchable {
    private RecyclerView rvOfflineSongs;
    private View layoutPermission;
    private final List<Song> allSongs = new ArrayList<>();   // toàn bộ bài đã quét
    private final List<Song> songList = new ArrayList<>();   // bài đang hiển thị (sau khi lọc)
    private SongAdapter adapter;

    private LocalLibraryRepository libraryRepository;   // A: quét MediaStore + lưu SQLite
    private RoomFavoriteRepository favoriteRepo;         // B: yêu thích
    private RoomPlaylistRepository playlistRepo;         // B: playlist
    private String currentQuery = "";                    // B: tìm kiếm

    private boolean loaded;       // đã quét xong và đồng bộ SQLite
    private boolean refreshed;    // kết quả quét đã được hiển thị
    private int cachedCount = -1; // số bài đọc được từ SQLite lúc mở tab
    private boolean deniedOnce;

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) loadLocalSongs();
                else { deniedOnce = true; layoutPermission.setVisibility(View.VISIBLE); }
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_offline, container, false);
        rvOfflineSongs = v.findViewById(R.id.rvOfflineSongs);
        layoutPermission = v.findViewById(R.id.layoutPermission);

        libraryRepository = new LocalLibraryRepository(requireContext());
        favoriteRepo = new RoomFavoriteRepository(requireContext());
        playlistRepo = new RoomPlaylistRepository(requireContext());

        rvOfflineSongs.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new SongAdapter(songList, new SongAdapter.Listener() {
            @Override
            public void onClick(Song song, int position) {
                if (position < 0) return;
                MusicPlayerManager.getInstance().playQueue(songList, position);
            }

            @Override
            public void onFavorite(Song song, int position) {
                if (position < 0) return;
                boolean isNowFav = favoriteRepo.toggle(song);
                adapter.notifyItemChanged(position);
                Toast.makeText(requireContext(),
                        isNowFav ? "Đã thêm vào yêu thích" : "Đã xóa khỏi yêu thích",
                        Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onMore(Song song, int position, View anchor) {
                showAddToPlaylistDialog(song);
            }
        });
        rvOfflineSongs.setAdapter(adapter);

        v.findViewById(R.id.btnPlayAllOffline).setOnClickListener(btn -> {
            if (songList.isEmpty()) {
                Toast.makeText(requireContext(), "Chưa có bài hát nào trên máy", Toast.LENGTH_SHORT).show();
            } else {
                MusicPlayerManager.getInstance().playQueue(songList, 0);
            }
        });

        v.findViewById(R.id.btnGrant).setOnClickListener(btn -> {
            // Đã từ chối và hệ thống không hỏi lại nữa -> mở trang cài đặt của app
            if (deniedOnce && !shouldShowRequestPermissionRationale(permission())) openAppSettings();
            else checkAndLoad();
        });

        checkAndLoad();
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (hasPermission()) {
            if (!loaded) loadLocalSongs();      // vừa cấp quyền trong Cài đặt rồi quay lại
            else refreshFavorites();            // ♥ có thể vừa đổi ở màn hình Player / Thư viện
        }
    }

    // ---------------------------------------------------------------- quyền (A)

    private String permission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    private boolean hasPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), permission())
                == PackageManager.PERMISSION_GRANTED;
    }

    private void checkAndLoad() {
        if (hasPermission()) {
            layoutPermission.setVisibility(View.GONE);
            loadLocalSongs();
        } else {
            permissionLauncher.launch(permission());
        }
    }

    private void openAppSettings() {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", requireContext().getPackageName(), null));
        startActivity(i);
    }

    // ---------------------------------------------------------------- quét nhạc (A)

    private void loadLocalSongs() {
        layoutPermission.setVisibility(View.GONE);
        refreshed = false;

        // 1) Hiện NGAY danh sách đã lưu trong SQLite (nhanh, không phải chờ quét)
        libraryRepository.loadCached(new SongRepository.Callback() {
            @Override
            public void onSuccess(List<Song> songs) {
                if (!isAdded() || refreshed) return;   // kết quả quét đến trước thì bỏ qua
                cachedCount = songs.size();
                applyList(songs);
            }

            @Override
            public void onError(Exception e) { }
        });

        // 2) Quét MediaStore, đồng bộ vào SQLite (thêm bài mới, xoá bài đã mất), rồi hiện bản mới
        libraryRepository.refresh(new SongRepository.Callback() {
            @Override
            public void onSuccess(List<Song> songs) {
                if (!isAdded()) return;
                refreshed = true;
                loaded = true;
                applyList(songs);
                if (cachedCount >= 0 && cachedCount != songs.size()) {
                    Toast.makeText(requireContext(),
                            "Đã cập nhật thư viện: " + songs.size() + " bài", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Không đọc được nhạc trên máy", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyList(List<Song> songs) {
        allSongs.clear();
        allSongs.addAll(songs);
        refreshFavorites();
    }

    private void refreshFavorites() {
        for (Song s : allSongs) s.setFavorite(favoriteRepo.isFavorite(s));
        applyFilter();
    }

    // ---------------------------------------------------------------- tìm kiếm (B)

    @Override
    public void onSearchQuery(String query) {
        this.currentQuery = query != null ? query : "";
        applyFilter();
    }

    private void applyFilter() {
        songList.clear();
        String q = normalize(currentQuery);
        if (q.isEmpty()) {
            songList.addAll(allSongs);
        } else {
            for (Song s : allSongs) {
                if (normalize(s.getTitle()).contains(q) || normalize(s.getArtist()).contains(q)) {
                    songList.add(s);
                }
            }
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private static String normalize(String text) {
        if (text == null) return "";
        String temp = Normalizer.normalize(text, Normalizer.Form.NFD);
        return temp.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).trim();
    }

    // ---------------------------------------------------------------- playlist (B)

    private void showAddToPlaylistDialog(Song song) {
        List<Playlist> playlists = playlistRepo.getAllPlaylists();
        if (playlists.isEmpty()) {
            Toast.makeText(requireContext(), "Chưa có Playlist nào. Hãy tạo trong tab Thư viện!", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[playlists.size()];
        for (int i = 0; i < playlists.size(); i++) {
            names[i] = playlists.get(i).name;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Thêm vào Playlist")
                .setItems(names, (dialog, which) -> {
                    Playlist chosen = playlists.get(which);
                    playlistRepo.addSongToPlaylist(chosen.id, song);
                    Toast.makeText(requireContext(), "Đã thêm vào Playlist " + chosen.name, Toast.LENGTH_SHORT).show();
                })
                .show();
    }
}
