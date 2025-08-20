package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.util.ArrayList;
import java.util.List;

public class MusicActivity extends BaseEditActivity {

    private VideoView videoView;
    private SeekBar volumeSeekBar;
    private TextView tvSelectedMusic, tvVolume;
    private Button btnSelectMusic, btnApply, btnRemoveMusic;
    private ImageButton btnBack, btnPlayPause;
    private LinearLayout musicListContainer;
    
    private String selectedMusicPath;
    private MediaPlayer musicPlayer;
    private boolean isPlaying = false;
    private int currentVolume = 50;
    
    private List<MusicItem> musicList;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_music;
    }

    @Override
    protected void initSpecificViews() {
        videoView = findViewById(R.id.videoView);
        volumeSeekBar = findViewById(R.id.volumeSeekBar);
        tvSelectedMusic = findViewById(R.id.tvSelectedMusic);
        tvVolume = findViewById(R.id.tvVolume);
        btnSelectMusic = findViewById(R.id.btnSelectMusic);
        btnApply = findViewById(R.id.btnApply);
        btnRemoveMusic = findViewById(R.id.btnRemoveMusic);
        btnBack = findViewById(R.id.btnBack);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        musicListContainer = findViewById(R.id.musicListContainer);
        
        setupMusicList();
        setupSeekBar();
    }

    @Override
    protected void setupSpecificListeners() {
        setupClickListeners();
    }

    private void getVideoPath() {
        // No @Override needed as it's already implemented in BaseEditActivity
        Intent intent = getIntent();
        videoPath = intent.getStringExtra(MainActivity.EXTRA_VIDEO_PATH);
        
        if (videoPath == null) {
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupMusicList() {
        musicList = new ArrayList<>();
        musicList.add(new MusicItem("Upbeat Pop", "upbeat_pop.mp3", "2:30"));
        musicList.add(new MusicItem("Chill Vibes", "chill_vibes.mp3", "3:15"));
        musicList.add(new MusicItem("Electronic Beat", "electronic_beat.mp3", "2:45"));
        musicList.add(new MusicItem("Acoustic Guitar", "acoustic_guitar.mp3", "3:00"));
        musicList.add(new MusicItem("Hip Hop Beat", "hip_hop_beat.mp3", "2:20"));
        
        populateMusicList();
    }

    private void populateMusicList() {
        musicListContainer.removeAllViews();
        
        for (MusicItem music : musicList) {
            View musicItemView = getLayoutInflater().inflate(R.layout.item_music, null);
            
            TextView tvMusicName = musicItemView.findViewById(R.id.tvMusicName);
            TextView tvMusicDuration = musicItemView.findViewById(R.id.tvMusicDuration);
            Button btnPreview = musicItemView.findViewById(R.id.btnPreview);
            Button btnSelect = musicItemView.findViewById(R.id.btnSelect);
            
            tvMusicName.setText(music.getName());
            tvMusicDuration.setText(music.getDuration());
            
            btnPreview.setOnClickListener(v -> previewMusic(music));
            btnSelect.setOnClickListener(v -> selectMusic(music));
            
            musicListContainer.addView(musicItemView);
        }
    }

    private void setupSeekBar() {
        volumeSeekBar.setMax(100);
        volumeSeekBar.setProgress(currentVolume);
        tvVolume.setText("Volume: " + currentVolume + "%");
        
        volumeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    currentVolume = progress;
                    tvVolume.setText("Volume: " + currentVolume + "%");
                    if (musicPlayer != null) {
                        float volume = currentVolume / 100.0f;
                        musicPlayer.setVolume(volume, volume);
                    }
                    applyRealTimePreview();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> onBackPressed());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnSelectMusic.setOnClickListener(v -> selectCustomMusic());
        btnRemoveMusic.setOnClickListener(v -> removeMusic());
        btnApply.setOnClickListener(v -> applyChanges());
    }

    private void previewMusic(MusicItem music) {
        try {
            if (musicPlayer != null) {
                musicPlayer.release();
            }
            // Placeholder: Actual music file path needed
            Toast.makeText(this, "Previewing: " + music.getName() + " with volume: " + currentVolume + "%", Toast.LENGTH_SHORT).show();
            applyRealTimePreview();
        } catch (Exception e) {
            Toast.makeText(this, "Error playing music: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void selectMusic(MusicItem music) {
        selectedMusicPath = music.getPath();
        tvSelectedMusic.setText("Selected: " + music.getName());
        applyRealTimePreview();
    }

    private void selectCustomMusic() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("audio/*");
        startActivityForResult(intent, 200);
    }

    @Override
protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    
    if (requestCode == REQUEST_ROTATE && data != null) {
        String editedVideoPath = data.getStringExtra(EXTRA_VIDEO_PATH);
        
        if (resultCode == RESULT_OK && editedVideoPath != null) {
            // Update current video path
            currentVideoPath = editedVideoPath;
            
            // Update UI
            runOnUiThread(() -> {
                setupVideoPlayer(editedVideoPath);
                Toast.makeText(this, "Video rotated successfully!", Toast.LENGTH_SHORT).show();
            });
            
            Log.d(TAG, "Received rotated video: " + editedVideoPath);
        } else {
            Log.d(TAG, "Rotation cancelled or failed");
        }
    }
}


    private void removeMusic() {
        selectedMusicPath = null;
        tvSelectedMusic.setText("No music selected");
        if (musicPlayer != null) {
            musicPlayer.release();
            musicPlayer = null;
        }
        applyRealTimePreview();
    }

    protected void applyRealTimePreview() {
        String status = selectedMusicPath == null ? "No music" : "Selected music";
        Toast.makeText(this, "Preview: " + status + ", Volume: " + currentVolume + "%", Toast.LENGTH_SHORT).show();
        // Actual implementation would mix audio with video for preview using FFmpeg/OpenGL
    }

    @Override
    protected void applyChanges() {
        if (selectedMusicPath == null) {
            showToast("Please select music first");
            return;
        }
        
        String outputPath = getExternalFilesDir(null) + "/music_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = String.format(
            "-i %s -i %s -filter_complex [1:a]volume=%f[a];[0:a][a]amix=inputs=2:duration=first -c:v copy %s",
            videoPath, selectedMusicPath, currentVolume / 100.0f, outputPath
        );

        // Placeholder for FFmpeg execution
        showToast("Adding music with volume: " + currentVolume + "%");

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        resultIntent.putExtra("music_path", selectedMusicPath);
        resultIntent.putExtra("music_volume", currentVolume);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (musicPlayer != null) {
            musicPlayer.release();
        }
    }

    private static class MusicItem {
        private String name;
        private String path;
        private String duration;

        public MusicItem(String name, String path, String duration) {
            this.name = name;
            this.path = path;
            this.duration = duration;
        }

        public String getName() { return name; }
        public String getPath() { return path; }
        public String getDuration() { return duration; }
    }
}