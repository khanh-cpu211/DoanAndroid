package com.example.mymusicapp.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mymusicapp.R;
import com.example.mymusicapp.model.Playlist;
import com.example.mymusicapp.repository.RoomPlaylistRepository;

import java.util.List;

public class PlaylistAdapter extends RecyclerView.Adapter<PlaylistAdapter.VH> {

    public interface Listener {
        void onPlaylistClick(Playlist playlist);
        void onDeletePlaylist(Playlist playlist);
        void onRenamePlaylist(Playlist playlist);   // B5: sửa tên
    }

    private final List<Playlist> playlists;
    private final RoomPlaylistRepository playlistRepo;
    private final Listener listener;

    public PlaylistAdapter(List<Playlist> playlists, RoomPlaylistRepository playlistRepo, Listener listener) {
        this.playlists = playlists;
        this.playlistRepo = playlistRepo;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_playlist, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Playlist p = playlists.get(position);
        h.tvPlaylistName.setText(p.name);
        int count = playlistRepo.getSongCount(p.id);
        h.tvPlaylistCount.setText(count + " bài hát");

        h.itemView.setOnClickListener(v -> listener.onPlaylistClick(p));
        // Nhấn giữ -> chọn Đổi tên / Xóa
        h.itemView.setOnLongClickListener(v -> {
            Context c = v.getContext();
            String[] options = {"Đổi tên", "Xóa"};
            new AlertDialog.Builder(c)
                    .setTitle(p.name)
                    .setItems(options, (d, which) -> {
                        if (which == 0) listener.onRenamePlaylist(p);
                        else listener.onDeletePlaylist(p);
                    })
                    .show();
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return playlists.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvPlaylistName, tvPlaylistCount;

        VH(@NonNull View v) {
            super(v);
            tvPlaylistName = v.findViewById(R.id.tvPlaylistName);
            tvPlaylistCount = v.findViewById(R.id.tvPlaylistCount);
        }
    }
}
