package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BGActivity extends BaseEditActivity implements View.OnTouchListener {

    // UI Components
    private Button btnSelectGreenVideo, btnApply, btnReset, btnAdvanced, btnPreview;
    private SeekBar seekBarSimilarity, seekBarBlend;
    private TextView tvSimilarityValue, tvBlendValue, tvStatus;
    private VideoView greenScreenVideoView;
    private FrameLayout videoContainer;
    private ImageButton btnBgColor1, btnBgColor2, btnBgColor3, btnBgNone;

    // State Variables
    private String greenScreenVideoPath;
    private boolean isProcessing = false;
    private float similarity = 0.3f;
    private float blend = 0.1f;
    private int selectedBackground = 0;

    private static final String TAG = "BGActivity";
    private ProgressDialog progressDialog;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final int REQUEST_GREEN_VIDEO = 200;

    // Touch and Scale Variables
    private ScaleGestureDetector scaleDetector;
    private float scaleFactor = 1.0f;
    private float lastTouchX = 0, lastTouchY = 0;
    private boolean isScaling = false;
    private boolean isDragging = false;
    private float deltaX = 0, deltaY = 0;
    
    // Preview path for cleanup
    private String previewPath;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_bg;
    }

    @Override
    protected void initSpecificViews() {
        // Find all UI elements
        btnSelectGreenVideo = findViewById(R.id.btnSelectGreenVideo);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnAdvanced = findViewById(R.id.btnAdvanced);
        btnPreview = findViewById(R.id.btnPreview);
        
        seekBarSimilarity = findViewById(R.id.seekBarSimilarity);
        seekBarBlend = findViewById(R.id.seekBarBlend);
        tvSimilarityValue = findViewById(R.id.tvSimilarityValue);
        tvBlendValue = findViewById(R.id.tvBlendValue);
        tvStatus = findViewById(R.id.tvStatus);
        
        greenScreenVideoView = findViewById(R.id.greenScreenVideoView);
        videoContainer = findViewById(R.id.videoContainer);
        
        btnBgColor1 = findViewById(R.id.btnBgColor1);
        btnBgColor2 = findViewById(R.id.btnBgColor2);
        btnBgColor3 = findViewById(R.id.btnBgColor3);
        btnBgNone = findViewById(R.id.btnBgNone);

        // Check if all required views are found
        if (btnSelectGreenVideo == null || btnApply == null || btnReset == null ||
            seekBarSimilarity == null || seekBarBlend == null ||
            tvSimilarityValue == null || tvBlendValue == null || tvStatus == null ||
            greenScreenVideoView == null || videoContainer == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        // Enhanced green screen video overlay setup
        if (greenScreenVideoView != null) {
            greenScreenVideoView.setZOrderOnTop(true);
            greenScreenVideoView.getHolder().setFormat(PixelFormat.TRANSLUCENT);
            greenScreenVideoView.setVisibility(View.GONE);
            Log.d(TAG, "✅ Green screen overlay configured");
        }

        // Initialize scale detector
        scaleDetector = new ScaleGestureDetector(this, new ScaleListener());
        greenScreenVideoView.setOnTouchListener(this);

        setupSeekBars();
        updateStatus();
        setupBackgroundButtons();
    }

    @Override
    protected void setupSpecificListeners() {
        btnSelectGreenVideo.setOnClickListener(v -> selectGreenScreenVideo());
        
        // Main apply button
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });

        btnAdvanced.setOnClickListener(v -> {
            if (!isProcessing) {
                applyAdvancedChromaKey();
            }
        });

        // Preview button
        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                applyRealTimePreview();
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
                similarity = progress / 100.0f;
                tvSimilarityValue.setText(String.format("%.2f", similarity));
                Log.d(TAG, "Similarity updated: " + similarity);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekBarBlend.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                blend = progress / 100.0f;
                tvBlendValue.setText(String.format("%.2f", blend));
                Log.d(TAG, "Blend updated: " + blend);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    // 🔧 COMPLETELY FIXED: Real-time preview function
    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }

        if (greenScreenVideoPath == null) {
            showToast("Please select green screen video first");
            return;
        }

        // Show immediate feedback
        showToast("Generating chroma key preview...");

        // Generate preview path
        previewPath = generateOutputPath("chroma_preview");
        String inputMainPath = videoPath;
        String inputGreenPath = greenScreenVideoPath;

        // Handle content URIs
        if (videoPath.startsWith("content://")) {
            inputMainPath = copyVideoToInternalStorage(videoPath);
            if (inputMainPath == null) {
                showToast("Failed to prepare main video for preview");
                return;
            }
        }

        if (greenScreenVideoPath.startsWith("content://")) {
            inputGreenPath = copyVideoToInternalStorage(greenScreenVideoPath);
            if (inputGreenPath == null) {
                showToast("Failed to prepare green screen video for preview");
                return;
            }
        }

        final String finalMainPath = inputMainPath;
        final String finalGreenPath = inputGreenPath;
        final String finalPreviewPath = previewPath;

        // Validate files first
        File mainFile = new File(finalMainPath);
        File greenFile = new File(finalGreenPath);
        
        if (!mainFile.exists() || mainFile.length() == 0) {
            Log.e(TAG, "❌ Main video file not found or empty: " + finalMainPath);
            showToast("❌ Main video file error");
            return;
        }
        
        if (!greenFile.exists() || greenFile.length() == 0) {
            Log.e(TAG, "❌ Green screen video file not found or empty: " + finalGreenPath);
            showToast("❌ Green screen video file error");
            return;
        }

        Log.d(TAG, "✅ Files validated - Main: " + mainFile.length() + " bytes, Green: " + greenFile.length() + " bytes");

        // FIXED: Working FFmpeg command
        float chromaSimilarity = Math.max(0.01f, similarity);
        float chromaBlend = Math.max(0.01f, blend);

        String ffmpegCmd = String.format("-y -i %s -i %s -filter_complex [1:v]colorkey=0x00ff00:%.3f:%.3f[ckout];[0:v][ckout]overlay[out] -map [out] -t 5 -c:v libx264 -preset ultrafast -crf 28 -an %s",
                finalMainPath, finalGreenPath, chromaSimilarity, chromaBlend, finalPreviewPath);

        Log.d(TAG, "🎬 Preview FFmpeg command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        // Execute FFmpeg
        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            uiHandler.post(() -> {
                if (progressDialog != null) progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);

                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    File previewFile = new File(finalPreviewPath);
                    if (previewFile.exists() && previewFile.length() > 0) {
                        Log.d(TAG, "✅ Preview generated successfully: " + previewFile.length() + " bytes");
                        
                        // Load preview in main video view
                        try {
                            videoView.stopPlayback();
                            videoView.setVideoPath(finalPreviewPath);
                            videoView.start();
                            isPlaying = true;
                            btnPlayPause.setImageResource(R.drawable.ic_pause);
                            
                            showToast("✅ Preview ready!");
                        } catch (Exception e) {
                            Log.e(TAG, "❌ Error loading preview: " + e.getMessage(), e);
                            showToast("❌ Error loading preview");
                        }
                    } else {
                        Log.e(TAG, "❌ Preview file not created or empty");
                        showToast("❌ Preview generation failed - file not created");
                    }
                } else {
                    String failLog = session.getFailStackTrace();
                    String output = session.getOutput();
                    int returnCode = session.getReturnCode().getValue();
                    
                    Log.e(TAG, "❌ FFmpeg preview failed:");
                    Log.e(TAG, "Return code: " + returnCode);
                    Log.e(TAG, "Output: " + output);
                    Log.e(TAG, "Error: " + failLog);
                    
                    showToast("❌ Preview failed: Error " + returnCode);
                }

                // Cleanup temp files
                cleanupTempFiles(finalMainPath, finalGreenPath);
            });
        });
    }

    // Main apply function
    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        if (greenScreenVideoPath == null) {
            Log.d(TAG, "No green screen video selected, returning current video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying chroma key effect...");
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

                // Final quality command
                float chromaSimilarity = Math.max(0.01f, similarity);
                float chromaBlend = Math.max(0.01f, blend);

                String ffmpegCmd = String.format("-y -i %s -i %s -filter_complex [1:v]colorkey=0x00ff00:%.3f:%.3f[ckout];[0:v][ckout]overlay[out] -map [out] -c:v libx264 -preset medium -crf 20 -c:a copy %s",
                        finalMainPath, finalGreenPath, chromaSimilarity, chromaBlend, finalOutputPath);

                Log.d(TAG, "🎬 Final chroma key command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        if (progressDialog != null) progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Chroma key applied successfully!");
                                showToast("✅ Green screen effect applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "❌ Output file creation failed");
                                showToast("❌ Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            String failLog = session.getFailStackTrace();
                            Log.e(TAG, "❌ FFmpeg failed: " + failLog);
                            showToast("❌ Failed to apply chroma key");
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
                    showToast("❌ Error: " + e.getMessage());
                    Log.e(TAG, "❌ Error in applyChanges: " + e.getMessage(), e);
                });
            }
        });
    }

    // Advanced chroma key method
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

                // Advanced multi-color green detection
                float chromaSimilarity1 = Math.max(0.01f, similarity);
                float chromaBlend1 = Math.max(0.01f, blend);
                float chromaSimilarity2 = Math.max(0.01f, similarity * 0.8f);
                float chromaBlend2 = Math.max(0.01f, blend * 0.9f);

                String ffmpegCmd = String.format("-y -i %s -i %s -filter_complex [1:v]colorkey=0x00ff00:%.3f:%.3f,colorkey=0x00ff40:%.3f:%.3f[ckout];[0:v][ckout]overlay[out] -map [out] -c:v libx264 -preset medium -crf 18 -c:a copy %s",
                        finalMainPath, finalGreenPath, 
                        chromaSimilarity1, chromaBlend1,
                        chromaSimilarity2, chromaBlend2,
                        finalOutputPath);

                Log.d(TAG, "🚀 Advanced chroma key command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        if (progressDialog != null) progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Advanced chroma key applied!");
                                showToast("✅ Advanced green screen effect applied!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "❌ Advanced output failed");
                                showToast("❌ Advanced processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            String failLog = session.getFailStackTrace();
                            Log.e(TAG, "❌ Advanced FFmpeg failed: " + failLog);
                            showToast("❌ Advanced chroma key failed");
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
                    showToast("❌ Advanced Error: " + e.getMessage());
                    Log.e(TAG, "❌ Error in applyAdvancedChromaKey: " + e.getMessage(), e);
                });
            }
        });
    }

    // Touch and scale handling
    @Override
    public boolean onTouch(View view, MotionEvent event) {
        if (view != greenScreenVideoView) return false;

        scaleDetector.onTouchEvent(event);
        if (!scaleDetector.isInProgress()) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    lastTouchX = event.getX();
                    lastTouchY = event.getY();
                    isDragging = false;
                    break;

                case MotionEvent.ACTION_MOVE:
                    if (!isScaling) {
                        float dx = event.getX() - lastTouchX;
                        float dy = event.getY() - lastTouchY;
                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                            isDragging = true;
                            deltaX += dx;
                            deltaY += dy;
                            greenScreenVideoView.setTranslationX(deltaX);
                            greenScreenVideoView.setTranslationY(deltaY);
                        }
                        lastTouchX = event.getX();
                        lastTouchY = event.getY();
                    }
                    break;

                case MotionEvent.ACTION_UP:
                    isDragging = false;
                    isScaling = false;
                    break;
            }
        }

        if (event.getAction() == MotionEvent.ACTION_UP) {
            if (System.currentTimeMillis() - lastTouchX < 300) {
                resetGreenVideoPosition();
            }
        }
        return true;
    }

    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            scaleFactor *= detector.getScaleFactor();
            scaleFactor = Math.max(0.3f, Math.min(scaleFactor, 3.0f));
            greenScreenVideoView.setScaleX(scaleFactor);
            greenScreenVideoView.setScaleY(scaleFactor);
            isScaling = true;
            return true;
        }
    }

    private void resetGreenVideoPosition() {
        scaleFactor = 1.0f;
        deltaX = 0;
        deltaY = 0;
        greenScreenVideoView.setScaleX(scaleFactor);
        greenScreenVideoView.setScaleY(scaleFactor);
        greenScreenVideoView.setTranslationX(deltaX);
        greenScreenVideoView.setTranslationY(deltaY);
        showToast("Position and scale reset!");
    }

    private void setupSeekBars() {
        seekBarSimilarity.setMax(100);
        seekBarSimilarity.setProgress((int)(similarity * 100));
        tvSimilarityValue.setText(String.format("%.2f", similarity));
        
        seekBarBlend.setMax(100);
        seekBarBlend.setProgress((int)(blend * 100));
        tvBlendValue.setText(String.format("%.2f", blend));
    }

    private void setupBackgroundButtons() {
        if (btnBgNone != null) {
            btnBgNone.setOnClickListener(v -> {
                selectedBackground = 0;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0x00000000);
            });
        }

        if (btnBgColor1 != null) {
            btnBgColor1.setOnClickListener(v -> {
                selectedBackground = 1;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFFFF5722);
            });
        }

        if (btnBgColor2 != null) {
            btnBgColor2.setOnClickListener(v -> {
                selectedBackground = 2;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFF2196F3);
            });
        }

        if (btnBgColor3 != null) {
            btnBgColor3.setOnClickListener(v -> {
                selectedBackground = 3;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFF4CAF50);
            });
        }
    }

    private void updateBackgroundSelection() {
        if (btnBgNone != null) btnBgNone.setAlpha(selectedBackground == 0 ? 1.0f : 0.7f);
        if (btnBgColor1 != null) btnBgColor1.setAlpha(selectedBackground == 1 ? 1.0f : 0.7f);
        if (btnBgColor2 != null) btnBgColor2.setAlpha(selectedBackground == 2 ? 1.0f : 0.7f);
        if (btnBgColor3 != null) btnBgColor3.setAlpha(selectedBackground == 3 ? 1.0f : 0.7f);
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
                    Log.d(TAG, "✅ Green screen video selected: " + greenScreenVideoPath);
                    loadGreenScreenVideo();
                    showToast("✅ Green screen video loaded!");
                    updateStatus();
                } catch (Exception e) {
                    Log.e(TAG, "❌ Error selecting green screen video: " + e.getMessage(), e);
                    showToast("❌ Failed to select green screen video");
                }
            }
        }
    }

    private void loadGreenScreenVideo() {
        if (greenScreenVideoPath == null || greenScreenVideoView == null) {
            Log.w(TAG, "Cannot load green screen video - path or view is null");
            return;
        }

        try {
            Uri videoUri = Uri.parse(greenScreenVideoPath);
            greenScreenVideoView.setVideoURI(videoUri);
            greenScreenVideoView.setVisibility(View.VISIBLE);
            
            greenScreenVideoView.setZOrderOnTop(true);
            greenScreenVideoView.getHolder().setFormat(PixelFormat.TRANSLUCENT);
            
            greenScreenVideoView.setOnPreparedListener(mp -> {
                try {
                    mp.setLooping(true);
                    greenScreenVideoView.start();
                    showToast("✅ Green screen overlay ready!");
                    Log.d(TAG, "✅ Green screen video loaded and playing");
                    
                    // Sync with main video
                    if (videoView != null && videoView.isPlaying()) {
                        try {
                            int currentPos = videoView.getCurrentPosition();
                            greenScreenVideoView.seekTo(currentPos);
                        } catch (Exception e) {
                            Log.w(TAG, "Could not sync positions: " + e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error in prepared listener: " + e.getMessage(), e);
                }
            });

            greenScreenVideoView.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "❌ Error loading green screen video: " + what + ", " + extra);
                showToast("❌ Error loading green screen video");
                return true;
            });

        } catch (Exception e) {
            Log.e(TAG, "❌ Exception loading green screen video: " + e.getMessage(), e);
            showToast("❌ Error loading green screen video");
        }
    }

    private void updateStatus() {
        if (greenScreenVideoPath != null) {
            tvStatus.setText("✅ Green screen overlay loaded • Ready to apply chroma key!");
        } else {
            tvStatus.setText("Select green screen video to continue");
        }
    }

    private void resetSettings() {
        similarity = 0.3f;
        blend = 0.1f;
        greenScreenVideoPath = null;
        selectedBackground = 0;
        
        setupSeekBars();
        updateStatus();
        updateBackgroundSelection();
        
        if (greenScreenVideoView != null) {
            greenScreenVideoView.setVisibility(View.GONE);
            try {
                greenScreenVideoView.stopPlayback();
            } catch (Exception e) {
                Log.w(TAG, "Error stopping green screen video: " + e.getMessage());
            }
        }
        
        resetGreenVideoPosition();
        
        // Reset main video to original
        if (videoView != null && videoPath != null) {
            try {
                videoView.stopPlayback();
                videoView.setVideoPath(videoPath);
                videoView.start();
                isPlaying = true;
                btnPlayPause.setImageResource(R.drawable.ic_pause);
            } catch (Exception e) {
                Log.e(TAG, "Error resetting video: " + e.getMessage(), e);
            }
        }
        
        showToast("✅ Settings reset successfully!");
    }

    private void setButtonsEnabled(boolean enabled) {
        btnSelectGreenVideo.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnAdvanced.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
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
                    Log.d(TAG, "✅ Cleaned up temp main video: " + mainPath);
                }
            }
            
            if (greenPath != null && !greenPath.equals(greenScreenVideoPath)) {
                File tempFile = new File(greenPath);
                if (tempFile.exists() && tempFile.delete()) {
                    Log.d(TAG, "✅ Cleaned up temp green video: " + greenPath);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "⚠️ Error cleaning up temp files: " + e.getMessage());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }

        if (greenScreenVideoView != null) {
            try {
                greenScreenVideoView.stopPlayback();
            } catch (Exception e) {
                Log.w(TAG, "Error stopping green screen video: " + e.getMessage());
            }
        }

        // Clean up preview file
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "✅ Cleaned up preview file: " + previewPath);
            }
        }

        executor.shutdownNow();
        Log.d(TAG, "✅ BGActivity destroyed successfully");
    }
}
