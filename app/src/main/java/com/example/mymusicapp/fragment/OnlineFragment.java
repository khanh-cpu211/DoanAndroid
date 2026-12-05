package com.example.mymusicapp.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mymusicapp.R;
import com.example.mymusicapp.adapter.SongAdapter;
import com.example.mymusicapp.model.Playlist;
import com.example.mymusicapp.model.Song;
import com.example.mymusicapp.player.MusicPlayerManager;
import com.example.mymusicapp.repository.RoomFavoriteRepository;
import com.example.mymusicapp.repository.RoomPlaylistRepository;
import com.example.mymusicapp.util.NetworkUtil;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OnlineFragment extends Fragment implements Searchable {

    private RecyclerView rvOnlineSongs;
    private View progressOnline;
    private View layoutNoInternet;

    private final List<Song> allOnlineSongs = new ArrayList<>();
    private final List<Song> displayedSongs = new ArrayList<>();
    private SongAdapter adapter;

    private RoomFavoriteRepository favoriteRepo;
    private RoomPlaylistRepository playlistRepo;
    private FirebaseFirestore firestore;
    private String currentQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_online, container, false);

        favoriteRepo = new RoomFavoriteRepository(requireContext());
        playlistRepo = new RoomPlaylistRepository(requireContext());
        firestore = FirebaseFirestore.getInstance();

        rvOnlineSongs = v.findViewById(R.id.rvOnlineSongs);
        progressOnline = v.findViewById(R.id.progressOnline);
        layoutNoInternet = v.findViewById(R.id.layoutNoInternet);

        rvOnlineSongs.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new SongAdapter(displayedSongs, new SongAdapter.Listener() {
            @Override
            public void onClick(Song song, int position) {
                if (position < 0) return;
                if (!NetworkUtil.isOnline(requireContext())) {   // A7: mất mạng giữa chừng
                    Toast.makeText(requireContext(), R.string.no_internet, Toast.LENGTH_SHORT).show();
                    return;
                }
                MusicPlayerManager.getInstance().playQueue(displayedSongs, position);
            }

            @Override
            public void onFavorite(Song song, int position) {
                boolean isNowFav = favoriteRepo.toggle(song);
                adapter.notifyItemChanged(position);
                Toast.makeText(requireContext(),
                        isNowFav ? "Đã thêm vào Yêu thích" : "Đã bỏ khỏi Yêu thích",
                        Toast.LENGTH_SHORT).show();
            }
            @Override
            public void onMore(Song song, int position, View anchor) {
                showAddToPlaylistDialog(song);
            }
        });
        rvOnlineSongs.setAdapter(adapter);

        v.findViewById(R.id.btnRetry).setOnClickListener(btn -> loadOnlineSongs());
        loadOnlineSongs();
        return v;
    }

    private void loadOnlineSongs() {
        if (!NetworkUtil.isOnline(requireContext())) {    // A7: không có mạng -> hiện nút Thử lại ngay
            progressOnline.setVisibility(View.GONE);
            rvOnlineSongs.setVisibility(View.GONE);
            layoutNoInternet.setVisibility(View.VISIBLE);
            return;
        }
        progressOnline.setVisibility(View.VISIBLE);
        layoutNoInternet.setVisibility(View.GONE);
        rvOnlineSongs.setVisibility(View.GONE);

        firestore.collection("songs")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (!isAdded()) return;
                    progressOnline.setVisibility(View.GONE);
                    allOnlineSongs.clear();
                for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                    String title = doc.getString("title");
                    String artist = doc.getString("artist");
                    String audioUrl = doc.getString("audioUrl");
                    String coverUrl = doc.getString("coverUrl");
                    Long durationObj = doc.getLong("duration");
                    long duration = durationObj != null ? durationObj : 0L;

                    if (audioUrl != null) audioUrl = audioUrl.trim();
                    if (coverUrl != null) coverUrl = coverUrl.trim();

                    if (title != null && audioUrl != null && !audioUrl.isEmpty()) {
                        Song song = new Song(0, title,
                                artist != null && !artist.trim().isEmpty() ? artist.trim() : "Nghệ sĩ ẩn danh",
                                audioUrl, audioUrl, coverUrl, duration, Song.Source.ONLINE);
                        song.setFirebaseId(doc.getId());
                        song.setFavorite(favoriteRepo.isFavorite(song));
                        allOnlineSongs.add(song);
                    }
                }

                if (allOnlineSongs.isEmpty()) {
                    layoutNoInternet.setVisibility(View.VISIBLE);
                    Toast.makeText(requireContext(),
                            "Chưa có bài hát hợp lệ trên Firestore (kiểm tra collection 'songs' và field 'audioUrl')",
                            Toast.LENGTH_LONG).show();
                } else {
                    rvOnlineSongs.setVisibility(View.VISIBLE);
                    applyFilter();
                }
                }).addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    progressOnline.setVisibility(View.GONE);
                    layoutNoInternet.setVisibility(View.VISIBLE);
                    Toast.makeText(requireContext(), "Lỗi tải nhạc Online: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onSearchQuery(String query) {
        this.currentQuery = query != null ? query : "";
        applyFilter();
    }

    private void applyFilter() {
        displayedSongs.clear();
        String q = normalize(currentQuery);
        if (q.isEmpty()) {
            displayedSongs.addAll(allOnlineSongs);
        } else {
            for (Song s : allOnlineSongs) {
                if (normalize(s.getTitle()).contains(q) || normalize(s.getArtist()).contains(q)) {
                    displayedSongs.add(s);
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
                    Toast.makeText(requireContext(), "Đã thêm vào \"" + chosen.name + "\"", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (favoriteRepo != null && !allOnlineSongs.isEmpty()) {
            for (Song s : allOnlineSongs) {
                s.setFavorite(favoriteRepo.isFavorite(s));
            }
            applyFilter();
        }
    }
}

