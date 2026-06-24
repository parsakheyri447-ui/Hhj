package com.parsa.player;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Binder;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.io.IOException;
import java.util.List;

/**
 * سرویس پخش موزیک در پس‌زمینه.
 * MediaPlayer را نگه می‌دارد، نوتیفیکیشن نمایش می‌دهد و
 * عملیات پخش/توقف/بعدی/قبلی را مدیریت می‌کند.
 */
public class MusicService extends Service {

    public static final String CHANNEL_ID = "parsa_player_channel";
    public static final int NOTIFICATION_ID = 1;

    public static final String ACTION_PLAY_PAUSE = "com.parsa.player.ACTION_PLAY_PAUSE";
    public static final String ACTION_NEXT = "com.parsa.player.ACTION_NEXT";
    public static final String ACTION_PREV = "com.parsa.player.ACTION_PREV";

    private MediaPlayer mediaPlayer;
    private List<Song> songList;
    private int currentPosition = -1;

    private final IBinder binder = new MusicBinder();

    public interface PlaybackListener {
        void onSongChanged(int position);
        void onPlaybackStateChanged(boolean isPlaying);
        void onProgress(int currentMs, int totalMs);
    }

    private PlaybackListener playbackListener;

    public class MusicBinder extends Binder {
        MusicService getService() {
            return MusicService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setOnCompletionListener(mp -> playNext());
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            switch (intent.getAction()) {
                case ACTION_PLAY_PAUSE:
                    togglePlayPause();
                    break;
                case ACTION_NEXT:
                    playNext();
                    break;
                case ACTION_PREV:
                    playPrev();
                    break;
            }
        }
        return START_STICKY;
    }

    public void setPlaybackListener(PlaybackListener listener) {
        this.playbackListener = listener;
    }

    public void setSongList(List<Song> songs) {
        this.songList = songs;
    }

    public void playSongAt(int position) {
        if (songList == null || position < 0 || position >= songList.size()) return;

        currentPosition = position;
        Song song = songList.get(position);

        try {
            mediaPlayer.reset();
            mediaPlayer.setDataSource(song.getPath());
            mediaPlayer.prepare();
            mediaPlayer.start();

            if (playbackListener != null) {
                playbackListener.onSongChanged(position);
                playbackListener.onPlaybackStateChanged(true);
            }

            startForeground(NOTIFICATION_ID, buildNotification(song, true));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void togglePlayPause() {
        if (mediaPlayer == null || currentPosition == -1) return;

        if (mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            if (playbackListener != null) playbackListener.onPlaybackStateChanged(false);
        } else {
            mediaPlayer.start();
            if (playbackListener != null) playbackListener.onPlaybackStateChanged(true);
        }

        if (songList != null && currentPosition >= 0) {
            Notification notification = buildNotification(songList.get(currentPosition), mediaPlayer.isPlaying());
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIFICATION_ID, notification);
        }
    }

    public void playNext() {
        if (songList == null || songList.isEmpty()) return;
        int next = (currentPosition + 1) % songList.size();
        playSongAt(next);
    }

    public void playPrev() {
        if (songList == null || songList.isEmpty()) return;
        int prev = (currentPosition - 1 + songList.size()) % songList.size();
        playSongAt(prev);
    }

    public void seekTo(int ms) {
        if (mediaPlayer != null) {
            mediaPlayer.seekTo(ms);
        }
    }

    public boolean isPlaying() {
        return mediaPlayer != null && mediaPlayer.isPlaying();
    }

    public int getCurrentPositionMs() {
        return mediaPlayer != null ? mediaPlayer.getCurrentPosition() : 0;
    }

    public int getDurationMs() {
        return mediaPlayer != null ? mediaPlayer.getDuration() : 0;
    }

    public int getCurrentSongIndex() {
        return currentPosition;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(Song song, boolean isPlaying) {
        Intent openAppIntent = new Intent(this, MainActivity.class);
        PendingIntent contentIntent = PendingIntent.getActivity(
                this, 0, openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        PendingIntent playPauseIntent = buildActionIntent(ACTION_PLAY_PAUSE, 1);
        PendingIntent nextIntent = buildActionIntent(ACTION_NEXT, 2);
        PendingIntent prevIntent = buildActionIntent(ACTION_PREV, 3);

        int playPauseIcon = isPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play;

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(song.getTitle())
                .setContentText(song.getArtist())
                .setContentIntent(contentIntent)
                .addAction(android.R.drawable.ic_media_previous, "Prev", prevIntent)
                .addAction(playPauseIcon, "PlayPause", playPauseIntent)
                .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
                .setOngoing(isPlaying)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private PendingIntent buildActionIntent(String action, int requestCode) {
        Intent intent = new Intent(this, MusicService.class);
        intent.setAction(action);
        return PendingIntent.getService(
                this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}
