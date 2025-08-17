package com.panchatantra.videoeditor.fragments;

import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;

import com.panchatantra.videoeditor.R;

public class EnhanceActivity extends BaseEditActivity {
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
        brightnessSeekBar = findViewById(R.id.brightnessSeekBar);
        contrastSeekBar = findViewById(R.id.contrastSeekBar);
        saturationSeekBar = findViewById(R.id.saturationSeekBar);
        tvBrightness = findViewById(R.id.tvBrightness);
        tvContrast = findViewById(R.id.tvContrast);
        tvSaturation = findViewById(R.id.tvSaturation);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);

        setupSeekBars();
    }

    @Override
    protected void setupSpecificListeners() {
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

    private void updateLabels() {
        tvBrightness.setText("Brightness: " + brightness + "%");
        tvContrast.setText("Contrast: " + contrast + "%");
        tvSaturation.setText("Saturation: " + saturation + "%");
    }

    private void applyRealTimeFilter() {
        // Placeholder for real-time filter application
        // Implement using a video processing library like OpenGL or FFmpeg
        showToast("Applying preview: Brightness=" + brightness + ", Contrast=" + contrast + ", Saturation=" + saturation);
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

        showToast("Enhancing video with custom settings");

        // Placeholder for actual video processing
        // Implement FFmpeg or other library to process the video
        returnResult();
    }
}