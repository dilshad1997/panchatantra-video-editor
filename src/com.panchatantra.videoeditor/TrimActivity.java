package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class TrimActivity extends AppCompatActivity {

    private VideoView videoView;
    private SeekBar seekBarStart, seekBarEnd;
    private TextView tvStartTime, tvEndTime, tvDuration;
    private Button btnApply, btnReset;
    private ImageButton btnBack, btnPlayPause;
    
    private String videoPath;
    private int videoDuration = 0;
    private int startTime = 0;
    private int endTime = 0;
    private boolean isPlaying = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trim);
        
        initViews();
        getVideoPath();
        setupVideo();
        setupSeekBars();
        setupClickListeners();
    }

    private void initViews() {
        videoView = findViewById(R.id.videoView);
        seekBarStart = findViewById(R.id.seekBarStart);
        seekBarEnd = findViewById(R.id.seekBarEnd);
        tvStartTime = findViewById(R.id.tvStartTime);
        tvEndTime = findViewById(R.id.tvEndTime);
        tvDuration = findViewById(R.id.tvDuration);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnBack = findViewById(R.id.btnBack);
        btnPlayPause = findViewById(R.id.btnPlayPause);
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
                videoDuration = videoView.getDuration();
                endTime = videoDuration;
                
                tvDuration.setText("Duration: " + formatTime(videoDuration));
                tvStartTime.setText("Start: " + formatTime(startTime));
                tvEndTime.setText("End: " + formatTime(endTime));
                
                seekBarStart.setMax(videoDuration);
                seekBarEnd.setMax(videoDuration);
                seekBarEnd.setProgress(videoDuration);
            });
            
            videoView.setOnCompletionListener(mp -> {
                isPlaying = false;
                btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
            });
        }
    }

    private void setupSeekBars() {
        seekBarStart.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    startTime = progress;
                    if (startTime >= endTime) {
                        startTime = Math.max(0, endTime - 1000);
                        seekBarStart.setProgress(startTime);
                    }
                    tvStartTime.setText("Start: " + formatTime(startTime));
                    videoView.seekTo(startTime);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekBarEnd.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    endTime = progress;
                    if (endTime <= startTime) {
                        endTime = Math.min(videoDuration, startTime + 1000);
                        seekBarEnd.setProgress(endTime);
                    }
                    tvEndTime.setText("End: " + formatTime(endTime));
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
        
        btnReset.setOnClickListener(v -> resetTrim());
        
        btnApply.setOnClickListener(v -> applyTrim());
    }

    private void togglePlayPause() {
        if (isPlaying) {
            videoView.pause();
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        } else {
            videoView.start();
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
        isPlaying = !isPlaying;
    }

    private void resetTrim() {
        startTime = 0;
        endTime = videoDuration;
        
        seekBarStart.setProgress(startTime);
        seekBarEnd.setProgress(endTime);
        
        tvStartTime.setText("Start: " + formatTime(startTime));
        tvEndTime.setText("End: " + formatTime(endTime));
        
        videoView.seekTo(startTime);
    }

    private void applyTrim() {
        if (startTime >= endTime) {
            Toast.makeText(this, "Invalid trim range", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Here you would implement actual video trimming
        // For now, we'll simulate the process
        Toast.makeText(this, "Trimming video from " + formatTime(startTime) + 
                      " to " + formatTime(endTime), Toast.LENGTH_LONG).show();
        
        // Return the result to MainActivity
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, videoPath); // In real implementation, this would be the trimmed video path
        resultIntent.putExtra("start_time", startTime);
        resultIntent.putExtra("end_time", endTime);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    private String formatTime(int milliseconds) {
        int seconds = milliseconds / 1000;
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}