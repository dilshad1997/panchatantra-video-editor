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
import java.util.List;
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
    
    // 🔧 NEW: Performance monitoring
    private long operationStartTime;

    // 🔧 NEW: Enhanced Chroma Key Colors
    private enum ChromaKeyColor {
        GREEN(0x00ff00, "Green"),
        BLUE(0x0000ff, "Blue"), 
        RED(0xff0000, "Red"),
        MAGENTA(0xff00ff, "Magenta");
        
        public final int color;
        public final String name;
        
        ChromaKeyColor(int color, String name) {
            this.color = color;
            this.name = name;
        }
    }

    private ChromaKeyColor selectedChromaColor = ChromaKeyColor.GREEN;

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
        
        // 🔧 NEW: Optimize memory on start
        optimizeMemoryUsage();
    }

    @Override
    protected void setupSpecificListeners() {
        btnSelectGreenVideo.setOnClickListener(v -> selectGreenScreenVideo());
        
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

        // Real-time parameter adjustment with smart suggestions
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
            public void onStopTrackingTouch(SeekBar seekBar) {
                // 🔧 NEW: Auto-suggest when user stops adjusting
                if (greenScreenVideoPath != null) {
                    showToast("💡 Tip: Use Preview to test current settings");
                }
            }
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

    // 🔧 NEW: Memory Optimization
    private void optimizeMemoryUsage() {
        try {
            // Force garbage collection before heavy operations
            System.gc();
            
            // Check available memory
            long maxMemory = Runtime.getRuntime().maxMemory();
            long usedMemory = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
            long availableMemory = maxMemory - usedMemory;
            
            Log.d(TAG, "Memory Status - Max: " + (maxMemory / 1024 / 1024) + "MB, " +
                      "Used: " + (usedMemory / 1024 / 1024) + "MB, " +
                      "Available: " + (availableMemory / 1024 / 1024) + "MB");
            
            if (availableMemory < 100 * 1024 * 1024) { // Less than 100MB
                Log.w(TAG, "⚠️ Low memory detected");
                showToast("⚠️ Low memory detected - processing may be slower");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error checking memory: " + e.getMessage());
        }
    }

    // 🔧 NEW: Enhanced Validation
    private boolean validateInputs() {
        if (!isVideoReady) {
            showToast("❌ Main video not ready");
            return false;
        }
        
        if (greenScreenVideoPath == null) {
            showToast("❌ Please select green screen video first");
            return false;
        }
        
        // Validate file accessibility
        try {
            if (videoPath.startsWith("content://")) {
                try (java.io.InputStream stream = getContentResolver().openInputStream(Uri.parse(videoPath))) {
                    if (stream == null) throw new Exception("Cannot open main video stream");
                }
            } else {
                File mainFile = new File(videoPath.startsWith("file://") ? 
                    videoPath.substring(7) : videoPath);
                if (!mainFile.exists() || !mainFile.canRead()) {
                    throw new Exception("Main video file not accessible");
                }
            }
            
            if (greenScreenVideoPath.startsWith("content://")) {
                try (java.io.InputStream stream = getContentResolver().openInputStream(Uri.parse(greenScreenVideoPath))) {
                    if (stream == null) throw new Exception("Cannot open green screen video stream");
                }
            } else {
                File greenFile = new File(greenScreenVideoPath.startsWith("file://") ? 
                    greenScreenVideoPath.substring(7) : greenScreenVideoPath);
                if (!greenFile.exists() || !greenFile.canRead()) {
                    throw new Exception("Green screen video file not accessible");
                }
            }
            
            Log.d(TAG, "✅ Input validation passed");
            return true;
            
        } catch (Exception e) {
            Log.e(TAG, "❌ File validation failed: " + e.getMessage());
            showToast("❌ Cannot access video files: " + e.getMessage());
            return false;
        }
    }

    // 🔧 NEW: Improved FFmpeg Command Builder
    private String buildChromaKeyCommand(String mainPath, String greenPath, String outputPath, 
                                       boolean isPreview, boolean isAdvanced) {
        StringBuilder cmd = new StringBuilder();
        cmd.append(String.format("-y -i %s -i %s -filter_complex ", mainPath, greenPath));
        
        if (isAdvanced) {
            // Multi-pass chroma key for better edge detection
            cmd.append(String.format(
                "[1:v]colorkey=0x%06x:%.3f:%.3f,colorkey=0x%06x:%.3f:%.3f," +
                "despill=0x%06x:%.3f:%.3f[ckout];[0:v][ckout]overlay[out]",
                selectedChromaColor.color, similarity, blend,
                selectedChromaColor.color + 0x202020, similarity * 0.8f, blend * 0.9f,
                selectedChromaColor.color, similarity * 0.6f, blend * 1.2f
            ));
        } else {
            // Standard chroma key
            cmd.append(String.format(
                "[1:v]colorkey=0x%06x:%.3f:%.3f[ckout];[0:v][ckout]overlay[out]",
                selectedChromaColor.color, similarity, blend
            ));
        }
        
        cmd.append(" -map [out]");
        
        if (isPreview) {
            cmd.append(" -t 8 -c:v libx264 -preset ultrafast -crf 28 -an");
        } else {
            cmd.append(" -c:v libx264 -preset medium -crf 20 -c:a copy");
        }
        
        cmd.append(" ").append(outputPath);
        return cmd.toString();
    }

    // 🔧 NEW: Progress Callback for FFmpeg
    private void executeFFmpegWithProgress(String command, String operation, 
                                         Runnable onSuccess, Runnable onFailure) {
        startPerformanceMonitoring(operation);
        
        FFmpegKit.executeAsync(command, session -> {
            endPerformanceMonitoring(operation);
            
            uiHandler.post(() -> {
                if (progressDialog != null) progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                
                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    Log.d(TAG, "✅ " + operation + " completed successfully");
                    onSuccess.run();
                } else {
                    Log.e(TAG, "❌ " + operation + " failed: " + session.getFailStackTrace());
                    onFailure.run();
                }
            });
        }, null, statistics -> {
            // Update progress based on time processed
            if (statistics != null) {
                long timeInMilliseconds = statistics.getTime();
                uiHandler.post(() -> {
                    if (progressDialog != null) {
                        progressDialog.setMessage(operation + "... " + (timeInMilliseconds / 1000) + "s");
                    }
                });
            }
        });
    }

    // 🔧 UPDATED: Real-time preview with enhanced validation
    @Override
    protected void applyRealTimePreview() {
        if (!validateInputs()) return;

        optimizeMemoryUsage();
        showToast("🎬 Generating enhanced preview...");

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

        // Build enhanced command
        String ffmpegCmd = buildChromaKeyCommand(finalMainPath, finalGreenPath, 
                                               finalPreviewPath, true, false);

        Log.d(TAG, "🎬 Enhanced Preview Command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executeFFmpegWithProgress(ffmpegCmd, "Preview Generation",
            () -> {
                // Success
                File previewFile = new File(finalPreviewPath);
                if (previewFile.exists() && previewFile.length() > 0) {
                    Log.d(TAG, "✅ Preview generated: " + previewFile.length() + " bytes");
                    
                    try {
                        videoView.stopPlayback();
                        videoView.setVideoPath(finalPreviewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        
                        showToast("✅ Preview ready! Adjust settings if needed");
                    } catch (Exception e) {
                        Log.e(TAG, "❌ Error loading preview: " + e.getMessage(), e);
                        showToast("❌ Error loading preview");
                    }
                } else {
                    showToast("❌ Preview generation failed - file not created");
                }
                
                cleanupTempFiles(finalMainPath, finalGreenPath);
            },
            () -> {
                // Failure
                showToast("❌ Preview generation failed");
                cleanupTempFiles(finalMainPath, finalGreenPath);
            }
        );
    }

    // 🔧 UPDATED: Main apply function with enhanced features
    @Override
    protected void applyChanges() {
        if (!validateInputs()) return;

        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        optimizeMemoryUsage();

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

                // Build enhanced command
                String ffmpegCmd = buildChromaKeyCommand(finalMainPath, finalGreenPath, 
                                                       finalOutputPath, false, false);

                Log.d(TAG, "🎬 Final chroma key command: " + ffmpegCmd);

                executeFFmpegWithProgress(ffmpegCmd, "Chroma Key Processing",
                    () -> {
                        // Success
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
                        
                        cleanupTempFiles(finalMainPath, finalGreenPath);
                    },
                    () -> {
                        // Failure
                        showToast("❌ Failed to apply chroma key");
                        returnResult(videoPath);
                        cleanupTempFiles(finalMainPath, finalGreenPath);
                    }
                );

            } catch (Exception e) {
                recoverFromError("Chroma Key Processing", e);
            }
        });
    }

    // 🔧 UPDATED: Advanced chroma key with multi-pass processing
    private void applyAdvancedChromaKey() {
        if (!validateInputs()) return;

        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        optimizeMemoryUsage();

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

                // Build advanced command with multi-pass processing
                String ffmpegCmd = buildChromaKeyCommand(finalMainPath, finalGreenPath, 
                                                       finalOutputPath, false, true);

                Log.d(TAG, "🚀 Advanced chroma key command: " + ffmpegCmd);

                executeFFmpegWithProgress(ffmpegCmd, "Advanced Chroma Key Processing",
                    () -> {
                        // Success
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
                        
                        cleanupTempFiles(finalMainPath, finalGreenPath);
                    },
                    () -> {
                        // Failure
                        showToast("❌ Advanced chroma key failed");
                        returnResult(videoPath);
                        cleanupTempFiles(finalMainPath, finalGreenPath);
                    }
                );

            } catch (Exception e) {
                recoverFromError("Advanced Chroma Key Processing", e);
            }
        });
    }

    // 🔧 NEW: Smart Parameter Suggestions
    private void suggestOptimalParameters() {
        if (greenScreenVideoPath == null) return;

        float suggestedSimilarity = 0.3f;
        float suggestedBlend = 0.1f;
        
        // Adjust based on selected chroma color
        switch (selectedChromaColor) {
            case BLUE:
                suggestedSimilarity = 0.25f;
                suggestedBlend = 0.08f;
                break;
            case RED:
                suggestedSimilarity = 0.35f;
                suggestedBlend = 0.12f;
                break;
            case MAGENTA:
                suggestedSimilarity = 0.28f;
                suggestedBlend = 0.09f;
                break;
            default: // GREEN
                suggestedSimilarity = 0.3f;
                suggestedBlend = 0.1f;
                break;
        }
        
        // Update UI with suggestions
        similarity = suggestedSimilarity;
        blend = suggestedBlend;
        setupSeekBars();
        
        showToast("🎯 Optimal parameters applied for " + selectedChromaColor.name + " screen");
    }

    // 🔧 NEW: Enhanced Error Recovery
    private void recoverFromError(String operation, Exception error) {
        Log.e(TAG, "❌ Error in " + operation + ": " + error.getMessage(), error);
        
        uiHandler.post(() -> {
            if (progressDialog != null) progressDialog.dismiss();
            isProcessing = false;
            setButtonsEnabled(true);
            
            // Provide specific recovery actions based on error type
            String errorMessage = error.getMessage().toLowerCase();
            
            if (errorMessage.contains("memory") || errorMessage.contains("outofmemory")) {
                showToast("❌ Memory error - try reducing video quality or restarting app");
                optimizeMemoryUsage();
            } else if (errorMessage.contains("permission") || errorMessage.contains("access")) {
                showToast("❌ File access error - please check permissions");
            } else if (errorMessage.contains("codec") || errorMessage.contains("format")) {
                showToast("❌ Video format error - try a different video file");
            } else {
                showToast("❌ " + operation + " failed: " + error.getMessage());
            }
        });
    }

    // 🔧 NEW: Performance Monitoring
    private void startPerformanceMonitoring(String operation) {
        operationStartTime = System.currentTimeMillis();
        Log.d(TAG, "🚀 Starting " + operation);
    }

    private void endPerformanceMonitoring(String operation) {
        long duration = System.currentTimeMillis() - operationStartTime;
        Log.d(TAG, "⏱️ " + operation + " completed in " + duration + "ms");
        
        if (duration > 30000) { // More than 30 seconds
            Log.w(TAG, "⚠️ Slow operation detected: " + operation + " took " + (duration/1000) + "s");
        }
    }

    // 🔧 ENHANCED: Touch handling with better performance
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
                selectedChromaColor = ChromaKeyColor.RED;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFFFF5722);
                suggestOptimalParameters();
            });
        }

        if (btnBgColor2 != null) {
            btnBgColor2.setOnClickListener(v -> {
                selectedBackground = 2;
                selectedChromaColor = ChromaKeyColor.BLUE;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFF2196F3);
                suggestOptimalParameters();
            });
        }

        if (btnBgColor3 != null) {
            btnBgColor3.setOnClickListener(v -> {
                selectedBackground = 3;
                selectedChromaColor = ChromaKeyColor.GREEN;
                updateBackgroundSelection();
                videoContainer.setBackgroundColor(0xFF4CAF50);
                suggestOptimalParameters();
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
                    suggestOptimalParameters(); // Auto-suggest optimal settings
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
                    showToast("✅ Green screen overlay ready! Touch to move/resize");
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
            tvStatus.setText("✅ Green screen overlay loaded • Ready for " + selectedChromaColor.name + " screen removal!");
        } else {
            tvStatus.setText("Select green screen video to continue");
        }
    }

    private void resetSettings() {
        similarity = 0.3f;
        blend = 0.1f;
        greenScreenVideoPath = null;
        selectedBackground = 0;
        selectedChromaColor = ChromaKeyColor.GREEN;
        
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
