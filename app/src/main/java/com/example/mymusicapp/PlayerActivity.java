package com.example.mymusicapp;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mymusicapp.model.Song;
import com.example.mymusicapp.player.MusicPlayerManager;
import com.example.mymusicapp.repository.FavoriteRepository;
import com.example.mymusicapp.repository.RoomFavoriteRepository;
import com.example.mymusicapp.util.CoverLoader;
import com.example.mymusicapp.util.InsetsUtil;
import com.example.mymusicapp.util.TimeUtil;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

public class PlayerActivity extends AppCompatActivity implements MusicPlayerManager.Listener {

    private static final long PROGRESS_INTERVAL_MS = 500;

    private final MusicPlayerManager player = MusicPlayerManager.getInstance();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FavoriteRepository favorites;

    private ImageView imgCover;
    private TextView tvTitle, tvArtist, tvCurrent, tvTotal;
    private ImageButton btnFavorite, btnShuffle, btnPrev, btnNext, btnRepeat;
    private FloatingActionButton btnPlayPause;
    private SeekBar seekBar;

    private boolean dragging;
    private String shownCoverKey;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            updateProgress();
            handler.postDelayed(this, PROGRESS_INTERVAL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(b);
        setContentView(R.layout.activity_player);
        InsetsUtil.applySystemBarsPadding(findViewById(R.id.playerRoot));

        // Mở Player mà chưa có bài nào (vd. mở từ thông báo cũ) -> đóng
        if (player.getCurrentSong() == null) { finish(); return; }

        favorites = new RoomFavoriteRepository(this); // yêu thích lưu bằng Room (Người B)

        ((MaterialToolbar) findViewById(R.id.playerToolbar))
                .setNavigationOnClickListener(v -> finish());

        imgCover = findViewById(R.id.imgPlayerCover);
        tvTitle = findViewById(R.id.tvPlayerTitle);
        tvArtist = findViewById(R.id.tvPlayerArtist);
        tvCurrent = findViewById(R.id.tvCurrentTime);
        tvTotal = findViewById(R.id.tvTotalTime);
        btnFavorite = findViewById(R.id.btnPlayerFavorite);
        btnShuffle = findViewById(R.id.btnShuffle);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        btnRepeat = findViewById(R.id.btnRepeat);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        seekBar = findViewById(R.id.seekBar);

        btnPlayPause.setOnClickListener(v -> player.togglePlayPause());
        btnNext.setOnClickListener(v -> player.next());
        btnPrev.setOnClickListener(v -> player.prev());
        btnShuffle.setOnClickListener(v -> player.toggleShuffle());
        btnRepeat.setOnClickListener(v -> player.toggleRepeat());
        btnFavorite.setOnClickListener(v -> {
            Song s = player.getCurrentSong();
            if (s == null) return;
            s.setFavorite(favorites.toggle(s));
            renderFavorite(s);
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) tvCurrent.setText(TimeUtil.format(progress));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                dragging = false;
                player.seekTo(sb.getProgress());
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (isFinishing()) return;
        player.addListener(this);
        render();
        handler.post(ticker);
    }

    @Override
    protected void onStop() {
        super.onStop();
        player.removeListener(this);
        handler.removeCallbacks(ticker);
    }

    @Override
    public void onPlaybackChanged() { render(); }

    @Override
    public void onError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------ hiển thị

    private void render() {
        Song s = player.getCurrentSong();
        if (s == null) { finish(); return; } // đã bấm "Đóng" ở thông báo

        tvTitle.setText(s.getTitle());
        tvTitle.setSelected(true); // bật marquee
        tvArtist.setText(s.getArtist());

        String key = s.getKey() + "|" + s.getCoverUrl();
        if (!key.equals(shownCoverKey)) {
            shownCoverKey = key;
            CoverLoader.load(imgCover, s.getCoverUrl(), 80);
        }

        s.setFavorite(favorites.isFavorite(s));
        renderFavorite(s);

        btnPlayPause.setImageResource(player.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        tint(btnShuffle, player.isShuffle());
        tint(btnRepeat, player.isRepeat());

        int duration = Math.max(1, player.getDuration());
        seekBar.setMax(duration);
        tvTotal.setText(TimeUtil.format(player.getDuration()));
        updateProgress();
    }

    private void renderFavorite(Song s) {
        btnFavorite.setImageResource(s.isFavorite() ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
    }

    private void updateProgress() {
        if (dragging) return;
        int pos = player.getCurrentPosition();
        seekBar.setProgress(pos);
        tvCurrent.setText(TimeUtil.format(pos));
    }

    /** Bật = màu mint, tắt = màu xám. */
    private void tint(ImageButton button, boolean active) {
        int color = ContextCompat.getColor(this, active ? R.color.brand_mint : R.color.text_secondary);
        ImageViewCompat.setImageTintList(button, ColorStateList.valueOf(color));
    }
}
