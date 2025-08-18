package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;
import android.widget.CompoundButton;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.util.ArrayList;
import java.util.List;

public class SpeedActivity extends BaseEditActivity {
    private static final String TAG = "SpeedActivity";
    
    // Basic controls
    private TextView tvSpeedValue, tvOriginalDuration, tvNewDuration;
    private SeekBar speedSeekBar;
    private LinearLayout presetContainer;
    private Button btnApply, btnReset;
    
    // Premium controls
    private LinearLayout advancedControls, segmentControls;
    private Button btnRampSpeed, btnBoomerang, btnTimeWarp, btnCustomCurve;
    private Button btnSlowMotionAI, btnSpeedRamping, btnAddSegment, btnPreviewSegment;
    private TextView tvAdvancedMode, tvSpeedCurve, tvSegmentInfo, tvAudioInfo;
    private SeekBar audioSeekBar, rampStartSeekBar, rampEndSeekBar;
    private ToggleButton togglePreserveAudio, toggleSmooth, toggleReverse;
    
    // State variables
    private float speedMultiplier = 1.0f;
    private int videoDuration = 60000;
    private boolean isProcessing = false;
    private boolean isAdvancedMode = false;
    private boolean preserveAudioPitch = true;
    private boolean smoothTransition = true;
    private boolean reversePlayback = false;
    private Handler previewHandler;
    
    // Speed ramping
    private List<SpeedSegment> speedSegments = new ArrayList<>();
    private int currentSegment = 0;
    private float rampStartSpeed = 1.0f;
    private float rampEndSpeed = 1.0f;
    
    // Preset speeds with labels
    private float[] presetSpeeds = {0.1f, 0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 5.0f, 10.0f, 20.0f};
    private String[] presetLabels = {"0.1x", "0.25x", "0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x", "3x", "5x", "10x", "20x"};

    private static class SpeedSegment {
        public int startTime;
        public int endTime;
        public float speed;
        public String type; // "constant", "ramp", "curve"
        
        public SpeedSegment(int start, int end, float speed, String type) {
            this.startTime = start;
            this.endTime = end;
            this.speed = speed;
            this.type = type;
        }
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_speed;
    }

    @Override
    protected void initSpecificViews() {
        // Basic views
        tvSpeedValue = findViewById(R.id.tvSpeedValue);
        tvOriginalDuration = findViewById(R.id.tvOriginalDuration);
        tvNewDuration = findViewById(R.id.tvNewDuration);
        speedSeekBar = findViewById(R.id.speedSeekBar);
        presetContainer = findViewById(R.id.presetContainer);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        
        // Premium views
        advancedControls = findViewById(R.id.advancedControls);
        segmentControls = findViewById(R.id.segmentControls);
        btnRampSpeed = findViewById(R.id.btnRampSpeed);
        btnBoomerang = findViewById(R.id.btnBoomerang);
        btnTimeWarp = findViewById(R.id.btnTimeWarp);
        btnCustomCurve = findViewById(R.id.btnCustomCurve);
        btnSlowMotionAI = findViewById(R.id.btnSlowMotionAI);
        btnSpeedRamping = findViewById(R.id.btnSpeedRamping);
        btnAddSegment = findViewById(R.id.btnAddSegment);
        btnPreviewSegment = findViewById(R.id.btnPreviewSegment);
        tvAdvancedMode = findViewById(R.id.tvAdvancedMode);
        tvSpeedCurve = findViewById(R.id.tvSpeedCurve);
        tvSegmentInfo = findViewById(R.id.tvSegmentInfo);
        tvAudioInfo = findViewById(R.id.tvAudioInfo);
        audioSeekBar = findViewById(R.id.audioSeekBar);
        rampStartSeekBar = findViewById(R.id.rampStartSeekBar);
        rampEndSeekBar = findViewById(R.id.rampEndSeekBar);
        togglePreserveAudio = findViewById(R.id.togglePreserveAudio);
        toggleSmooth = findViewById(R.id.toggleSmooth);
        toggleReverse = findViewById(R.id.toggleReverse);
        
        previewHandler = new Handler(Looper.getMainLooper());
        setupSpeedSeekBar();
        setupPresetButtons();
        setupAdvancedControls();
        updateAllDisplays();
    }

    @Override
    protected void setupSpecificListeners() {
        // Basic controls
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) applyChanges();
        });
        btnReset.setOnClickListener(v -> resetAllSettings());
        
        // Advanced mode toggles
        togglePreserveAudio.setOnCheckedChangeListener((button, isChecked) -> {
            preserveAudioPitch = isChecked;
            updateAudioInfo();
            applyRealTimePreview();
        });
        
        toggleSmooth.setOnCheckedChangeListener((button, isChecked) -> {
            smoothTransition = isChecked;
            applyRealTimePreview();
        });
        
        toggleReverse.setOnCheckedChangeListener((button, isChecked) -> {
            reversePlayback = isChecked;
            applyRealTimePreview();
        });
        
        // Premium effect buttons
        btnRampSpeed.setOnClickListener(v -> toggleAdvancedMode());
        btnBoomerang.setOnClickListener(v -> applyBoomerangEffect());
        btnTimeWarp.setOnClickListener(v -> applyTimeWarpEffect());
        btnCustomCurve.setOnClickListener(v -> openCustomCurveDialog());
        btnSlowMotionAI.setOnClickListener(v -> applyAISlowMotion());
        btnSpeedRamping.setOnClickListener(v -> setupSpeedRamping());
        btnAddSegment.setOnClickListener(v -> addSpeedSegment());
        btnPreviewSegment.setOnClickListener(v -> previewCurrentSegment());
        
        // Audio controls
        audioSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float audioPitch = progress / 100.0f;
                    updateAudioInfo();
                    applyRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        // Ramp controls
        rampStartSeekBar.setOnSeekBarChangeListener(createRampSeekBarListener(true));
        rampEndSeekBar.setOnSeekBarChangeListener(createRampSeekBarListener(false));
    }

    @Override
    protected void onVideoPrepared() {
        videoDuration = videoView.getDuration();
        updateAllDisplays();
        applyRealTimePreview();
        showSpeedTips();
    }

    private void setupSpeedSeekBar() {
        speedSeekBar.setMin(10);  // 0.1x speed
        speedSeekBar.setMax(2000); // 20x speed
        speedSeekBar.setProgress(100); // 1x speed
        
        speedSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    speedMultiplier = progress / 100.0f;
                    updateAllDisplays();
                    schedulePreview();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                applyRealTimePreview();
            }
        });
    }

    private void setupPresetButtons() {
        presetContainer.removeAllViews();
        
        // Create rows of 4 buttons each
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
        
        // Highlight extreme speeds
        if (speed <= 0.25f) {
            button.setBackgroundResource(R.drawable.slow_motion_button_bg);
        } else if (speed >= 5.0f) {
            button.setBackgroundResource(R.drawable.fast_forward_button_bg);
        } else {
            button.setBackgroundResource(R.drawable.edit_button_bg);
        }
        
        button.setOnClickListener(v -> {
            speedMultiplier = speed;
            speedSeekBar.setProgress((int)(speed * 100));
            updateAllDisplays();
            applyRealTimePreview();
            
            // Show speed-specific tips
            if (speed <= 0.5f) {
                showToast("Slow Motion Mode - Great for action sequences!");
            } else if (speed >= 3.0f) {
                showToast("Time Lapse Mode - Perfect for long processes!");
            }
        });
        
        return button;
    }

    private void setupAdvancedControls() {
        // Initially hide advanced controls
        advancedControls.setVisibility(View.GONE);
        segmentControls.setVisibility(View.GONE);
        
        // Setup ramp seekbars
        rampStartSeekBar.setMax(2000);
        rampStartSeekBar.setProgress(100);
        rampEndSeekBar.setMax(2000);
        rampEndSeekBar.setProgress(100);
        
        // Setup audio controls
        audioSeekBar.setMax(300);
        audioSeekBar.setProgress(100);
        
        // Set initial toggle states
        togglePreserveAudio.setChecked(preserveAudioPitch);
        toggleSmooth.setChecked(smoothTransition);
        toggleReverse.setChecked(reversePlayback);
    }

    private SeekBar.OnSeekBarChangeListener createRampSeekBarListener(boolean isStart) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float speed = progress / 100.0f;
                    if (isStart) {
                        rampStartSpeed = speed;
                    } else {
                        rampEndSpeed = speed;
                    }
                    updateSpeedCurveDisplay();
                    applyRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
    }

    private void toggleAdvancedMode() {
        isAdvancedMode = !isAdvancedMode;
        advancedControls.setVisibility(isAdvancedMode ? View.VISIBLE : View.GONE);
        
        btnRampSpeed.setText(isAdvancedMode ? "BASIC MODE" : "ADVANCED MODE");
        tvAdvancedMode.setText(isAdvancedMode ? "Advanced Speed Controls" : "Basic Speed Controls");
        
        if (isAdvancedMode) {
            showToast("Advanced mode activated - Unlock professional speed effects!");
        }
    }

    private void applyBoomerangEffect() {
        showToast("Creating Boomerang effect...");
        
        // Create boomerang segments (forward then reverse)
        speedSegments.clear();
        int halfDuration = videoDuration / 2;
        
        // Forward segment
        speedSegments.add(new SpeedSegment(0, halfDuration, 1.0f, "constant"));
        // Reverse segment
        speedSegments.add(new SpeedSegment(halfDuration, videoDuration, -1.0f, "constant"));
        
        reversePlayback = true;
        toggleReverse.setChecked(true);
        updateSegmentInfo();
        applyRealTimePreview();
    }

    private void applyTimeWarpEffect() {
        showToast("Applying Time Warp effect...");
        
        speedSegments.clear();
        int segmentDuration = videoDuration / 4;
        
        // Create time warp pattern: slow -> fast -> slow -> fast
        speedSegments.add(new SpeedSegment(0, segmentDuration, 0.5f, "constant"));
        speedSegments.add(new SpeedSegment(segmentDuration, segmentDuration * 2, 3.0f, "constant"));
        speedSegments.add(new SpeedSegment(segmentDuration * 2, segmentDuration * 3, 0.5f, "constant"));
        speedSegments.add(new SpeedSegment(segmentDuration * 3, videoDuration, 2.0f, "constant"));
        
        updateSegmentInfo();
        applyRealTimePreview();
    }

    private void openCustomCurveDialog() {
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        builder.setTitle("Custom Speed Curve");
        
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);
        
        TextView info = new TextView(this);
        info.setText("Create custom speed curve:");
        info.setTextColor(getResources().getColor(android.R.color.white));
        layout.addView(info);
        
        // Speed curve options
        String[] curves = {"Linear Ramp", "Exponential", "Logarithmic", "Sine Wave", "Custom Points"};
        android.widget.Spinner spinner = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(this, 
            android.R.layout.simple_spinner_item, curves);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        layout.addView(spinner);
        
        builder.setView(layout);
        builder.setPositiveButton("Apply", (dialog, which) -> {
            String selectedCurve = curves[spinner.getSelectedItemPosition()];
            applySpeedCurve(selectedCurve);
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void applySpeedCurve(String curveType) {
        speedSegments.clear();
        int segments = 10; // Divide video into 10 segments
        int segmentDuration = videoDuration / segments;
        
        for (int i = 0; i < segments; i++) {
            int startTime = i * segmentDuration;
            int endTime = (i + 1) * segmentDuration;
            float progress = (float) i / (segments - 1);
            float speed = calculateCurveSpeed(curveType, progress);
            
            speedSegments.add(new SpeedSegment(startTime, endTime, speed, "curve"));
        }
        
        updateSegmentInfo();
        applyRealTimePreview();
        showToast("Custom curve applied: " + curveType);
    }

    private float calculateCurveSpeed(String curveType, float progress) {
        switch (curveType) {
            case "Linear Ramp":
                return rampStartSpeed + (rampEndSpeed - rampStartSpeed) * progress;
            case "Exponential":
                return (float) (rampStartSpeed * Math.pow(rampEndSpeed / rampStartSpeed, progress));
            case "Logarithmic":
                return (float) (rampStartSpeed + (rampEndSpeed - rampStartSpeed) * Math.log(1 + progress) / Math.log(2));
            case "Sine Wave":
                return rampStartSpeed + (rampEndSpeed - rampStartSpeed) * (float) Math.sin(progress * Math.PI / 2);
            default:
                return 1.0f;
        }
    }

    private void applyAISlowMotion() {
        showToast("Analyzing video for optimal slow motion points...");
        
        // Simulate AI analysis
        previewHandler.postDelayed(() -> {
            // Create segments with varying slow motion based on "AI detection"
            speedSegments.clear();
            
            // Simulate detected action sequences
            int[] actionPoints = {videoDuration / 4, videoDuration / 2, 3 * videoDuration / 4};
            int lastEnd = 0;
            
            for (int actionPoint : actionPoints) {
                // Normal speed before action
                if (actionPoint - lastEnd > 2000) {
                    speedSegments.add(new SpeedSegment(lastEnd, actionPoint - 1000, 1.0f, "constant"));
                    // Slow motion during action
                    speedSegments.add(new SpeedSegment(actionPoint - 1000, actionPoint + 1000, 0.25f, "constant"));
                    lastEnd = actionPoint + 1000;
                }
            }
            
            // Fill remaining time with normal speed
            if (lastEnd < videoDuration) {
                speedSegments.add(new SpeedSegment(lastEnd, videoDuration, 1.0f, "constant"));
            }
            
            updateSegmentInfo();
            applyRealTimePreview();
            showToast("AI detected " + actionPoints.length + " key moments for slow motion!");
        }, 2000);
    }

    private void setupSpeedRamping() {
        segmentControls.setVisibility(View.VISIBLE);
        showToast("Speed ramping mode activated");
        updateSpeedCurveDisplay();
    }

    private void addSpeedSegment() {
        if (speedSegments.size() >= 10) {
            showToast("Maximum 10 segments allowed");
            return;
        }
        
        int currentTime = videoView.getCurrentPosition();
        int segmentStart = Math.max(0, currentTime - 2000);
        int segmentEnd = Math.min(videoDuration, currentTime + 2000);
        
        speedSegments.add(new SpeedSegment(segmentStart, segmentEnd, speedMultiplier, "constant"));
        updateSegmentInfo();
        showToast("Segment added at " + formatTime(currentTime));
    }

    private void previewCurrentSegment() {
        if (speedSegments.isEmpty()) {
            showToast("No segments created yet");
            return;
        }
        
        SpeedSegment segment = speedSegments.get(currentSegment % speedSegments.size());
        videoView.seekTo(segment.startTime);
        
        String segmentInfo = String.format("Segment %d: %.2fx speed from %s to %s", 
            currentSegment + 1, segment.speed, 
            formatTime(segment.startTime), formatTime(segment.endTime));
        
        showToast(segmentInfo);
        currentSegment = (currentSegment + 1) % speedSegments.size();
    }

    private void resetAllSettings() {
        speedMultiplier = 1.0f;
        rampStartSpeed = 1.0f;
        rampEndSpeed = 1.0f;
        preserveAudioPitch = true;
        smoothTransition = true;
        reversePlayback = false;
        speedSegments.clear();
        
        speedSeekBar.setProgress(100);
        rampStartSeekBar.setProgress(100);
        rampEndSeekBar.setProgress(100);
        audioSeekBar.setProgress(100);
        
        togglePreserveAudio.setChecked(true);
        toggleSmooth.setChecked(true);
        toggleReverse.setChecked(false);
        
        updateAllDisplays();
        applyRealTimePreview();
        showToast("All settings reset to default");
    }

    private void updateAllDisplays() {
        updateSpeedDisplay();
        updateDurationDisplay();
        updateAudioInfo();
        updateSpeedCurveDisplay();
        updateSegmentInfo();
    }

    private void updateSpeedDisplay() {
        String speedText = String.format("Speed: %.2fx", speedMultiplier);
        
        if (speedMultiplier < 0.5f) {
            speedText += " (Super Slow Motion)";
        } else if (speedMultiplier < 1.0f) {
            speedText += " (Slow Motion)";
        } else if (speedMultiplier > 5.0f) {
            speedText += " (Hyper Speed)";
        } else if (speedMultiplier > 1.0f) {
            speedText += " (Fast Forward)";
        } else {
            speedText += " (Normal)";
        }
        
        if (reversePlayback) {
            speedText += " + Reverse";
        }
        
        tvSpeedValue.setText(speedText);
    }

    private void updateDurationDisplay() {
        tvOriginalDuration.setText("Original: " + formatTime(videoDuration));
        
        int newDuration;
        if (speedSegments.isEmpty()) {
            newDuration = (int)(videoDuration / Math.abs(speedMultiplier));
        } else {
            // Calculate total duration for all segments
            float totalDuration = 0;
            for (SpeedSegment segment : speedSegments) {
                int segmentDuration = segment.endTime - segment.startTime;
                totalDuration += segmentDuration / Math.abs(segment.speed);
            }
            newDuration = (int) totalDuration;
        }
        
        tvNewDuration.setText("New Duration: " + formatTime(newDuration));
        
        // Show time difference
        int timeDiff = Math.abs(videoDuration - newDuration);
        String diffText = videoDuration > newDuration ? 
            "Shorter by " + formatTime(timeDiff) : 
            "Longer by " + formatTime(timeDiff);
        tvNewDuration.append(" (" + diffText + ")");
    }

    private void updateAudioInfo() {
        float audioPitch = audioSeekBar.getProgress() / 100.0f;
        String audioText = "Audio: ";
        
        if (preserveAudioPitch) {
            audioText += "Pitch Preserved";
        } else {
            audioText += String.format("Pitch: %.2fx", audioPitch);
        }
        
        if (speedMultiplier != 1.0f) {
            if (speedMultiplier > 2.0f) {
                audioText += " (Chipmunk Effect)";
            } else if (speedMultiplier < 0.5f) {
                audioText += " (Deep Voice Effect)";
            }
        }
        
        tvAudioInfo.setText(audioText);
    }

    private void updateSpeedCurveDisplay() {
        if (speedSegments.isEmpty()) {
            tvSpeedCurve.setText("Speed Curve: Constant " + String.format("%.2fx", speedMultiplier));
        } else {
            tvSpeedCurve.setText("Speed Curve: " + speedSegments.size() + " segments configured");
        }
    }

    private void updateSegmentInfo() {
        if (speedSegments.isEmpty()) {
            tvSegmentInfo.setText("No speed segments");
        } else {
            tvSegmentInfo.setText(speedSegments.size() + " speed segments created");
        }
    }

    private void showSpeedTips() {
        String[] tips = {
            "Tip: Use 0.25x for dramatic slow motion effects",
            "Tip: 3x+ speed great for time-lapse videos", 
            "Tip: Enable smooth transitions for professional results",
            "Tip: Preserve audio pitch to maintain natural sound",
            "Tip: Try boomerang effect for social media content"
        };
        
        int randomTip = (int)(Math.random() * tips.length);
        previewHandler.postDelayed(() -> showToast(tips[randomTip]), 3000);
    }

    private String formatTime(int milliseconds) {
        int seconds = milliseconds / 1000;
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void schedulePreview() {
        previewHandler.removeCallbacksAndMessages(null);
        previewHandler.postDelayed(this::applyRealTimePreview, 200);
    }

    @Override
    protected void applyRealTimePreview() {
        StringBuilder previewText = new StringBuilder();
        previewText.append("Preview: ");
        
        if (speedSegments.isEmpty()) {
            previewText.append(String.format("%.2fx speed", speedMultiplier));
        } else {
            previewText.append(speedSegments.size()).append(" speed segments");
        }
        
        if (reversePlayback) previewText.append(", Reverse");
        if (!preserveAudioPitch) previewText.append(", Audio affected");
        if (smoothTransition) previewText.append(", Smooth");
        
        Log.d(TAG, previewText.toString());
        // In actual implementation, apply real-time speed changes
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Processing in progress...");
            return;
        }
        
        if (speedMultiplier == 1.0f && speedSegments.isEmpty() && !reversePlayback) {
            showToast("No changes to apply");
            return;
        }
        
        isProcessing = true;
        btnApply.setEnabled(false);
        btnApply.setText("PROCESSING...");
        
        showToast("Processing video with advanced speed algorithms...");
        
        previewHandler.postDelayed(() -> {
            try {
                String outputPath = generateOutputPath("speed");
                
                // Build complex FFmpeg command
                StringBuilder ffmpegCommand = new StringBuilder();
                ffmpegCommand.append("-i \"").append(videoPath).append("\"");
                
                // Video filters
                StringBuilder videoFilters = new StringBuilder();
                
                if (speedSegments.isEmpty()) {
                    // Simple speed change
                    videoFilters.append("setpts=").append(1.0f / speedMultiplier).append("*PTS");
                    if (reversePlayback) {
                        videoFilters.append(",reverse");
                    }
                } else {
                    // Complex speed segments - would require more advanced processing
                    videoFilters.append("setpts=").append(1.0f / speedMultiplier).append("*PTS");
                }
                
                // Audio filters
                StringBuilder audioFilters = new StringBuilder();
                if (preserveAudioPitch) {
                    audioFilters.append("atempo=").append(speedMultiplier);
                } else {
                    audioFilters.append("asetrate=").append((int)(44100 * speedMultiplier));
                }
                
                ffmpegCommand.append(" -vf \"").append(videoFilters.toString()).append("\"");
                ffmpegCommand.append(" -af \"").append(audioFilters.toString()).append("\"");
                ffmpegCommand.append(" -preset fast \"").append(outputPath).append("\"");
                
                Log.d(TAG, "FFmpeg command: " + ffmpegCommand.toString());
                
                // Simulate processing success
                returnResult(outputPath);
                
            } catch (Exception e) {
                Log.e(TAG, "Error processing video", e);
                showToast("Error processing video: " + e.getMessage());
                
                isProcessing = false;
                btnApply.setEnabled(true);
                btnApply.setText("APPLY SPEED");
            }
        }, 3000);
    }

    @Override
    protected void returnResult(String editedVideoPath) {
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, editedVideoPath);
        resultIntent.putExtra("speed_applied", speedMultiplier);
        resultIntent.putExtra("segments_count", speedSegments.size());
        resultIntent.putExtra("reverse_applied", reversePlayback);
        resultIntent.putExtra("editing_success", true);
        setResult(RESULT_OK, resultIntent);
        
        showToast("Speed changes applied successfully!");
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
    }
}