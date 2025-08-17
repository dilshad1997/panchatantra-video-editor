package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import android.media.MediaPlayer;

import com.panchatantra.videoeditor.MainActivity;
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
        videoView = findViewById(R.id.videoView);
        btnBack = findViewById(R.id.btnBack);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        brightnessSeekBar = findViewById(R.id.brightnessSeekBar);
        contrastSeekBar = findViewById(R.id.contrastSeekBar);
        saturationSeekBar = findViewById(R.id.saturationSeekBar);
        tvBrightness = findViewById(R.id.tvBrightness);
        tvContrast = findViewById(R.id.tvContrast);
        tvSaturation = findViewById(R.id.tvSaturation);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        
        setupSeekBars();
        setupVideoPlayer();
    }

    @Override
    protected void setupSpecificListeners() {
        btnBack.setOnClickListener(v -> finish());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        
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
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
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
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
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
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> resetValues());
    }

    private void setupSeekBars() {
        brightnessSeekBar.setMax(100);
        contrastSeekBar.setMax(100);
        saturationSeekBar.setMax(100);
        brightnessSeekBar.setProgress(brightness);
        contrastSeekBar.setProgress(contrast);
        saturationSeekBar.setProgress(saturation);
        updateLabels();
    }

    private void setupVideoPlayer() {
        videoView.setOnPreparedListener(mp -> {
            mp.setLooping(true);
            videoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            onVideoPrepared();
        });
    }

    private void updateLabels() {
        tvBrightness.setText("Brightness: " + brightness + "%");
        tvContrast.setText("Contrast: " + contrast + "%");
        tvSaturation.setText("Saturation: " + saturation + "%");
    }

    private void applyRealTimeFilter() {
        Toast.makeText(this, "Preview: Brightness=" + brightness + ", Contrast=" + contrast + ", Saturation=" + saturation, Toast.LENGTH_SHORT).show();
        // Actual implementation would use OpenGL or FFmpeg for real-time preview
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
        Bundle enhancementParams = new Bundle();
        enhancementParams.putInt("brightness", brightness);
        enhancementParams.putInt("contrast", contrast);
        enhancementParams.putInt("saturation", saturation);

        String outputPath = getExternalFilesDir(null) + "/enhanced_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = String.format(
            "-i %s -vf eq=brightness=%f:contrast=%f:saturation=%f %s",
            videoPath,
            (brightness - 50) / 100f,
            contrast / 50f,
            saturation / 50f,
            outputPath
        );

        // Placeholder for FFmpeg execution
        showToast("Enhancing video with custom settings");

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    private void processVideoWithEnhancements(Bundle params) {
        String outputPath = getExternalFilesDir(null) + "/enhanced_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = String.format(
            "-i %s -vf eq=brightness=%f:contrast=%f:saturation=%f %s",
            videoPath,
            (params.getInt("brightness") - 50) / 100f,
            params.getInt("contrast") / 50f,
            params.getInt("saturation") / 50f,
            outputPath
        );
        // Execute FFmpeg command (placeholder)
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
    }
}