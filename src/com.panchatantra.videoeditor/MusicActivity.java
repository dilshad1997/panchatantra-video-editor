package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import android.widget.Toast;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.util.ArrayList;
import java.util.List;

public class MusicActivity extends AppCompatActivity {

    private VideoView videoView;
    private SeekBar volumeSeekBar;
    private TextView tvSelectedMusic, tvVolume;
    private Button btnSelectMusic, btnApply, btnRemoveMusic;
    private ImageButton btnBack, btnPlayPause;
    private LinearLayout musicListContainer;
    
    private String videoPath;
    private String selectedMusicPath;
    private MediaPlayer musicPlayer;
    private boolean isPlaying = false;
    private int currentVolume = 50;
    
    // Sample music list
    private List<MusicItem> musicList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_music);
        
        initViews();
        getVideoPath();
        setupVideo();
        setupMusicList();
        setupSeekBar();
        setupClickListeners();
    }

    private void initViews() {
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
    }

    private void getVideoPath() {
        Intent intent = getIntent();
        videoPath = intent.getStringExtra(MainActivity.EXTRA_VIDEO_PATH);
        
        if (videoPath == null) {
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupVideo() {
        if (videoPath != null) {
            Uri videoUri = Uri.parse(videoPath);
            videoView.setVideoURI(videoUri);
            
            videoView.setOnPreparedListener(mp -> {
                // Video is ready
            });
            
            videoView.setOnCompletionListener(mp -> {
                isPlaying = false;
                btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
            });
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
        
        btnSelectMusic.setOnClickListener(v -> {
            // Open file picker for custom music selection
            Toast.makeText(this, "Open file picker for custom music", Toast.LENGTH_SHORT).show();
        });
        
        btnRemoveMusic.setOnClickListener(v -> removeMusic());
        
        btnApply.setOnClickListener(v -> applyMusic());
    }

    private void previewMusic(MusicItem music) {
        try {
            if (musicPlayer != null) {
                musicPlayer.release();
            }
            
            // In a real app, you would load the actual music file
            // For demo purposes, we'll just show a toast
            Toast.makeText(this, "Previewing: " + music.getName(), Toast.LENGTH_SHORT).show();
            
            // musicPlayer = MediaPlayer.create(this, Uri.parse(music.getPath()));
            // musicPlayer.start();
            
        } catch (Exception e) {
            Toast.makeText(this, "Error playing music", Toast.LENGTH_SHORT).show();
        }
    }

    private void selectMusic(MusicItem music) {
        selectedMusicPath = music.getPath();
        tvSelectedMusic.setText("Selected: " + music.getName());
        Toast.makeText(this, "Music selected: " + music.getName(), Toast.LENGTH_SHORT).show();
    }

    private void removeMusic() {
        selectedMusicPath = null;
        tvSelectedMusic.setText("No music selected");
        
        if (musicPlayer != null) {
            musicPlayer.release();
            musicPlayer = null;
        }
        
        Toast.makeText(this, "Music removed", Toast.LENGTH_SHORT).show();
    }

    private void togglePlayPause() {
        if (isPlaying) {
            videoView.pause();
            if (musicPlayer != null) {
                musicPlayer.pause();
            }
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        } else {
            videoView.start();
            if (musicPlayer != null) {
                musicPlayer.start();
            }
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
        isPlaying = !isPlaying;
    }

    private void applyMusic() {
        if (selectedMusicPath == null) {
            Toast.makeText(this, "Please select music first", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Here you would implement actual music mixing with video
        Toast.makeText(this, "Applying music with volume: " + currentVolume + "%", 
                      Toast.LENGTH_LONG).show();
        
        // Return the result to MainActivity
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, videoPath);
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

    // Music item class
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