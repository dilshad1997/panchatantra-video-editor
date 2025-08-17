package com.panchatantra.videoeditor.fragments;

import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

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
        super.onVideoPrepared();
        videoDuration = videoView.getDuration();
        updateDurationDisplay();
    }

    private void setupSpeedSeekBar() {
        // SeekBar range: 25 to 300 (representing 0.25x to 3.0x)
        speedSeekBar.setMin(25);
        speedSeekBar.setMax(300);
        speedSeekBar.setProgress(100); // 1.0x speed
        
        speedSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    speedMultiplier = progress / 100.0f;
                    updateSpeedDisplay();
                    updateDurationDisplay();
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
    }

    @Override
    protected void applyChanges() {
        if (speedMultiplier == 1.0f) {
            showToast("No speed change applied");
        } else {
            showToast(String.format("Applying %.2fx speed to video", speedMultiplier));
        }
        returnResult();
    }
}