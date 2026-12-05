package com.example.mymusicapp.player;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.example.mymusicapp.PlayerActivity;
import com.example.mymusicapp.R;
import com.example.mymusicapp.model.Song;

/**
 * BƯỚC A5 - Foreground Service giữ nhạc phát khi thoát app / tắt màn hình.
 *
 * Service KHÔNG tự phát nhạc: việc phát vẫn do MusicPlayerManager lo (kể cả audio focus,
 * rút tai nghe). Service chỉ:
 *   1. Chạy foreground để hệ thống không giết tiến trình khi app ở nền.
 *   2. Hiện thông báo có nút  ⏮  ⏯  ⏭  ✕  và cập nhật khi đổi bài / play / pause.
 *   3. Tự tắt khi không còn bài nào (bấm ✕ hoặc stopAndClear()).
 */
public class MusicService extends Service implements MusicPlayerManager.Listener {

    private static final String CHANNEL_ID = "music_playback";
    private static final int NOTIFICATION_ID = 1001;

    private static final String ACTION_PREV = "com.example.mymusicapp.PREV";
    private static final String ACTION_TOGGLE = "com.example.mymusicapp.TOGGLE";
    private static final String ACTION_NEXT = "com.example.mymusicapp.NEXT";
    private static final String ACTION_CLOSE = "com.example.mymusicapp.CLOSE";

    private final MusicPlayerManager player = MusicPlayerManager.getInstance();

    /** Service đang chạy chưa (chỉ dùng trên main thread). */
    private static boolean running;

    /** Gọi từ MusicPlayerManager.playAt(): khởi động service (gọi nhiều lần cũng không sao). */
    public static void start(Context context) {
        if (running) return; // đang chạy rồi thì thông báo tự cập nhật qua Listener
        try {
            ContextCompat.startForegroundService(context, new Intent(context, MusicService.class));
        } catch (Exception e) {
            // Android 12+ chặn mở foreground service khi app đang ở nền -> vẫn phát, chỉ thiếu thông báo
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        createChannel();
        player.addListener(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Phải gọi startForeground ngay (trong vòng 5 giây) sau startForegroundService
        goForeground();

        String action = intent != null ? intent.getAction() : null;
        if (ACTION_PREV.equals(action)) player.prev();
        else if (ACTION_TOGGLE.equals(action)) player.togglePlayPause();
        else if (ACTION_NEXT.equals(action)) player.next();
        else if (ACTION_CLOSE.equals(action)) player.stopAndClear(); // -> onPlaybackChanged -> stopSelf

        if (player.getCurrentSong() == null) stopService();
        return START_NOT_STICKY; // bị hệ thống giết thì thôi, không tự bật lại khi không có hàng đợi
    }

    @Override
    public void onDestroy() {
        running = false;
        player.removeListener(this);
        super.onDestroy();
    }

    @Nullable @Override
    public IBinder onBind(Intent intent) { return null; }

    // ---------------------------------------------------------------- lắng nghe manager

    @Override
    public void onPlaybackChanged() {
        if (player.getCurrentSong() == null) {
            stopService();
            return;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification());
    }

    // ---------------------------------------------------------------- thông báo

    private void goForeground() {
        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK : 0;
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type);
    }

    private void stopService() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private Notification buildNotification() {
        Song song = player.getCurrentSong();
        String title = song != null ? song.getTitle() : getString(R.string.app_name);
        String text = song == null ? "" : player.isPreparing() ? "Đang tải…" : song.getArtist();
        boolean playing = player.isPlaying();

        // Bấm vào thông báo -> mở màn hình Player
        Intent open = new Intent(this, PlayerActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_music_note)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(content)
                .setDeleteIntent(action(ACTION_CLOSE, 4))
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setOngoing(playing)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .addAction(R.drawable.ic_prev, "Bài trước", action(ACTION_PREV, 1))
                .addAction(playing ? R.drawable.ic_pause : R.drawable.ic_play,
                        playing ? "Tạm dừng" : "Phát", action(ACTION_TOGGLE, 2))
                .addAction(R.drawable.ic_next, "Bài sau", action(ACTION_NEXT, 3))
                .addAction(R.drawable.ic_close, "Đóng", action(ACTION_CLOSE, 4))
                .setStyle(new androidx.media.app.NotificationCompat.MediaStyle()
                        .setShowActionsInCompactView(0, 1, 2))
                .build();
    }

    private PendingIntent action(String action, int requestCode) {
        Intent i = new Intent(this, MusicService.class).setAction(action);
        return PendingIntent.getService(this, requestCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Phát nhạc",
                NotificationManager.IMPORTANCE_LOW); // LOW: không kêu, không rung
        ch.setDescription("Điều khiển nhạc đang phát");
        ch.setShowBadge(false);
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.createNotificationChannel(ch);
    }
}
