package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class TrimActivity extends BaseEditActivity {

    private SeekBar seekBarStart, seekBarEnd;
    private TextView tvStartTime, tvEndTime, tvDuration;
    private Button btnApply, btnReset;
    private int videoDuration = 0;
    private int startTime = 0;
    private int endTime = 0;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_trim;
    }

    @Override
    protected void initSpecificViews() {
        seekBarStart = findViewById(R.id.seekBarStart);
        seekBarEnd = findViewById(R.id.seekBarEnd);
        tvStartTime = findViewById(R.id.tvStartTime);
        tvEndTime = findViewById(R.id.tvEndTime);
        tvDuration = findViewById(R.id.tvDuration);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);

        setupSeekBars();
    }

    @Override
    protected void onVideoPrepared() {
        videoDuration = videoView.getDuration();
        endTime = videoDuration;
        seekBarStart.setMax(videoDuration);
        seekBarEnd.setMax(videoDuration);
        seekBarEnd.setProgress(videoDuration);
        updateTimeLabels();
    }

    @Override
    protected void setupSpecificListeners() {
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

        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> resetTrim());
    }

    private void setupSeekBars() {
        // Set max values after video is prepared
        if (videoDuration > 0) {
            seekBarStart.setMax(videoDuration);
            seekBarEnd.setMax(videoDuration);
            seekBarEnd.setProgress(videoDuration);
        }
        updateTimeLabels();
    }

    private void updateTimeLabels() {
        tvStartTime.setText("Start: " + formatTime(startTime));
        tvEndTime.setText("End: " + formatTime(endTime));
        tvDuration.setText("Duration: " + formatTime(endTime - startTime));
    }

    private void resetTrim() {
        startTime = 0;
        endTime = videoDuration;
        seekBarStart.setProgress(0);
        seekBarEnd.setProgress(videoDuration);
        updateTimeLabels();
        videoView.seekTo(0);
    }

    @Override
    protected void applyChanges() {
        if (startTime >= endTime) {
            showToast("Invalid trim range");
            return;
        }

        showToast("Trimming video from " + formatTime(startTime) + " to " + formatTime(endTime));

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, videoPath);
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