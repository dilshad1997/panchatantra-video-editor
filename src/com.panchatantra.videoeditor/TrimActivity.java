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
        initViews();
    }

    @Override
    protected void onVideoPrepared() {
        videoDuration = videoView.getDuration();
        endTime = videoDuration;
        seekBarStart.setMax(videoDuration);
        seekBarEnd.setMax(videoDuration);
        seekBarEnd.setProgress(videoDuration);
        updateTimeLabels();
        applyRealTimePreview();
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

    protected void setupVideo() {
        if (videoPath != null) {
            Uri videoUri = Uri.parse(videoPath);
            videoView.setVideoURI(videoUri);
            videoView.setOnPreparedListener(mp -> {
                mp.setLooping(true);
                onVideoPrepared();
            });
        }
    }

    private void setupSeekBars() {
        seekBarStart.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    startTime = progress;
                    updateTimeLabels();
                    videoView.seekTo(startTime);
                    applyRealTimePreview();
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
                    applyRealTimePreview();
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
        btnBack.setOnClickListener(v -> onBackPressed());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnReset.setOnClickListener(v -> resetTrim());
        btnApply.setOnClickListener(v -> applyChanges());
    }

    protected void togglePlayPause() {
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
        applyRealTimePreview();
    }

    protected void applyRealTimePreview() {
        videoView.seekTo(startTime);
        Toast.makeText(this, "Preview: Trim from " + formatTime(startTime) + " to " + formatTime(endTime), Toast.LENGTH_SHORT).show();
        // Actual implementation would use FFmpeg or OpenGL for real-time preview
    }

    private void applyTrim() {
        if (startTime >= endTime) {
            Toast.makeText(this, "Invalid trim range", Toast.LENGTH_SHORT).show();
            return;
        }
        
        String outputPath = getExternalFilesDir(null) + "/trimmed_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = String.format(
            "-i %s -ss %d -to %d -c copy %s",
            videoPath, startTime / 1000, endTime / 1000, outputPath
        );
        
        // Placeholder for FFmpeg execution
        Toast.makeText(this, "Trimming video from " + formatTime(startTime) + 
                      " to " + formatTime(endTime), Toast.LENGTH_LONG).show();
        
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        resultIntent.putExtra("start_time", startTime);
        resultIntent.putExtra("end_time", endTime);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    @Override
    protected void applyChanges() {
        applyTrim();
    }

    private String formatTime(int milliseconds) {
        int seconds = milliseconds / 1000;
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void updateTimeLabels() {
        tvStartTime.setText("Start: " + formatTime(startTime));
        tvEndTime.setText("End: " + formatTime(endTime));
        tvDuration.setText("Duration: " + formatTime(endTime - startTime));
    }

    @Override
    protected void setupSpecificListeners() {
        setupClickListeners();
        setupSeekBars();
    }
}