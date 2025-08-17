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

public class EffectActivity extends BaseEditActivity {

    private LinearLayout effectContainer;
    private TextView tvSelectedEffect, tvEffectValue;
    private SeekBar effectSeekBar;
    private Button btnApply, btnReset;
    
    private String selectedEffect = "None";
    private int effectValue = 50;
    private String[] effects = {
        "None", "Blur", "Brightness", "Contrast", 
        "Saturation", "Exposure", "Shadows", "Highlights"
    };

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_effect;
    }

    @Override
    protected void initSpecificViews() {
        effectContainer = findViewById(R.id.effectContainer);
        tvSelectedEffect = findViewById(R.id.tvSelectedEffect);
        tvEffectValue = findViewById(R.id.tvEffectValue);
        effectSeekBar = findViewById(R.id.effectSeekBar);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        
        setupEffectGrid();
        setupSeekBar();
        updateSelectedEffect();
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> resetEffect());
    }

    private void setupEffectGrid() {
        effectContainer.removeAllViews();
        
        LinearLayout currentRow = null;
        
        for (int i = 0; i < effects.length; i++) {
            if (i % 4 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                effectContainer.addView(currentRow);
            }
            
            Button effectButton = createEffectButton(effects[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, 100, 1.0f
            );
            params.setMargins(3, 3, 3, 3);
            effectButton.setLayoutParams(params);
            
            currentRow.addView(effectButton);
        }
    }

    private Button createEffectButton(String effectName) {
        Button button = new Button(this);
        button.setText(effectName);
        button.setTextColor(getResources().getColor(android.R.color.white));
        button.setTextSize(10);
        button.setBackgroundResource(R.drawable.edit_button_bg);
        
        button.setOnClickListener(v -> {
            selectedEffect = effectName;
            updateSelectedEffect();
            applyRealTimePreview();
        });
        
        return button;
    }

    private void setupSeekBar() {
        effectSeekBar.setMax(100);
        effectSeekBar.setProgress(effectValue);
        
        effectSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    effectValue = progress;
                    updateEffectValue();
                    applyRealTimePreview();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void updateSelectedEffect() {
        tvSelectedEffect.setText("Effect: " + selectedEffect);
        updateEffectValue();
    }

    private void updateEffectValue() {
        tvEffectValue.setText("Intensity: " + effectValue + "%");
    }

    protected void applyRealTimePreview() {
        Toast.makeText(this, "Preview: " + selectedEffect + " effect at " + effectValue + "%", Toast.LENGTH_SHORT).show();
        // Actual implementation would apply effect preview using FFmpeg/OpenGL
    }

    private void resetEffect() {
        selectedEffect = "None";
        effectValue = 50;
        effectSeekBar.setProgress(effectValue);
        updateSelectedEffect();
        applyRealTimePreview();
    }

    @Override
    protected void applyChanges() {
        String outputPath = getExternalFilesDir(null) + "/effected_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = getEffectFFmpegCommand(selectedEffect, effectValue, outputPath);

        // Placeholder for FFmpeg execution
        showToast("Applying " + selectedEffect + " effect with " + effectValue + "% intensity");

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    private String getEffectFFmpegCommand(String effectName, int intensity, String outputPath) {
        String filterCommand;
        float value = intensity / 100.0f;
        switch (effectName) {
            case "Blur": filterCommand = String.format("boxblur=%d", (int)(value * 10)); break;
            case "Brightness": filterCommand = String.format("eq=brightness=%f", (value - 0.5f) * 0.2f); break;
            case "Contrast": filterCommand = String.format("eq=contrast=%f", value * 2); break;
            case "Saturation": filterCommand = String.format("eq=saturation=%f", value * 2); break;
            case "Exposure": filterCommand = String.format("eq=gamma=%f", value * 2); break;
            case "Shadows": filterCommand = String.format("eq=brightness=%f", (value - 0.5f) * -0.2f); break;
            case "Highlights": filterCommand = String.format("eq=brightness=%f", (value - 0.5f) * 0.2f); break;
            default: filterCommand = "null";
        }
        return String.format("-i %s -vf %s %s", videoPath, filterCommand, outputPath);
    }
}