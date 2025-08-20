package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EffectActivity extends BaseEditActivity {

    private static final String TAG = "EffectActivity";
    
    // UI Components
    private LinearLayout effectContainer;
    private TextView tvSelectedEffect, tvEffectValue, tvEffectStatus;
    private SeekBar effectSeekBar;
    private Button btnApply, btnReset, btnPreview;
    
    // Effect properties
    private String selectedEffect = "None";
    private int effectValue = 50;
    private boolean isProcessing = false;
    private String previewPath;
    
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ProgressDialog progressDialog;
    
    private String[] effects = {
        "None", "Blur", "Brightness", "Contrast", 
        "Saturation", "Exposure", "Shadows", "Highlights",
        "Sepia", "Vintage", "Vignette", "Sharpen"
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
        tvEffectStatus = findViewById(R.id.tvEffectStatus);
        effectSeekBar = findViewById(R.id.effectSeekBar);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        
        // Validate required views
        if (effectContainer == null || tvSelectedEffect == null || btnApply == null ||
            btnReset == null || effectSeekBar == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }
        
        setupEffectGrid();
        setupSeekBar();
        updateEffectStatus();
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetEffect();
            }
        });
        
        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                applyRealTimePreview();
            }
        });
    }

    private void setupEffectGrid() {
        effectContainer.removeAllViews();
        
        LinearLayout currentRow = null;
        
        for (int i = 0; i < effects.length; i++) {
            // Create new row every 4 effects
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
            
            if (currentRow != null) {
                currentRow.addView(effectButton);
            }
        }
    }

    private Button createEffectButton(String effectName) {
        Button button = new Button(this);
        button.setText(effectName);
        button.setTextColor(getResources().getColor(android.R.color.white));
        button.setTextSize(10);
        button.setBackgroundResource(R.drawable.edit_button_bg);
        
        button.setOnClickListener(v -> {
            if (!isProcessing) {
                selectedEffect = effectName;
                updateEffectStatus();
                // Auto-preview when effect changes
                if (!selectedEffect.equals("None")) {
                    applyRealTimePreview();
                }
            }
        });
        
        return button;
    }

    private void setupSeekBar() {
        effectSeekBar.setMax(100);
        effectSeekBar.setProgress(effectValue);
        
        effectSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    effectValue = progress;
                    updateEffectStatus();
                    // Debounced preview update
                    uiHandler.removeCallbacksAndMessages(null);
                    uiHandler.postDelayed(() -> {
                        if (!selectedEffect.equals("None")) {
                            applyRealTimePreview();
                        }
                    }, 300);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void updateEffectStatus() {
        tvSelectedEffect.setText("Selected: " + selectedEffect);
        tvEffectValue.setText("Intensity: " + effectValue + "%");
        
        if (tvEffectStatus != null) {
            String status = selectedEffect.equals("None") ? 
                "No effect selected" : 
                selectedEffect + " effect at " + effectValue + "% intensity";
            tvEffectStatus.setText("Status: " + status);
        }
        
        Log.d(TAG, "Effect updated: " + selectedEffect + " at " + effectValue + "%");
    }

    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }
        
        if (selectedEffect.equals("None")) {
            // Reset to original video
            videoView.stopPlayback();
            videoView.setVideoPath(videoPath);
            videoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            showToast("Preview: No effect applied");
            return;
        }

        // Generate preview
        previewPath = generateOutputPath("preview");
        String inputPath = videoPath;
        
        if (videoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(videoPath);
            if (inputPath == null) {
                showToast("Failed to prepare video for preview");
                return;
            }
        }

        final String finalInputPath = inputPath;
        final String finalPreviewPath = previewPath;
        
        String filterCommand = getEffectFilter(selectedEffect, effectValue);
        String ffmpegCmd = String.format("-y -i %s -vf %s -t 5 -c:a copy %s",
            finalInputPath, filterCommand, finalPreviewPath);
        
        Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating effect preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                
                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    File previewFile = new File(finalPreviewPath);
                    if (previewFile.exists() && previewFile.length() > 0) {
                        Log.d(TAG, "✅ Effect preview generated successfully");
                        videoView.stopPlayback();
                        videoView.setVideoPath(finalPreviewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast("Preview: " + selectedEffect + " effect applied");
                    } else {
                        Log.e(TAG, "❌ Preview file not created properly");
                        showToast("Preview generation failed");
                    }
                } else {
                    Log.e(TAG, "❌ FFmpeg preview failed: " + session.getFailStackTrace());
                    showToast("Effect preview failed");
                }
                
                // Cleanup temp input file
                if (!finalInputPath.equals(videoPath)) {
                    new File(finalInputPath).delete();
                }
            });
        });
    }

    private void resetEffect() {
        selectedEffect = "None";
        effectValue = 50;
        effectSeekBar.setProgress(effectValue);
        updateEffectStatus();
        
        // Reset video to original
        if (isVideoReady) {
            videoView.stopPlayback();
            videoView.setVideoPath(videoPath);
            videoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
        
        showToast("Effects reset to original");
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }
        
        if (selectedEffect.equals("None")) {
            Log.d(TAG, "No effect selected, returning original video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying " + selectedEffect + " effect...");
        progressDialog.setCancelable(false);
        progressDialog.show();
        
        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("effected");
                String tempInputPath = videoPath;
                
                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) {
                        throw new Exception("Failed to prepare video");
                    }
                }

                final String finalTempInputPath = tempInputPath;
                final String finalOutputPath = outputPath;
                
                String filterCommand = getEffectFilter(selectedEffect, effectValue);
                String ffmpegCmd = String.format("-y -i %s -vf %s -c:a copy %s",
                    finalTempInputPath, filterCommand, finalOutputPath);
                
                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        
                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Effect applied successfully");
                                showToast(selectedEffect + " effect applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Effect processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply effect");
                            returnResult(videoPath);
                        }
                        
                        // Cleanup
                        if (!finalTempInputPath.equals(videoPath)) {
                            new File(finalTempInputPath).delete();
                        }
                        if (previewPath != null) {
                            new File(previewPath).delete();
                        }
                    });
                });
                
            } catch (Exception e) {
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Error: " + e.getMessage());
                });
            }
        });
    }

    private String getEffectFilter(String effectName, int intensity) {
        float value = intensity / 100.0f;
        
        switch (effectName) {
            case "Blur":
                return String.format("boxblur=%d", Math.max(1, (int)(value * 15)));
                
            case "Brightness":
                return String.format("eq=brightness=%.2f", (value - 0.5f) * 0.5f);
                
            case "Contrast":
                return String.format("eq=contrast=%.2f", 0.5f + (value * 1.5f));
                
            case "Saturation":
                return String.format("eq=saturation=%.2f", 0.5f + (value * 1.5f));
                
            case "Exposure":
                return String.format("eq=gamma=%.2f", 0.5f + (value * 1.5f));
                
            case "Shadows":
                return String.format("eq=brightness=%.2f:shadows=%.2f", 
                    (value - 0.5f) * -0.3f, value);
                
            case "Highlights":
                return String.format("eq=brightness=%.2f:highlights=%.2f", 
                    (value - 0.5f) * 0.3f, value);
                
            case "Sepia":
                return String.format("colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131,eq=saturation=%.2f", 
                    value);
                
            case "Vintage":
                return String.format("curves=vintage,eq=contrast=%.2f:brightness=%.2f", 
                    0.8f + (value * 0.4f), (value - 0.5f) * 0.2f);
                
            case "Vignette":
                return String.format("vignette=angle=%.2f", value * Math.PI/4);
                
            case "Sharpen":
                return String.format("unsharp=5:5:%.2f:5:5:0", value * 2.0f);
                
            default:
                return "null";
        }
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        effectSeekBar.setEnabled(enabled);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "Cleaned up preview file on destroy: " + previewPath);
            }
        }
        
        executor.shutdownNow();
        Log.d(TAG, "EffectActivity destroyed successfully");
    }
}
