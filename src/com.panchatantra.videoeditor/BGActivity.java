package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;
import java.io.File;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BGActivity extends BaseEditActivity {
    
    private Button btnSelectGreenVideo, btnApply, btnReset, btnAdvanced;
    private SeekBar seekBarSimilarity, seekBarBlend;
    private TextView tvSimilarityValue, tvBlendValue, tvStatus;
    private String greenScreenVideoPath;
    private boolean isProcessing = false;
    private float similarity = 0.2f; // Default similarity
    private float blend = 0.2f; // Default blend
    private static final String TAG = "BGActivity";
    private ProgressDialog progressDialog;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final int REQUEST_GREEN_VIDEO = 200;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_bg;
    }

    @Override
    protected void initSpecificViews() {
        btnSelectGreenVideo = findViewById(R.id.btnSelectGreenVideo);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnAdvanced = findViewById(R.id.btnAdvanced);
        seekBarSimilarity = findViewById(R.id.seekBarSimilarity);
        seekBarBlend = findViewById(R.id.seekBarBlend);
        tvSimilarityValue = findViewById(R.id.tvSimilarityValue);
        tvBlendValue = findViewById(R.id.tvBlendValue);
        tvStatus = findViewById(R.id.tvStatus);

        if (btnSelectGreenVideo == null || btnApply == null || btnReset == null ||
            seekBarSimilarity == null || seekBarBlend == null || 
            tvSimilarityValue == null || tvBlendValue == null || tvStatus == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        setupSeekBars();
        updateStatus();
    }

    @Override
    protected void setupSpecificListeners() {
        btnSelectGreenVideo.setOnClickListener(v -> selectGreenScreenVideo());
        
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChromaKey();
            }
        });

        btnAdvanced.setOnClickListener(v -> {
            if (!isProcessing) {
                applyAdvancedChromaKey();
            }
        });

        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetSettings();
            }
        });

        // Real-time parameter adjustment
        seekBarSimilarity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                similarity = progress / 100.0f; // 0.0 to 1.0
                tvSimilarityValue.setText(String.format("%.2f", similarity));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (greenScreenVideoPath != null && !isProcessing) {
                    applyRealTimePreview();
                }
            }
        });

        seekBarBlend.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                blend = progress / 100.0f; // 0.0 to 1.0
                tvBlendValue.setText(String.format("%.2f", blend));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (greenScreenVideoPath != null && !isProcessing) {
                    applyRealTimePreview();
                }
            }
        });
    }

    private void setupSeekBars() {
        // Set initial values (0-100 range for SeekBars)
        seekBarSimilarity.setMax(100);
        seekBarSimilarity.setProgress((int)(similarity * 100));
        tvSimilarityValue.setText(String.format("%.2f", similarity));

        seekBarBlend.setMax(100);
        seekBarBlend.setProgress((int)(blend * 100));
        tvBlendValue.setText(String.format("%.2f", blend));
    }

    private void selectGreenScreenVideo() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, REQUEST_GREEN_VIDEO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_GREEN_VIDEO && resultCode == RESULT_OK && data != null) {
            Uri greenVideoUri = data.getData();
            if (greenVideoUri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(greenVideoUri, 
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    greenScreenVideoPath = greenVideoUri.toString();
                    Log.d(TAG, "Green screen video selected: " + greenScreenVideoPath);
                    showToast("Green screen video selected successfully!");
                    updateStatus();
                } catch (Exception e) {
                    Log.e(TAG, "Error selecting green screen video: " + e.getMessage(), e);
                    showToast("Failed to select green screen video");
                }
            }
        }
    }

    private void updateStatus() {
        if (greenScreenVideoPath != null) {
            tvStatus.setText("Green screen video selected • Ready to apply");
        } else {
            tvStatus.setText("Select green screen video to continue");
        }
    }

    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady || greenScreenVideoPath == null) {
            showToast("Select green screen video first");
            return;
        }
        // Quick preview implementation here if needed
    }

    // 🎯 STANDARD CHROMA KEY METHOD
    private void applyChromaKey() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        if (greenScreenVideoPath == null) {
            showToast("Please select a green screen video first");
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying professional chroma key...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("chroma_keyed");
                String tempMainPath = videoPath;
                String tempGreenPath = greenScreenVideoPath;
                
                // Handle content URIs
                if (videoPath.startsWith("content://")) {
                    tempMainPath = copyVideoToInternalStorage(videoPath);
                    if (tempMainPath == null) {
                        throw new Exception("Failed to prepare main video");
                    }
                }
                
                if (greenScreenVideoPath.startsWith("content://")) {
                    tempGreenPath = copyVideoToInternalStorage(greenScreenVideoPath);
                    if (tempGreenPath == null) {
                        throw new Exception("Failed to prepare green screen video");
                    }
                }

                final String finalMainPath = tempMainPath;
                final String finalGreenPath = tempGreenPath;
                final String finalOutputPath = outputPath;
                
                // 🎯 PROFESSIONAL FFMPEG COMMAND - KineMaster Style
                String greenColor = "0x00ff00";
                float chromaSimilarity = Math.max(0.1f, similarity);
                float chromaBlend = Math.max(0.01f, blend);
                
                String ffmpegCmd = String.format(Locale.US,
                    "-i %s -i %s -filter_complex " +
                    "\"[1:v]colorkey=%s:%.2f:%.2f[ckout];" +
                    "[0:v][ckout]overlay=shortest=1[out]\" " +
                    "-map [out] -c:v libx264 -preset veryfast -crf 20 -c:a copy %s",
                    finalMainPath, finalGreenPath, greenColor, chromaSimilarity, chromaBlend, finalOutputPath);

                Log.d(TAG, "🎬 Professional Chroma Key: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        if (progressDialog != null) progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        
                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Professional chroma key applied!");
                                showToast("Green screen effect applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg failed: " + session.getFailStackTrace());
                            showToast("Failed to apply chroma key");
                            returnResult(videoPath);
                        }

                        cleanupTempFiles(finalMainPath, finalGreenPath);
                    });
                });

            } catch (Exception e) {
                uiHandler.post(() -> {
                    if (progressDialog != null) progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Error: " + e.getMessage());
                    Log.e(TAG, "Error in applyChromaKey: " + e.getMessage(), e);
                });
            }
        });
    }

    // 🚀 ADVANCED CHROMA KEY METHOD - MULTIPLE COLOR DETECTION
    private void applyAdvancedChromaKey() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        if (greenScreenVideoPath == null) {
            showToast("Please select a green screen video first");
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying advanced chroma key...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("advanced_chroma");
                String tempMainPath = videoPath;
                String tempGreenPath = greenScreenVideoPath;
                
                // Handle content URIs
                if (videoPath.startsWith("content://")) {
                    tempMainPath = copyVideoToInternalStorage(videoPath);
                    if (tempMainPath == null) {
                        throw new Exception("Failed to prepare main video");
                    }
                }
                
                if (greenScreenVideoPath.startsWith("content://")) {
                    tempGreenPath = copyVideoToInternalStorage(greenScreenVideoPath);
                    if (tempGreenPath == null) {
                        throw new Exception("Failed to prepare green screen video");
                    }
                }

                final String finalMainPath = tempMainPath;
                final String finalGreenPath = tempGreenPath;
                final String finalOutputPath = outputPath;
                
                // 🎯 ADVANCED: Multiple green color detection for better coverage
                String ffmpegCmd = String.format(Locale.US,
                    "-i %s -i %s -filter_complex " +
                    "\"[1:v]colorkey=0x00ff00:%.2f:%.2f," +
                    "colorkey=0x00ff40:%.2f:%.2f[ckout];" +
                    "[0:v][ckout]overlay=shortest=1[out]\" " +
                    "-map [out] -c:v libx264 -preset medium -crf 18 -c:a copy %s",
                    finalMainPath, finalGreenPath,
                    similarity, blend,                    // First green range
                    similarity * 0.75f, blend * 0.8f,   // Second green range for better coverage
                    finalOutputPath);

                Log.d(TAG, "🚀 Advanced Chroma Key: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        if (progressDialog != null) progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        
                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Advanced chroma key applied!");
                                showToast("Advanced green screen effect applied!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg failed: " + session.getFailStackTrace());
                            showToast("Advanced chroma key failed");
                            returnResult(videoPath);
                        }

                        cleanupTempFiles(finalMainPath, finalGreenPath);
                    });
                });

            } catch (Exception e) {
                uiHandler.post(() -> {
                    if (progressDialog != null) progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Error: " + e.getMessage());
                    Log.e(TAG, "Error in applyAdvancedChromaKey: " + e.getMessage(), e);
                });
            }
        });
    }

    @Override
    protected void applyChanges() {
        // Use standard chroma key for default apply
        applyChromaKey();
    }

    private void resetSettings() {
        similarity = 0.2f;
        blend = 0.2f;
        greenScreenVideoPath = null;
        setupSeekBars();
        updateStatus();
        showToast("Settings reset successfully!");
    }

    private void setButtonsEnabled(boolean enabled) {
        btnSelectGreenVideo.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnAdvanced.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        seekBarSimilarity.setEnabled(enabled);
        seekBarBlend.setEnabled(enabled);
    }

    private void cleanupTempFiles(String mainPath, String greenPath) {
        try {
            if (mainPath != null && !mainPath.equals(videoPath)) {
                File tempFile = new File(mainPath);
                if (tempFile.exists() && tempFile.delete()) {
                    Log.d(TAG, "Cleaned up temp main video: " + mainPath);
                }
            }
            
            if (greenPath != null && !greenPath.equals(greenScreenVideoPath)) {
                File tempFile = new File(greenPath);
                if (tempFile.exists() && tempFile.delete()) {
                    Log.d(TAG, "Cleaned up temp green video: " + greenPath);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Error cleaning up temp files: " + e.getMessage());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        executor.shutdownNow();
    }
}
