package com.example.mymusicapp.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.mymusicapp.R;
import com.example.mymusicapp.model.Song;
import com.example.mymusicapp.util.CoverLoader;

import java.util.List;
import java.util.Locale;

public class SongAdapter extends RecyclerView.Adapter<SongAdapter.VH> {

    public interface Listener {
        void onClick(Song song, int position);
        void onFavorite(Song song, int position);
        default void onMore(Song song, int position, View anchor) {}
    }

    private final List<Song> data;
    private final Listener listener;

    public SongAdapter(List<Song> data, Listener listener) {
        this.data = data;
        this.listener = listener;
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int viewType) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_song, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        Song s = data.get(pos);
        h.tvTitle.setText(s.getTitle());
        long sec = s.getDuration() / 1000;
        h.tvArtist.setText(sec > 0   // online chưa biết độ dài -> chỉ hiện tên ca sĩ
                ? String.format(Locale.getDefault(), "%s • %02d:%02d", s.getArtist(), sec / 60, sec % 60)
                : s.getArtist());
        h.btnFavorite.setImageResource(s.isFavorite()
                ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);

        CoverLoader.load(h.imgCover, s.getCoverUrl(), 12); // Glide: ảnh bìa, lỗi/không có -> icon nốt nhạc
        h.itemView.setOnClickListener(v -> listener.onClick(s, h.getBindingAdapterPosition()));
        h.btnFavorite.setOnClickListener(v -> listener.onFavorite(s, h.getBindingAdapterPosition()));
        h.btnMore.setOnClickListener(v -> listener.onMore(s, h.getBindingAdapterPosition(), v));
    }

    @Override public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView imgCover;
        TextView tvTitle, tvArtist;
        ImageButton btnFavorite, btnMore;

        VH(@NonNull View v) {
            super(v);
            imgCover = v.findViewById(R.id.imgCover);
            tvTitle = v.findViewById(R.id.tvTitle);
            tvArtist = v.findViewById(R.id.tvArtist);
            btnFavorite = v.findViewById(R.id.btnFavorite);
            btnMore = v.findViewById(R.id.btnMore);
        }
    }
}
