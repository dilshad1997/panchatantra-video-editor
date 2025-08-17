// EnhanceActivity.java
package com.panchatantra.videoeditor.fragments;

import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import com.panchatantra.videoeditor.R;

public class EnhanceActivity extends BaseEditActivity {
    private VideoView videoView;
    private ImageButton btnBack, btnPlayPause;
    private SeekBar brightnessSeekBar, contrastSeekBar, saturationSeekBar;
    private TextView tvBrightness, tvContrast, tvSaturation;
    private Button btnApply, btnReset;
    private int brightness = 50, contrast = 50, saturation = 50;

    @Override
    protected int getLayoutResId() { 
        return R.layout.activity_enhance; 
    }

    @Override
    protected void initSpecificViews() {
        // Video player components
        videoView = findViewById(R.id.videoView);
        btnBack = findViewById(R.id.btnBack);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        
        // Enhancement controls
        brightnessSeekBar = findViewById(R.id.brightnessSeekBar);
        contrastSeekBar = findViewById(R.id.contrastSeekBar);
        saturationSeekBar = findViewById(R.id.saturationSeekBar);
        tvBrightness = findViewById(R.id.tvBrightness);
        tvContrast = findViewById(R.id.tvContrast);
        tvSaturation = findViewById(R.id.tvSaturation);
        
        // Action buttons
        btnApply = findViewById(R.id.btnApply); // This needs to be added to XML
        btnReset = findViewById(R.id.btnReset);
        
        setupSeekBars();
        setupVideoPlayer();
    }

    @Override
    protected void setupSpecificListeners() {
        // Back button
        btnBack.setOnClickListener(v -> finish());
        
        // Play/Pause button
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        
        // Enhancement controls
        brightnessSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    brightness = progress;
                    updateLabels();
                    applyRealTimeFilter();
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        contrastSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    contrast = progress;
                    updateLabels();
                    applyRealTimeFilter();
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        saturationSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    saturation = progress;
                    updateLabels();
                    applyRealTimeFilter();
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        // Action buttons
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> resetValues());
    }

    // Helper method to get video path from intent or BaseEditActivity
    private String getVideoPath() {
        // Try to get from BaseEditActivity first
        try {
            // If BaseEditActivity has getVideoPath method
            java.lang.reflect.Method method = this.getClass().getSuperclass().getDeclaredMethod("getVideoPath");
            return (String) method.invoke(this);
        } catch (Exception e) {
            // Fall back to intent data
        }
        
        // Fallback: get from intent
        android.content.Intent intent = getIntent();
        if (intent != null) {
            if (intent.hasExtra("video_path")) {
                return intent.getStringExtra("video_path");
            } else if (intent.getData() != null) {
                return intent.getData().toString();
            }
        }
        return null;
    }
    
    // Helper methods that might be missing from BaseEditActivity
    @Override
    protected void showToast(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
    }
    
    @Override
    protected void returnResult() {
        // Set result and finish activity
        setResult(RESULT_OK);
        finish();
    }

    private void setupSeekBars() {
        // Set max values for seek bars
        brightnessSeekBar.setMax(100);
        contrastSeekBar.setMax(100);
        saturationSeekBar.setMax(100);
        
        // Set current progress
        brightnessSeekBar.setProgress(brightness);
        contrastSeekBar.setProgress(contrast);
        saturationSeekBar.setProgress(saturation);
        
        updateLabels();
    }

    private void setupVideoPlayer() {
        // Initialize video player with the video URI
        if (getVideoPath() != null) {
            android.net.Uri videoUri = android.net.Uri.parse(getVideoPath());
            videoView.setVideoURI(videoUri);
            videoView.setOnPreparedListener(mediaPlayer -> {
                mediaPlayer.setLooping(true);
                // Auto-start video preview
                videoView.start();
                updatePlayPauseButton(true);
            });
            
            videoView.setOnCompletionListener(mediaPlayer -> {
                updatePlayPauseButton(false);
            });
        }
    }

    @Override
    protected void togglePlayPause() {
        if (videoView.isPlaying()) {
            videoView.pause();
            updatePlayPauseButton(false);
        } else {
            videoView.start();
            updatePlayPauseButton(true);
        }
    }

    private void updatePlayPauseButton(boolean isPlaying) {
        if (isPlaying) {
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        } else {
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        }
    }

    private void updateLabels() {
        tvBrightness.setText("Brightness: " + brightness + "%");
        tvContrast.setText("Contrast: " + contrast + "%");
        tvSaturation.setText("Saturation: " + saturation + "%");
    }

    private void applyRealTimeFilter() {
        // Apply real-time video enhancement preview
        // This would typically involve applying ColorMatrix filters
        // Implementation depends on your video processing library
        
        // Example using ColorMatrix (pseudo-code):
        /*
        ColorMatrix colorMatrix = new ColorMatrix();
        float brightnessValue = (brightness - 50) / 50f * 0.5f; // Convert to -0.5 to 0.5 range
        float contrastValue = contrast / 50f; // Convert to 0 to 2 range
        float saturationValue = saturation / 50f; // Convert to 0 to 2 range
        
        colorMatrix.setSaturation(saturationValue);
        colorMatrix.setContrast(contrastValue);
        colorMatrix.setBrightness(brightnessValue);
        
        // Apply to video view
        applyColorMatrixToVideoView(colorMatrix);
        */
    }

    private void resetValues() {
        brightness = 50;
        contrast = 50;
        saturation = 50;
        
        setupSeekBars();
        applyRealTimeFilter();
        
        showToast("Values reset to default");
    }

    @Override
    protected void applyChanges() {
        // Create enhancement parameters
        Bundle enhancementParams = new Bundle();
        enhancementParams.putInt("brightness", brightness);
        enhancementParams.putInt("contrast", contrast);
        enhancementParams.putInt("saturation", saturation);
        
        showToast("Enhancing video with custom settings");
        
        // Start enhancement process
        processVideoWithEnhancements(enhancementParams);
        
        returnResult();
    }
    
    private void processVideoWithEnhancements(Bundle params) {
        // Implementation for actual video enhancement processing
        // This would typically involve:
        // 1. Creating FFmpeg command with color correction filters
        // 2. Processing the video file
        // 3. Saving the enhanced video
        
        /*
        String ffmpegCommand = String.format(
            "-i %s -vf eq=brightness=%f:contrast=%f:saturation=%f %s",
            getInputVideoPath(),
            (params.getInt("brightness") - 50) / 100f,
            params.getInt("contrast") / 50f,
            params.getInt("saturation") / 50f,
            getOutputVideoPath()
        );
        
        executeFFmpegCommand(ffmpegCommand);
        */
    }
    
    @Override
    protected void onPause() {
        super.onPause();
        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        // Video will be resumed when user taps play button
    }
}