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
import java.util.Locale;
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
    private float similarity = 0.3f; // YouTube tutorial के अनुसार default
    private float blend = 0.01f; // YouTube tutorial के अनुसार default
    private int selectedBackground = 0; // 0=none, 1=red, 2=blue, 3=green

    private static final String TAG = "BGActivity";
    private ProgressDialog progressDialog;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final int REQUEST_GREEN_VIDEO = 200;
    private String previewPath;

    // Touch and Scale Variables  
    private ScaleGestureDetector scaleDetector;
    private float scaleFactor = 1.0f;
    private float lastTouchX = 0, lastTouchY = 0;
    private boolean isScaling = false;
    private boolean isDragging = false;
    private float deltaX = 0, deltaY = 0;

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

        // 🔧 CRITICAL FIX: Set Z-order and remove green background
        if (greenScreenVideoView != null) {
            greenScreenVideoView.setZOrderOnTop(true); // Overlay above main video
            greenScreenVideoView.getHolder().setFormat(PixelFormat.TRANSPARENT); // Remove green background
            Log.d(TAG, "✅ Green screen overlay Z-order and transparency configured");
        }

        // Initialize scale detector for zoom functionality
        scaleDetector = new ScaleGestureDetector(this, new ScaleListener());
        // Set touch listener for drag and zoom
        greenScreenVideoView.setOnTouchListener(this);

        setupSeekBars();
        updateStatus();
        setupBackgroundButtons();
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
        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                generatePreview();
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
                tvSimilarityValue.setText(String.format(Locale.US, "%.2f", similarity));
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
                tvBlendValue.setText(String.format(Locale.US, "%.2f", blend));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    // 🎯 DRAG AND ZOOM FUNCTIONALITY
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
                            // Apply translation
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

        // Double tap to reset position and scale
        if (event.getAction() == MotionEvent.ACTION_UP) {
            if (System.currentTimeMillis() - lastTouchX < 300) {
                resetGreenVideoPosition();
            }
        }
        return true;
    }

    // Scale gesture listener for zoom
    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            scaleFactor *= detector.getScaleFactor();
            scaleFactor = Math.max(0.5f, Math.min(scaleFactor, 3.0f)); // Limit scale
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
        tvSimilarityValue.setText(String.format(Locale.US, "%.2f", similarity));
        seekBarBlend.setMax(100);
        seekBarBlend.setProgress((int)(blend * 100));
        tvBlendValue.setText(String.format(Locale.US, "%.2f", blend));
    }

    private void setupBackgroundButtons() {
        if (btnBgNone != null) {
            btnBgNone.setOnClickListener(v -> {
                selectedBackground = 0;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0x00000000); // Transparent
            });
        }

        if (btnBgColor1 != null) {
            btnBgColor1.setOnClickListener(v -> {
                selectedBackground = 1;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFFFF5722); // Red
            });
        }

        if (btnBgColor2 != null) {
            btnBgColor2.setOnClickListener(v -> {
                selectedBackground = 2;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFF2196F3); // Blue
            });
        }

        if (btnBgColor3 != null) {
            btnBgColor3.setOnClickListener(v -> {
                selectedBackground = 3;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFF4CAF50); // Green
            });
        }
    }

    private void updateBackgroundSelection() {
        // Reset all button states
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
                    Log.d(TAG, "Green screen video selected: " + greenScreenVideoPath);
                    // Show green screen video as overlay
                    loadGreenScreenVideo();
                    showToast("Green screen video loaded!");
                    updateStatus();
                } catch (Exception e) {
                    Log.e(TAG, "Error selecting green screen video: " + e.getMessage(), e);
                    showToast("Failed to select green screen video");
                }
            }
        }
    }

    private void loadGreenScreenVideo() {
        if (greenScreenVideoPath == null || greenScreenVideoView == null) return;
        try {
            Uri videoUri = Uri.parse(greenScreenVideoPath);
            greenScreenVideoView.setVideoURI(videoUri);
            greenScreenVideoView.setVisibility(View.VISIBLE);
            // 🔧 ENHANCED: Ensure proper overlay positioning
            greenScreenVideoView.setZOrderOnTop(true);
            greenScreenVideoView.getHolder().setFormat(PixelFormat.TRANSPARENT);
            greenScreenVideoView.setOnPreparedListener(mp -> {
                mp.setLooping(true);
                greenScreenVideoView.start();
                showToast("✅ Green screen overlay ready! Drag to move, pinch to zoom!");
                Log.d(TAG, "✅ Green screen video loaded and playing as overlay");
            });
            greenScreenVideoView.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "Error loading green screen video: " + what);
                showToast("Error loading green screen video");
                return true;
            });
        } catch (Exception e) {
            Log.e(TAG, "Error loading green screen video: " + e.getMessage(), e);
            showToast("Error loading green screen video");
        }
    }

    private void updateStatus() {
        if (greenScreenVideoPath != null) {
            tvStatus.setText("✅ Green screen overlay loaded • Ready to apply chroma key!");
        } else {
            tvStatus.setText("Select green screen video to continue");
        }
    }

    @Override
    protected void applyRealTimePreview() {
        generatePreview();
    }

    // 🎯 PREVIEW GENERATION
    private void generatePreview() {
        if (!isVideoReady || greenScreenVideoPath == null) {
            showToast("Select green screen video first");
            return;
        }

        // 🔧 FIXED: Proper file path handling for preview
        previewPath = generateOutputPath("preview");
        String inputPath = videoPath;
        String greenInputPath = greenScreenVideoPath;

        if (videoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(videoPath);
            if (inputPath == null) {
                showToast("Failed to prepare video for preview");
                return;
            }
        }

        if (greenScreenVideoPath.startsWith("content://")) {
            greenInputPath = copyVideoToInternalStorage(greenScreenVideoPath);
            if (greenInputPath == null) {
                showToast("Failed to prepare green screen video for preview");
                return;
            }
        }

        final String finalInputPath = inputPath;
        final String finalGreenInputPath = greenInputPath;
        final String finalPreviewPath = previewPath;

        // 🔧 YOUTUBE TUTORIAL के अनुसार PREVIEW COMMAND
        String ffmpegCmd = String.format(Locale.US,
                "-i %s -i %s -filter_complex \"[1:v]colorkey=green:%.2f:%.2f[ckout];[0:v][ckout]overlay\" -t 3 -c:v libx264 -preset fast %s",
                finalInputPath, finalGreenInputPath, similarity, blend, finalPreviewPath);

        Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating preview...");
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
                        Log.d(TAG, "✅ Preview generated successfully");
                        // Load preview in main video view
                        videoView.stopPlayback();
                        videoView.setVideoPath(finalPreviewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast("Preview: Chroma key applied");
                    } else {
                        Log.e(TAG, "❌ Preview file not created properly");
                        showToast("Preview generation failed");
                    }
                } else {
                    Log.e(TAG, "❌ FFmpeg preview failed: " + session.getFailStackTrace());
                    showToast("Preview generation failed");
                }

                // Cleanup temp files
                if (!finalInputPath.equals(videoPath)) {
                    new File(finalInputPath).delete();
                }
                if (!finalGreenInputPath.equals(greenScreenVideoPath)) {
                    new File(finalGreenInputPath).delete();
                }
            });
        });
    }

    // 🎯 STANDARD CHROMA KEY METHOD - YouTube Tutorial के अनुसार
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
        progressDialog.setMessage("Applying chroma key...");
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

                // 🎯 YOUTUBE TUTORIAL के अनुसार EXACT FORMAT
                String chromaColor = "green"; // YouTube tutorial में exactly "green" use किया है
                float chromaSimilarity = Math.max(0.1f, similarity);
                float chromaBlend = Math.max(0.01f, blend);

                String ffmpegCmd = String.format(Locale.US,
                        "-i %s -i %s -filter_complex \"[1:v]colorkey=%s:%.2f:%.2f[ckout];[0:v][ckout]overlay\" -c:v libx264 -preset fast -crf 18 %s",
                        finalMainPath, finalGreenPath, chromaColor, chromaSimilarity, chromaBlend, finalOutputPath);

                Log.d(TAG, "🎬 YouTube Tutorial Chroma Key: " + ffmpegCmd);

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
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed - output file not created");
                                returnResult(videoPath);
                            }
                        } else {
                            String failureReason = session.getFailStackTrace();
                            Log.e(TAG, "FFmpeg failed: " + failureReason);
                            Log.e(TAG, "FFmpeg Output: " + session.getOutput());
                            Log.e(TAG, "Return Code: " + session.getReturnCode());
                            showToast("Chroma key failed - Check video formats");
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

    // 🚀 ADVANCED CHROMA KEY METHOD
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
                        "-i %s -i %s -filter_complex \"[1:v]colorkey=green:%.2f:%.2f,colorkey=#00FF40:%.2f:%.2f[ckout];[0:v][ckout]overlay\" -c:v libx264 -preset medium -crf 16 %s",
                        finalMainPath, finalGreenPath,
                        similarity, blend, // First green range
                        similarity * 0.75f, blend * 0.8f, // Second green range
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
                                showToast("✅ Advanced green screen effect applied!");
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
        applyChromaKey();
    }

    private void resetSettings() {
        similarity = 0.3f; // YouTube tutorial default
        blend = 0.01f; // YouTube tutorial default
        greenScreenVideoPath = null;
        selectedBackground = 0;
        setupSeekBars();
        updateStatus();
        updateBackgroundSelection();
        if (greenScreenVideoView != null) {
            greenScreenVideoView.setVisibility(View.GONE);
            greenScreenVideoView.stopPlayback();
        }
        resetGreenVideoPosition();
        showToast("Settings reset successfully!");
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

        if (greenScreenVideoView != null) {
            try {
                greenScreenVideoView.stopPlayback();
            } catch (Exception e) {
                Log.w(TAG, "Error stopping green screen video: " + e.getMessage());
            }
        }

        // Cleanup preview file
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "Cleaned up preview file on destroy: " + previewPath);
            }
        }

        executor.shutdownNow();
    }
}
