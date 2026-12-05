package com.example.mymusicapp.fragment;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mymusicapp.R;
import com.example.mymusicapp.adapter.PlaylistAdapter;
import com.example.mymusicapp.adapter.SongAdapter;
import com.example.mymusicapp.model.Playlist;
import com.example.mymusicapp.model.Song;
import com.example.mymusicapp.player.MusicPlayerManager;
import com.example.mymusicapp.repository.RoomFavoriteRepository;
import com.example.mymusicapp.repository.RoomPlaylistRepository;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.tabs.TabLayout;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LibraryFragment extends Fragment implements Searchable {

    private RecyclerView rvLibrary;
    private TabLayout tabLibrary;
    private ExtendedFloatingActionButton fabNewPlaylist;

    private RoomFavoriteRepository favoriteRepo;
    private RoomPlaylistRepository playlistRepo;

    private final List<Song> favoriteSongs = new ArrayList<>();
    private SongAdapter favoriteAdapter;

    private final List<Playlist> playlists = new ArrayList<>();
    private PlaylistAdapter playlistAdapter;

    private Playlist openedPlaylist = null;
    private String currentQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_library, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        favoriteRepo = new RoomFavoriteRepository(requireContext());
        playlistRepo = new RoomPlaylistRepository(requireContext());

        rvLibrary = view.findViewById(R.id.rvLibrary);
        tabLibrary = view.findViewById(R.id.tabLibrary);
        fabNewPlaylist = view.findViewById(R.id.fabNewPlaylist);

        rvLibrary.setLayoutManager(new LinearLayoutManager(requireContext()));

        favoriteAdapter = new SongAdapter(favoriteSongs, new SongAdapter.Listener() {
            @Override
            public void onClick(Song song, int position) {
                MusicPlayerManager.getInstance().playQueue(favoriteSongs, position);
            }

            @Override
            public void onFavorite(Song song, int position) {
                favoriteRepo.toggle(song);
                Toast.makeText(requireContext(), "Đã bỏ khỏi yêu thích.",
                        Toast.LENGTH_SHORT).show();
                loadFavorites();
            }

            @Override
            public void onMore(Song song, int position, View anchor) {
                showAddToPlaylistDialog(song);
            }
        });

        playlistAdapter = new PlaylistAdapter(playlists, playlistRepo, new PlaylistAdapter.Listener() {
            @Override
            public void onPlaylistClick(Playlist playlist) {
                openPlaylistDetail(playlist);
            }

            @Override
            public void onDeletePlaylist(Playlist playlist) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Xóa Playlist.")
                        .setMessage("Bạn muốn xóa Playlist " + playlist.name + "?")
                        .setPositiveButton("Xóa", (d, w) -> {
                            playlistRepo.deletePlaylist(playlist.id);
                            loadPlaylist();
                            Toast.makeText(requireContext(), "Đã xóa Playlist " + playlist.name, Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Hủy", null)
                        .show();
            }

            @Override
            public void onRenamePlaylist(Playlist playlist) {
                showRenamePlaylistDialog(playlist);
            }
        });

        fabNewPlaylist.setOnClickListener(v -> {
            if (openedPlaylist != null) {
                openedPlaylist = null;
                fabNewPlaylist.setText(R.string.new_playlist);
                loadPlaylist();
            } else {
                showCreatePlaylistDialog();
            }
        });

    tabLibrary.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
        @Override
        public void onTabSelected(TabLayout.Tab tab) {
            openedPlaylist = null;
            fabNewPlaylist.setText(R.string.new_playlist);
            if (tab.getPosition() == 0) {
                fabNewPlaylist.hide();
                loadFavorites();
            } else {
                fabNewPlaylist.show();
                loadPlaylist();
            }
        }

        @Override
        public void onTabUnselected(TabLayout.Tab tab) {

        }

        @Override
        public void onTabReselected(TabLayout.Tab tab) {
            if (tab.getPosition() == 1 && openedPlaylist != null) {
                openedPlaylist = null;
                fabNewPlaylist.setText(R.string.new_playlist);
                loadPlaylist();
            }
        }
    });

    fabNewPlaylist.hide();
    loadFavorites();
    }

    private void showCreatePlaylistDialog() {
        EditText edt = new EditText(requireContext());
        edt.setHint("Nhập tên playlist...");
        edt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        edt.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(requireContext())
                .setTitle("Tạo Playlist mới")
                .setView(edt)
                .setPositiveButton("Tạo", (dialog, which) -> {
                    String name = edt.getText().toString().trim();
                    if (!name.isEmpty()) {
                        playlistRepo.createPlaylist(name);
                        loadPlaylist();
                        Toast.makeText(requireContext(), "Đã tạo Playlist \"" + name + "\"", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    /** B5: sửa tên playlist. */
    private void showRenamePlaylistDialog(Playlist playlist) {
        EditText edt = new EditText(requireContext());
        edt.setHint("Nhập tên playlist...");
        edt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edt.setSingleLine(true);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        edt.setPadding(pad, pad, pad, pad);
        edt.setText(playlist.name);
        if (playlist.name != null) edt.setSelection(playlist.name.length());

        new AlertDialog.Builder(requireContext())
                .setTitle("Đổi tên Playlist")
                .setView(edt)
                .setPositiveButton("Lưu", (dialog, which) -> {
                    String name = edt.getText().toString().trim();
                    if (!name.isEmpty() && !name.equals(playlist.name)) {
                        playlistRepo.renamePlaylist(playlist.id, name);
                        loadPlaylist();
                        Toast.makeText(requireContext(), "Đã đổi tên thành \"" + name + "\"", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onSearchQuery(String query) {
        this.currentQuery = query != null ? query : "";
        refreshCurretnTab();
    }

    private void refreshCurretnTab() {
        if (tabLibrary == null) return;
        if (tabLibrary.getSelectedTabPosition() == 0) {
            fabNewPlaylist.hide();
            loadFavorites();
        } else {
            fabNewPlaylist.show();
            if (openedPlaylist != null) {
                openPlaylistDetail(openedPlaylist);
            } else {
                loadPlaylist();
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshCurretnTab();
    }

    private void loadFavorites() {
        favoriteSongs.clear();
        String q = normalize(currentQuery);
        for (Song s : favoriteRepo.getAllFavoriteSongs()) {
            if (q.isEmpty() || normalize(s.getTitle()).contains(q) || normalize(s.getArtist()).contains(q)) {
                favoriteSongs.add(s);
            }
        }
        rvLibrary.setAdapter(favoriteAdapter);
        favoriteAdapter.notifyDataSetChanged();
    }

    private void loadPlaylist() {
        playlists.clear();
        String q = normalize(currentQuery);
        for (Playlist p : playlistRepo.getAllPlaylists()) {
            if (q.isEmpty() || normalize(p.name).contains(q)) {
                playlists.add(p);
            }
        }
        rvLibrary.setAdapter(playlistAdapter);
        playlistAdapter.notifyDataSetChanged();
    }

    private void openPlaylistDetail(Playlist playlist) {
        openedPlaylist = playlist;
        fabNewPlaylist.setText("<- Danh sách Playlist.");
        String q = normalize(currentQuery);
        List<Song> songsInPl = new ArrayList<>();
        for (Song s : playlistRepo.getSongInPlaylist(playlist.id)) {
            if (q.isEmpty() || normalize(s.getTitle()).contains(q) || normalize(s.getArtist()).contains(q)) {
                songsInPl.add(s);
            }
        }

        SongAdapter detailAdapter = new SongAdapter(songsInPl, new SongAdapter.Listener() {
            @Override
            public void onClick(Song song, int position) {
                MusicPlayerManager.getInstance().playQueue(songsInPl, position);
            }

            @Override
            public void onFavorite(Song song, int position) {
                favoriteRepo.toggle(song);
                if (rvLibrary.getAdapter() != null) {
                    rvLibrary.getAdapter().notifyItemChanged(position);
                }
            }

            @Override
            public void onMore(Song song, int position, View anchor) {
                new AlertDialog.Builder(requireContext())
                        .setTitle(song.getTitle())
                        .setItems(new String[]{"Xóa khỏi Playlist"}, (d, w) -> {
                            playlistRepo.removeSongFromPlaylist(playlist.id, song);
                            Toast.makeText(requireContext(), "Đã xóa khỏi Playlist.", Toast.LENGTH_SHORT).show();
                            openPlaylistDetail(playlist);
                        })
                        .show();
            }
        });
        rvLibrary.setAdapter(detailAdapter);
    }

    private void showAddToPlaylistDialog(Song song) {
        List<Playlist> all = playlistRepo.getAllPlaylists();
        if (all.isEmpty()) {
            Toast.makeText(requireContext(), "Chưa có Playlist nào. Hãy tạo trong tab Thư viện!", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[all.size()];
        for (int i = 0; i < all.size(); i++) names[i] = all.get(i).name;

        new AlertDialog.Builder(requireContext())
                .setTitle("Thêm vào Playlist")
                .setItems(names, (dialog, which) -> {
                    Playlist chosen = all.get(which);
                    playlistRepo.addSongToPlaylist(chosen.id, song);
                    Toast.makeText(requireContext(), "Đã thêm vào Playlist " + chosen.name, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private static String normalize(String text) {
        if (text == null) return "";
        String temp = Normalizer.normalize(text, Normalizer.Form.NFD);
        return temp.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).trim();
    }
}


