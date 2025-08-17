package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class TrimActivity extends BaseEditActivity {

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
    protected int getLayoutResId() {
        return R.layout.activity_trim;
    }

    @Override
    protected void initSpecificViews() {
        // Original initialization (retained for compatibility)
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

        setupSeekBars();
        initViews(); // Call original initViews to ensure no functionality is lost
    }

    @Override
    protected void onVideoPrepared() {
        videoDuration = videoView.getDuration();
        endTime = videoDuration;
        seekBarStart.setMax(videoDuration);
        seekBarEnd.setMax(videoDuration);
        seekBarEnd.setProgress(videoDuration);
        updateTimeLabels();
        // Auto-start video
        videoView.start();
        isPlaying = true;
        btnPlayPause.setImageResource(R.drawable.ic_pause);
    }

    private void initViews() {
        // Original method retained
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
        // Original method retained
        Intent intent = getIntent();
        videoPath = intent.getStringExtra(MainActivity.EXTRA_VIDEO_PATH);
        
        if (videoPath == null) {
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    protected void setupVideo() {
        // Original method retained with improvements
        if (videoPath != null) {
            Uri videoUri = Uri.parse(videoPath);
            videoView.setVideoURI(videoUri);
            videoView.setOnPreparedListener(mp -> {
                mp.setLooping(true); // Added for looping
                onVideoPrepared();
            });
        }
    }

    private void setupSeekBars() {
        // Original seek bar setup
        seekBarStart.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    startTime = progress;
                    updateTimeLabels();
                    videoView.seekTo(startTime);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        seekBarEnd.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    endTime = progress;
                    updateTimeLabels();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    private void setupClickListeners() {
        // Original click listeners
        btnBack.setOnClickListener(v -> onBackPressed());
        
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        
        btnReset.setOnClickListener(v -> resetTrim());
        
        btnApply.setOnClickListener(v -> applyTrim());
    }

    protected void togglePlayPause() {
        // Original method retained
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
        // Original method retained
        startTime = 0;
        endTime = videoDuration;
        
        seekBarStart.setProgress(startTime);
        seekBarEnd.setProgress(endTime);
        
        tvStartTime.setText("Start: " + formatTime(startTime));
        tvEndTime.setText("End: " + formatTime(endTime));
        
        videoView.seekTo(startTime);
    }

    private void applyTrim() {
        // Original method retained
        if (startTime >= endTime) {
            Toast.makeText(this, "Invalid trim range", Toast.LENGTH_SHORT).show();
            return;
        }
        
        Toast.makeText(this, "Trimming video from " + formatTime(startTime) + 
                      " to " + formatTime(endTime), Toast.LENGTH_LONG).show();
        
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, videoPath);
        resultIntent.putExtra("start_time", startTime);
        resultIntent.putExtra("end_time", endTime);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    @Override
    protected void applyChanges() {
        // Required by BaseEditActivity, delegates to original applyTrim
        applyTrim();
    }

    private String formatTime(int milliseconds) {
        // Original method retained
        int seconds = milliseconds / 1000;
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void updateTimeLabels() {
        // Added to centralize time label updates
        tvStartTime.setText("Start: " + formatTime(startTime));
        tvEndTime.setText("End: " + formatTime(endTime));
        tvDuration.setText("Duration: " + formatTime(endTime - startTime));
    }

    @Override
    protected void setupSpecificListeners() {
        // Delegate to original setupClickListeners and setupSeekBars
        setupClickListeners();
        setupSeekBars();
    }
}