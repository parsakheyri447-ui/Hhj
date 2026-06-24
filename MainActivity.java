package com.parsa.player;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity implements MusicService.PlaybackListener {

    private static final int REQUEST_CODE_AUDIO_PERMISSION = 100;

    private RecyclerView recyclerSongs;
    private TextView tvNowPlayingTitle, tvNowPlayingArtist, tvCurrentTime, tvTotalTime, tvNoSongs;
    private SeekBar seekBar;
    private ImageButton btnPlayPause, btnNext, btnPrev;
    private android.widget.LinearLayout layoutPermission, layoutNowPlaying;
    private android.widget.Button btnGrantPermission;

    private List<Song> songList = new ArrayList<>();
    private SongAdapter songAdapter;

    private MusicService musicService;
    private boolean isServiceBound = false;

    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private Runnable progressRunnable;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            MusicService.MusicBinder binder = (MusicService.MusicBinder) service;
            musicService = binder.getService();
            musicService.setSongList(songList);
            musicService.setPlaybackListener(MainActivity.this);
            isServiceBound = true;
            startProgressUpdates();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            isServiceBound = false;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bindViews();
        setupRecyclerView();
        setupControls();

        if (hasAudioPermission()) {
            loadSongsAndBindService();
        } else {
            showPermissionUI();
        }
    }

    private void bindViews() {
        recyclerSongs = findViewById(R.id.recyclerSongs);
        tvNowPlayingTitle = findViewById(R.id.tvNowPlayingTitle);
        tvNowPlayingArtist = findViewById(R.id.tvNowPlayingArtist);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        tvNoSongs = findViewById(R.id.tvNoSongs);
        seekBar = findViewById(R.id.seekBar);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnNext = findViewById(R.id.btnNext);
        btnPrev = findViewById(R.id.btnPrev);
        layoutPermission = findViewById(R.id.layoutPermission);
        layoutNowPlaying = findViewById(R.id.layoutNowPlaying);
        btnGrantPermission = findViewById(R.id.btnGrantPermission);
    }

    private void setupRecyclerView() {
        songAdapter = new SongAdapter(songList, position -> {
            if (isServiceBound) {
                musicService.playSongAt(position);
                songAdapter.setPlayingPosition(position);
            }
        });
        recyclerSongs.setLayoutManager(new LinearLayoutManager(this));
        recyclerSongs.setAdapter(songAdapter);
    }

    private void setupControls() {
        btnPlayPause.setOnClickListener(v -> {
            if (isServiceBound) {
                musicService.togglePlayPause();
            }
        });

        btnNext.setOnClickListener(v -> {
            if (isServiceBound) {
                musicService.playNext();
                songAdapter.setPlayingPosition(musicService.getCurrentSongIndex());
            }
        });

        btnPrev.setOnClickListener(v -> {
            if (isServiceBound) {
                musicService.playPrev();
                songAdapter.setPlayingPosition(musicService.getCurrentSongIndex());
            }
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    tvCurrentTime.setText(MusicUtils.formatDuration(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                progressHandler.removeCallbacks(progressRunnable);
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (isServiceBound) {
                    musicService.seekTo(seekBar.getProgress());
                }
                startProgressUpdates();
            }
        });

        btnGrantPermission.setOnClickListener(v -> requestAudioPermission());
    }

    private boolean hasAudioPermission() {
        String permission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestAudioPermission() {
        String permission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_CODE_AUDIO_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CODE_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                layoutPermission.setVisibility(android.view.View.GONE);
                loadSongsAndBindService();
            } else {
                Toast.makeText(this, "بدون اجازه دسترسی، آهنگ‌ها قابل نمایش نیستند", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showPermissionUI() {
        layoutPermission.setVisibility(android.view.View.VISIBLE);
        layoutNowPlaying.setVisibility(android.view.View.GONE);
    }

    private void loadSongsAndBindService() {
        layoutPermission.setVisibility(android.view.View.GONE);
        layoutNowPlaying.setVisibility(android.view.View.VISIBLE);

        songList.clear();
        songList.addAll(MusicUtils.getAllSongs(this));
        songAdapter.notifyDataSetChanged();

        if (songList.isEmpty()) {
            tvNoSongs.setVisibility(android.view.View.VISIBLE);
            recyclerSongs.setVisibility(android.view.View.GONE);
        } else {
            tvNoSongs.setVisibility(android.view.View.GONE);
            recyclerSongs.setVisibility(android.view.View.VISIBLE);
        }

        Intent serviceIntent = new Intent(this, MusicService.class);
        startService(serviceIntent);
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE);
    }

    private void startProgressUpdates() {
        progressRunnable = () -> {
            if (isServiceBound && musicService.isPlaying()) {
                int current = musicService.getCurrentPositionMs();
                int total = musicService.getDurationMs();
                seekBar.setMax(total);
                seekBar.setProgress(current);
                tvCurrentTime.setText(MusicUtils.formatDuration(current));
                tvTotalTime.setText(MusicUtils.formatDuration(total));
            }
            progressHandler.postDelayed(progressRunnable, 500);
        };
        progressHandler.post(progressRunnable);
    }

    @Override
    public void onSongChanged(int position) {
        if (position >= 0 && position < songList.size()) {
            Song song = songList.get(position);
            tvNowPlayingTitle.setText(song.getTitle());
            tvNowPlayingArtist.setText(song.getArtist());
            tvTotalTime.setText(MusicUtils.formatDuration(song.getDuration()));
            songAdapter.setPlayingPosition(position);
        }
    }

    @Override
    public void onPlaybackStateChanged(boolean isPlaying) {
        btnPlayPause.setImageResource(isPlaying
                ? android.R.drawable.ic_media_pause
                : android.R.drawable.ic_media_play);
    }

    @Override
    public void onProgress(int currentMs, int totalMs) {
        seekBar.setMax(totalMs);
        seekBar.setProgress(currentMs);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        progressHandler.removeCallbacks(progressRunnable);
        if (isServiceBound) {
            unbindService(serviceConnection);
            isServiceBound = false;
        }
    }
}
