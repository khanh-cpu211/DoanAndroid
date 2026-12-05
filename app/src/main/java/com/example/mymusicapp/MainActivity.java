package com.example.mymusicapp;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.mymusicapp.fragment.LibraryFragment;
import com.example.mymusicapp.fragment.OfflineFragment;
import com.example.mymusicapp.fragment.OnlineFragment;
import com.example.mymusicapp.fragment.Searchable;
import com.example.mymusicapp.model.Song;
import com.example.mymusicapp.player.MusicPlayerManager;
import com.example.mymusicapp.util.CoverLoader;
import com.example.mymusicapp.repository.CloudSyncRepository;
import com.example.mymusicapp.util.InsetsUtil;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class MainActivity extends AppCompatActivity implements MusicPlayerManager.Listener {

    private static final long PROGRESS_INTERVAL_MS = 500;

    private final MusicPlayerManager player = MusicPlayerManager.getInstance();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private View miniPlayer;
    private ImageView miniCover;
    private TextView miniTitle, miniArtist;
    private ImageButton miniPlayPause, miniNext;
    private LinearProgressIndicator miniProgress;
    private String shownCoverKey;

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            updateMiniProgress();
            handler.postDelayed(this, PROGRESS_INTERVAL_MS);
        }
    };

    private SearchView searchView;
    private MenuItem searchMenuItem;
    private String currentQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Thanh hệ thống trong suốt, icon sáng (nền app luôn tối)
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        InsetsUtil.applySystemBarsPadding(findViewById(R.id.mainRoot));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.inflateMenu(R.menu.top_menu);
        setupAccountMenu(toolbar.getMenu());
        setupSearchMenu(toolbar.getMenu());
        toolbar.setOnMenuItemClickListener(this::onTopMenu);

        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            if (searchMenuItem != null && searchMenuItem.isActionViewExpanded()) {
                searchMenuItem.collapseActionView();
            }
            currentQuery = "";
            
            Fragment f;
            int id = item.getItemId();
            if (id == R.id.nav_online) f = new OnlineFragment();
            else if (id == R.id.nav_library) f = new LibraryFragment();
            else f = new OfflineFragment();
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragmentContainer, f).commit();
            return true;
        });
        if (savedInstanceState == null) nav.setSelectedItemId(R.id.nav_offline);

        bindMiniPlayer();
        requestNotificationPermissionIfNeeded();
        if (savedInstanceState == null) syncWithCloud();
    }

    // ------------------------------------------------------------------ B8: đồng bộ đám mây

    /** Đã đăng nhập -> gộp yêu thích/playlist trên Firestore với Room, rồi vẽ lại tab đang mở. */
    private void syncWithCloud() {
        if (!CloudSyncRepository.isSignedIn()) return;
        CloudSyncRepository.pullAndMerge(this, (success, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (success) {
                reloadCurrentTab();
            } else if (error != null) {
                Toast.makeText(this, "Chưa đồng bộ được với tài khoản: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void reloadCurrentTab() {
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        int id = nav.getSelectedItemId();
        Fragment f = id == R.id.nav_online ? new OnlineFragment()
                : id == R.id.nav_library ? new LibraryFragment() : new OfflineFragment();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragmentContainer, f).commitAllowingStateLoss();
    }

    // ------------------------------------------------------------------ mini-player

    private void bindMiniPlayer() {
        miniPlayer = findViewById(R.id.miniPlayer);
        miniCover = findViewById(R.id.miniCover);
        miniTitle = findViewById(R.id.miniTitle);
        miniArtist = findViewById(R.id.miniArtist);
        miniPlayPause = findViewById(R.id.miniPlayPause);
        miniNext = findViewById(R.id.miniNext);
        miniProgress = findViewById(R.id.miniProgress);

        // Bấm mini-player -> mở màn hình phát nhạc
        miniPlayer.setOnClickListener(v ->
                startActivity(new Intent(this, PlayerActivity.class)));
        miniPlayPause.setOnClickListener(v -> player.togglePlayPause());
        miniNext.setOnClickListener(v -> player.next());
    }

    private void renderMiniPlayer() {
        Song s = player.getCurrentSong();
        if (s == null) {
            miniPlayer.setVisibility(View.GONE);
            shownCoverKey = null;
            return;
        }
        miniPlayer.setVisibility(View.VISIBLE);
        miniTitle.setText(s.getTitle());
        miniTitle.setSelected(true); // bật marquee
        miniArtist.setText(s.getArtist());
        miniPlayPause.setImageResource(player.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);

        String key = s.getKey() + "|" + s.getCoverUrl();
        if (!key.equals(shownCoverKey)) {
            shownCoverKey = key;
            CoverLoader.load(miniCover, s.getCoverUrl(), 9);
        }
        updateMiniProgress();
    }

    private void updateMiniProgress() {
        int duration = player.getDuration();
        int percent = duration > 0 ? (int) (player.getCurrentPosition() * 100L / duration) : 0;
        miniProgress.setProgressCompat(percent, false);
    }

    // ------------------------------------------------------------------ vòng đời

    @Override
    protected void onStart() {
        super.onStart();
        player.addListener(this);
        renderMiniPlayer();
        handler.post(ticker);
    }

    @Override
    protected void onStop() {
        super.onStop();
        player.removeListener(this);
        handler.removeCallbacks(ticker);
    }

    @Override
    public void onPlaybackChanged() { renderMiniPlayer(); }

    @Override
    public void onError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------ khác

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void setupSearchMenu(Menu menu) {
        searchMenuItem = menu.findItem(R.id.action_search);
        if (searchMenuItem != null && searchMenuItem.getActionView() instanceof SearchView) {
            searchView = (SearchView) searchMenuItem.getActionView();
            searchView.setQueryHint("Tìm bài hát, ca sĩ,...");
            searchView.setMaxWidth(Integer.MAX_VALUE);

            searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                @Override
                public boolean onQueryTextSubmit(String query) {
                    dispatchSearch(query);
                    searchView.clearFocus();
                    return true;
                }

                @Override
                public boolean onQueryTextChange(String newText) {
                    dispatchSearch(newText);
                    return true;
                }
            });

            searchMenuItem.setOnActionExpandListener(new MenuItem.OnActionExpandListener() {
                @Override
                public boolean onMenuItemActionCollapse(@NonNull MenuItem item) {
                    return true;
                }

                @Override
                public boolean onMenuItemActionExpand(@NonNull MenuItem item) {
                    dispatchSearch("");
                    return true;
                }
            });
        }
    }

    private void dispatchSearch(String query) {
        currentQuery = query != null ? query : "";
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
        if (current instanceof Searchable) {
            ((Searchable) current).onSearchQuery(currentQuery);
        }
    }

    private void setupAccountMenu(Menu menu) {
        MenuItem emailItem = menu.findItem(R.id.menu_user_email);
        MenuItem logoutItem = menu.findItem(R.id.menu_logout);
        if (emailItem != null || logoutItem != null) {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null && user.getEmail() != null) {
                emailItem.setTitle(user.getEmail());
                logoutItem.setTitle("Đăng xuất");
            } else {
                emailItem.setTitle("Chế độ Offline");
                logoutItem.setTitle("Đăng nhập");
            }
        }
    }

    private boolean onTopMenu(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_theme) {
            boolean dark = (getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                    == android.content.res.Configuration.UI_MODE_NIGHT_YES;
            AppCompatDelegate.setDefaultNightMode(dark
                    ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES);
            return true;
        } else if (id == R.id.menu_logout) {
            player.stopAndClear(); // dừng nhạc + tắt thông báo trước khi về màn đăng nhập
            FirebaseAuth.getInstance().signOut();
            Toast.makeText(this, "Đã đăng xuất.", Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            return true;
        }
        return false;
    }
}

