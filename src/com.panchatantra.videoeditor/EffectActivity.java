package com.panchatantra.videoeditor.fragments;

import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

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
            applyEffectPreview(effectName);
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

    private void applyEffectPreview(String effectName) {
        showToast("Preview: " + effectName + " effect");
    }

    private void resetEffect() {
        selectedEffect = "None";
        effectValue = 50;
        effectSeekBar.setProgress(effectValue);
        updateSelectedEffect();
        applyEffectPreview("None");
    }

    @Override
    protected void applyChanges() {
        showToast("Applying " + selectedEffect + " effect with " + effectValue + "% intensity");
        returnResult();
    }
}