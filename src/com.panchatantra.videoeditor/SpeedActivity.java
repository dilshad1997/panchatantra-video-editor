package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class SpeedActivity extends BaseEditActivity {

    private TextView tvSpeedValue, tvOriginalDuration, tvNewDuration;
    private SeekBar speedSeekBar;
    private LinearLayout presetContainer;
    private Button btnApply, btnReset;
    
    private float speedMultiplier = 1.0f;
    private int videoDuration = 60000; // Sample duration in milliseconds
    
    private float[] presetSpeeds = {0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f};
    private String[] presetLabels = {"0.25x", "0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x", "3x"};

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_speed;
    }

    @Override
    protected void initSpecificViews() {
        tvSpeedValue = findViewById(R.id.tvSpeedValue);
        tvOriginalDuration = findViewById(R.id.tvOriginalDuration);
        tvNewDuration = findViewById(R.id.tvNewDuration);
        speedSeekBar = findViewById(R.id.speedSeekBar);
        presetContainer = findViewById(R.id.presetContainer);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        
        setupSpeedSeekBar();
        setupPresetButtons();
        updateSpeedDisplay();
        updateDurationDisplay();
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> resetSpeed());
    }

    @Override
    protected void onVideoPrepared() {
        videoDuration = videoView.getDuration();
        updateDurationDisplay();
        applyRealTimePreview();
    }

    private void setupSpeedSeekBar() {
        speedSeekBar.setMin(25);
        speedSeekBar.setMax(300);
        speedSeekBar.setProgress(100);
        
        speedSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    speedMultiplier = progress / 100.0f;
                    updateSpeedDisplay();
                    updateDurationDisplay();
                    applyRealTimePreview();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void setupPresetButtons() {
        presetContainer.removeAllViews();
        
        LinearLayout currentRow = null;
        
        for (int i = 0; i < presetSpeeds.length; i++) {
            if (i % 4 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                presetContainer.addView(currentRow);
            }
            
            Button presetButton = createPresetButton(presetSpeeds[i], presetLabels[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, 80, 1.0f
            );
            params.setMargins(3, 3, 3, 3);
            presetButton.setLayoutParams(params);
            
            currentRow.addView(presetButton);
        }
    }

    private Button createPresetButton(float speed, String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(getResources().getColor(android.R.color.white));
        button.setTextSize(12);
        button.setBackgroundResource(R.drawable.edit_button_bg);
        
        button.setOnClickListener(v -> {
            speedMultiplier = speed;
            speedSeekBar.setProgress((int)(speed * 100));
            updateSpeedDisplay();
            updateDurationDisplay();
            applyRealTimePreview();
        });
        
        return button;
    }

    private void updateSpeedDisplay() {
        tvSpeedValue.setText(String.format("Speed: %.2fx", speedMultiplier));
        
        if (speedMultiplier < 1.0f) {
            tvSpeedValue.append(" (Slow Motion)");
        } else if (speedMultiplier > 1.0f) {
            tvSpeedValue.append(" (Fast Forward)");
        } else {
            tvSpeedValue.append(" (Normal)");
        }
    }

    private void updateDurationDisplay() {
        tvOriginalDuration.setText("Original: " + formatTime(videoDuration));
        int newDuration = (int)(videoDuration / speedMultiplier);
        tvNewDuration.setText("New Duration: " + formatTime(newDuration));
    }

    private String formatTime(int milliseconds) {
        int seconds = milliseconds / 1000;
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void resetSpeed() {
        speedMultiplier = 1.0f;
        speedSeekBar.setProgress(100);
        updateSpeedDisplay();
        updateDurationDisplay();
        applyRealTimePreview();
    }

    protected void applyRealTimePreview() {
        Toast.makeText(this, "Preview: Speed " + String.format("%.2fx", speedMultiplier), Toast.LENGTH_SHORT).show();
        // Actual implementation would adjust video playback speed using FFmpeg/OpenGL
    }

    @Override
    protected void applyChanges() {
        String outputPath = getExternalFilesDir(null) + "/speed_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = String.format(
            "-i %s -vf setpts=%f*PTS -af atempo=%f %s",
            videoPath, 1.0f / speedMultiplier, speedMultiplier, outputPath
        );

        // Placeholder for FFmpeg execution
        showToast("Applying speed: " + String.format("%.2fx", speedMultiplier));

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}