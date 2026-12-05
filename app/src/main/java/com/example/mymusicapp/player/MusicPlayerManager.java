package com.example.mymusicapp.player;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;

import androidx.core.content.ContextCompat;

import com.example.mymusicapp.model.Song;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Bộ phát nhạc trung tâm (singleton) dùng MediaPlayer.
 * Phát được cả file local (content://) lẫn URL online (https://).
 * Mọi hàm phải gọi trên main thread.
 *
 * Khởi tạo một lần trong MusicApp: MusicPlayerManager.getInstance().init(this)
 */
public class MusicPlayerManager {

    /** Lắng nghe thay đổi trạng thái (đổi bài, play/pause, shuffle, repeat, ...). */
    public interface Listener {
        void onPlaybackChanged();
        default void onError(String message) {}
    }

    private static final AudioAttributes ATTRS = new AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .build();

    private static MusicPlayerManager instance;

    private Context appContext;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private MediaPlayer mediaPlayer;
    private boolean prepared;

    private List<Song> queue = new ArrayList<>();
    private int currentIndex = -1;
    private boolean isShuffle = false;
    private boolean isRepeat = false;      // lặp lại 1 bài
    private final Deque<Integer> history = new ArrayDeque<>(); // để "bài trước" khi shuffle
    private final Random random = new Random();

    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private boolean resumeOnFocusGain;
    private int errorStreak;
    private boolean noisyRegistered;

    public static synchronized MusicPlayerManager getInstance() {
        if (instance == null) instance = new MusicPlayerManager();
        return instance;
    }

    private MusicPlayerManager() {}

    public void init(Context context) {
        if (appContext != null) return;
        appContext = context.getApplicationContext();
        audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
    }

    // ---------------------------------------------------------------- listeners

    public void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void notifyChange() {
        for (Listener l : listeners) l.onPlaybackChanged();
    }

    private void notifyError(String msg) {
        for (Listener l : listeners) l.onError(msg);
    }

    // ---------------------------------------------------------------- phát

    public void playQueue(List<Song> songs, int index) {
        if (songs == null || songs.isEmpty()) return;
        this.queue = new ArrayList<>(songs);
        history.clear();
        errorStreak = 0;
        playAt(index);
    }

    public void playAt(int index) {
        if (appContext == null || queue.isEmpty() || index < 0 || index >= queue.size()) return;
        currentIndex = index;
        Song song = queue.get(currentIndex);

        prepared = false;
        resumeOnFocusGain = false;
        try {
            MediaPlayer mp = ensurePlayer();
            mp.reset();
            configure(mp);
            String playUri = song.getPlayUri();
            if (playUri == null || playUri.trim().isEmpty()) {
                handleError("Đường dẫn bài hát trống: " + song.getTitle());
                return;
            }
            playUri = playUri.trim();
            if (playUri.startsWith("http://") || playUri.startsWith("https://")) {
                mp.setDataSource(playUri);
            } else {
                mp.setDataSource(appContext, Uri.parse(playUri));
            }
            mp.prepareAsync();
        } catch (Exception e) {
            handleError("Không thể phát: " + song.getTitle());
            return;
        }
        MusicService.start(appContext); // A5: giữ phát khi app ở nền + thông báo
        notifyChange(); // báo UI đổi bài (lúc này chưa phát, đang chuẩn bị)
    }

    /** Phát / tạm dừng. */
    public void togglePlayPause() {
        if (isPlaying()) pause(); else play();
    }

    public void play() {
        // A7: bài trước đó lỗi hết (player đã giải phóng) -> bấm Phát là thử tải lại bài hiện tại
        if (mediaPlayer == null && getCurrentSong() != null) {
            errorStreak = 0;
            playAt(currentIndex);
            return;
        }
        if (mediaPlayer == null || !prepared || isPlaying()) return;
        if (!requestFocus()) { notifyError("Không giành được quyền phát âm thanh"); return; }
        mediaPlayer.setVolume(1f, 1f);
        mediaPlayer.start();
        registerNoisy();
        notifyChange();
    }

    public void pause() {
        resumeOnFocusGain = false;
        if (mediaPlayer == null || !prepared || !isPlaying()) return;
        mediaPlayer.pause();
        unregisterNoisy();
        notifyChange();
    }

    public void next() {
        if (queue.isEmpty()) return;
        if (currentIndex >= 0) {
            history.push(currentIndex);
            if (history.size() > 50) history.removeLast();
        }
        int n;
        if (isShuffle && queue.size() > 1) {
            do { n = random.nextInt(queue.size()); } while (n == currentIndex);
        } else {
            n = (currentIndex + 1) % queue.size();
        }
        playAt(n);
    }

    public void prev() {
        if (queue.isEmpty()) return;
        // Đã nghe quá 3 giây -> quay về đầu bài (giống Spotify)
        if (prepared && getCurrentPosition() > 3000) { seekTo(0); return; }
        if (isShuffle && !history.isEmpty()) {
            playAt(history.pop());
        } else {
            playAt((currentIndex - 1 + queue.size()) % queue.size());
        }
    }

    public void seekTo(int msec) {
        if (mediaPlayer != null && prepared) {
            mediaPlayer.seekTo(msec);
            notifyChange();
        }
    }

    /** Dừng hẳn, xoá hàng đợi và giải phóng MediaPlayer (nút "đóng" ở thông báo). */
    public void stopAndClear() {
        unregisterNoisy();
        abandonFocus();
        releasePlayer();
        queue = new ArrayList<>();
        history.clear();
        currentIndex = -1;
        resumeOnFocusGain = false;
        notifyChange();
    }

    // ---------------------------------------------------------------- trạng thái

    public Song getCurrentSong() {
        return (currentIndex >= 0 && currentIndex < queue.size()) ? queue.get(currentIndex) : null;
    }

    public List<Song> getQueue() { return Collections.unmodifiableList(queue); }
    public int getCurrentIndex() { return currentIndex; }

    public boolean isPlaying() {
        try {
            return mediaPlayer != null && prepared && mediaPlayer.isPlaying();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    /** true khi đang tải/chuẩn bị bài (đã chọn bài nhưng chưa phát được). */
    public boolean isPreparing() {
        return mediaPlayer != null && !prepared && getCurrentSong() != null;
    }

    public int getCurrentPosition() {
        try {
            return (mediaPlayer != null && prepared) ? mediaPlayer.getCurrentPosition() : 0;
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    public int getDuration() {
        try {
            if (mediaPlayer != null && prepared) {
                int d = mediaPlayer.getDuration();
                if (d > 0) return d;
            }
        } catch (IllegalStateException ignored) { }
        Song s = getCurrentSong();
        return s != null ? (int) s.getDuration() : 0;
    }

    public boolean isShuffle() { return isShuffle; }
    public void toggleShuffle() { isShuffle = !isShuffle; notifyChange(); }
    public boolean isRepeat() { return isRepeat; }
    public void toggleRepeat() { isRepeat = !isRepeat; notifyChange(); }

    // ---------------------------------------------------------------- MediaPlayer nội bộ

    private MediaPlayer ensurePlayer() {
        if (mediaPlayer != null) return mediaPlayer;
        MediaPlayer mp = new MediaPlayer();
        mp.setOnPreparedListener(p -> {
            prepared = true;
            errorStreak = 0;
            if (requestFocus()) {
                p.setVolume(1f, 1f);
                p.start();
                registerNoisy();
            }
            notifyChange();
        });
        mp.setOnCompletionListener(p -> {
            if (isRepeat) playAt(currentIndex); else next();
        });
        mp.setOnErrorListener((p, what, extra) -> {
            Song s = getCurrentSong();
            handleError("Lỗi phát nhạc" + (s != null ? ": " + s.getTitle() : ""));
            return true;
        });
        mediaPlayer = mp;
        return mp;
    }

    /** Phải gọi lại sau mỗi lần reset(). */
    private void configure(MediaPlayer mp) {
        mp.setAudioAttributes(ATTRS);
        mp.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK);
    }

    private void releasePlayer() {
        prepared = false;
        if (mediaPlayer != null) {
            try { mediaPlayer.release(); } catch (Exception ignored) { }
            mediaPlayer = null;
        }
    }

    /** Lỗi bài hiện tại: báo UI, tự chuyển bài kế tiếp (tối đa hết 1 vòng hàng đợi). */
    private void handleError(String message) {
        prepared = false;
        errorStreak++;
        notifyError(message);
        if (queue.size() > 1 && errorStreak < queue.size()) {
            next();
        } else {
            // Cả hàng đợi đều lỗi (vd. mất mạng): dừng hẳn, giữ bài hiện tại để người dùng bấm Phát thử lại
            unregisterNoisy();
            abandonFocus();
            releasePlayer();   // isPreparing() = false -> UI / thông báo không kẹt ở "Đang tải…"
            notifyChange();
        }
    }

    // ---------------------------------------------------------------- audio focus

    private final AudioManager.OnAudioFocusChangeListener focusListener = change -> {
        switch (change) {
            case AudioManager.AUDIOFOCUS_LOSS:
                resumeOnFocusGain = false;
                if (isPlaying()) { mediaPlayer.pause(); unregisterNoisy(); notifyChange(); }
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                if (isPlaying()) {
                    resumeOnFocusGain = true;
                    mediaPlayer.pause();
                    unregisterNoisy();
                    notifyChange();
                }
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                if (mediaPlayer != null && prepared) mediaPlayer.setVolume(0.2f, 0.2f);
                break;
            case AudioManager.AUDIOFOCUS_GAIN:
                if (mediaPlayer != null && prepared) {
                    mediaPlayer.setVolume(1f, 1f);
                    if (resumeOnFocusGain) {
                        resumeOnFocusGain = false;
                        mediaPlayer.start();
                        registerNoisy();
                        notifyChange();
                    }
                }
                break;
            default:
                break;
        }
    };

    @SuppressWarnings("deprecation")
    private boolean requestFocus() {
        if (audioManager == null) return true;
        int result;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (focusRequest == null) {
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(ATTRS)
                        .setOnAudioFocusChangeListener(focusListener)
                        .build();
            }
            result = audioManager.requestAudioFocus(focusRequest);
        } else {
            result = audioManager.requestAudioFocus(focusListener,
                    AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @SuppressWarnings("deprecation")
    private void abandonFocus() {
        if (audioManager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (focusRequest != null) audioManager.abandonAudioFocusRequest(focusRequest);
        } else {
            audioManager.abandonAudioFocus(focusListener);
        }
    }

    // ---------------------------------------------------------------- rút tai nghe -> tạm dừng

    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) pause();
        }
    };

    private void registerNoisy() {
        if (noisyRegistered || appContext == null) return;
        ContextCompat.registerReceiver(appContext, noisyReceiver,
                new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED);
        noisyRegistered = true;
    }

    private void unregisterNoisy() {
        if (!noisyRegistered || appContext == null) return;
        try { appContext.unregisterReceiver(noisyReceiver); } catch (Exception ignored) { }
        noisyRegistered = false;
    }
}
