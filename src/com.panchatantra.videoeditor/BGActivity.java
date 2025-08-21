package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.PointF;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.GestureDetector;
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

public class BGActivity extends BaseEditActivity {

    private static final String TAG = "BGActivity";
    private static final int OVERLAY_VIDEO_REQUEST = 200;
    
    // UI Components
    private FrameLayout videoContainer;
    private VideoView backgroundVideoView;
    private VideoView greenScreenVideoView;
    private TextView tvSimilarity, tvBlend, tvBgStatus;
    private SeekBar seekBarSimilarity, seekBarBlend;
    private Button btnSelectOverlay, btnReset, btnPreview, btnApply;
    private ImageButton btnBgNone, btnBgColor1, btnBgColor2, btnBgColor3;
    
    // Chroma Key Properties
    private float chromaSimilarity = 0.1f;
    private float chromaBlend = 0.0f;
    private boolean isProcessing = false;
    
    // Touch & Gesture Properties
    private ScaleGestureDetector scaleGestureDetector;
    private GestureDetector gestureDetector;
    private float scaleFactor = 1.0f;
    private final float maxScale = 3.0f;
    private final float minScale = 0.3f;
    private PointF lastTouch = new PointF();
    private PointF startTouch = new PointF();
    
    // Video Properties
    private String backgroundVideoPath;
    private String greenScreenVideoPath;
    private String selectedBackgroundType = "none";
    private boolean isBackgroundVideoReady = false;
    private boolean isGreenScreenVideoReady = false;
    
    // Processing
    private ProgressDialog progressDialog;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String previewPath;
    
    @Override
    protected int getLayoutResId() {
        return R.layout.activity_bg;
    }
    
    @Override
    protected void initSpecificViews() {
        Log.d(TAG, "Initializing BGActivity with video: " + videoPath);
        
        // Initialize views
        initVideoViews();
        initControlViews();
        initButtons();
        
        // Validate all views
        if (!validateViews()) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }
        
        // Setup gesture detectors
        setupGestureDetectors();
        
        // Load initial video as green screen video
        greenScreenVideoPath = videoPath;
        loadGreenScreenVideo();
        
        // Update displays
        updateAllDisplays();
    }
    
    private boolean validateViews() {
        return videoContainer != null && backgroundVideoView != null && 
               greenScreenVideoView != null && tvSimilarity != null && 
               tvBlend != null && tvBgStatus != null && 
               seekBarSimilarity != null && seekBarBlend != null &&
               btnApply != null && btnReset != null && btnPreview != null;
    }
    
    private void initVideoViews() {
        videoContainer = findViewById(R.id.videoContainer);
        backgroundVideoView = findViewById(R.id.backgroundVideoView);
        greenScreenVideoView = findViewById(R.id.greenScreenVideoView);
        
        if (backgroundVideoView == null || greenScreenVideoView == null) {
            Log.e(TAG, "Video views not found in layout");
            return;
        }
        
        // Make green screen video draggable and zoomable
        greenScreenVideoView.setOnTouchListener(this::handleVideoTouch);
        
        // Initialize with default overlay size
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) greenScreenVideoView.getLayoutParams();
        if (params == null) {
            params = new FrameLayout.LayoutParams(320, 240);
        } else {
            params.width = 320;
            params.height = 240;
        }
        greenScreenVideoView.setLayoutParams(params);
    }
    
    private void initControlViews() {
        tvSimilarity = findViewById(R.id.tvSimilarity);
        tvBlend = findViewById(R.id.tvBlend);
        tvBgStatus = findViewById(R.id.tvBgStatus);
        seekBarSimilarity = findViewById(R.id.seekBarSimilarity);
        seekBarBlend = findViewById(R.id.seekBarBlend);
        
        if (seekBarSimilarity != null && seekBarBlend != null) {
            // Set initial values
            seekBarSimilarity.setMax(100);
            seekBarSimilarity.setProgress(10);
            seekBarBlend.setMax(100);
            seekBarBlend.setProgress(0);
        }
    }
    
    private void initButtons() {
        btnSelectOverlay = findViewById(R.id.btnSelectOverlay);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        btnApply = findViewById(R.id.btnApply);
        btnBgNone = findViewById(R.id.btnBgNone);
        btnBgColor1 = findViewById(R.id.btnBgColor1);
        btnBgColor2 = findViewById(R.id.btnBgColor2);
        btnBgColor3 = findViewById(R.id.btnBgColor3);
        
        updateBgStatus();
    }
    
    private void setupGestureDetectors() {
        scaleGestureDetector = new ScaleGestureDetector(this, new ScaleListener());
        gestureDetector = new GestureDetector(this, new GestureListener());
    }
    
    @Override
    protected void setupSpecificListeners() {
        // SeekBar listeners
        if (seekBarSimilarity != null) {
            seekBarSimilarity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && !isProcessing) {
                        chromaSimilarity = progress / 100.0f;
                        updateSimilarityDisplay();
                        applyRealTimePreview();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
        
        if (seekBarBlend != null) {
            seekBarBlend.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && !isProcessing) {
                        chromaBlend = progress / 100.0f;
                        updateBlendDisplay();
                        applyRealTimePreview();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
        
        // Button listeners
        if (btnSelectOverlay != null) btnSelectOverlay.setOnClickListener(v -> selectOverlayVideo());
        if (btnReset != null) btnReset.setOnClickListener(v -> resetAllSettings());
        if (btnPreview != null) btnPreview.setOnClickListener(v -> generatePreview());
        if (btnApply != null) btnApply.setOnClickListener(v -> applyChanges());
        
        // Background selection listeners
        if (btnBgNone != null) btnBgNone.setOnClickListener(v -> selectBackground("none"));
        if (btnBgColor1 != null) btnBgColor1.setOnClickListener(v -> selectBackground("red"));
        if (btnBgColor2 != null) btnBgColor2.setOnClickListener(v -> selectBackground("blue"));
        if (btnBgColor3 != null) btnBgColor3.setOnClickListener(v -> selectBackground("green"));
    }
    
    private boolean handleVideoTouch(View v, MotionEvent event) {
        if (v != greenScreenVideoView || isProcessing) return false;
        
        scaleGestureDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        
        switch (event.getAction() & MotionEvent.ACTION_MASK) {
            case MotionEvent.ACTION_DOWN:
                lastTouch.set(event.getX(), event.getY());
                startTouch.set(lastTouch);
                break;
                
            case MotionEvent.ACTION_MOVE:
                if (!scaleGestureDetector.isInProgress()) {
                    // Handle drag
                    float deltaX = event.getX() - lastTouch.x;
                    float deltaY = event.getY() - lastTouch.y;
                    
                    greenScreenVideoView.setTranslationX(greenScreenVideoView.getTranslationX() + deltaX);
                    greenScreenVideoView.setTranslationY(greenScreenVideoView.getTranslationY() + deltaY);
                    
                    lastTouch.set(event.getX(), event.getY());
                }
                break;
        }
        
        return true;
    }
    
    private void selectOverlayVideo() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, OVERLAY_VIDEO_REQUEST);
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == OVERLAY_VIDEO_REQUEST && resultCode == RESULT_OK && data != null) {
            Uri overlayUri = data.getData();
            if (overlayUri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(overlayUri, 
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    greenScreenVideoPath = overlayUri.toString();
                    loadGreenScreenVideo();
                    showToast("Green screen video selected");
                } catch (Exception e) {
                    Log.e(TAG, "Error handling overlay video selection: " + e.getMessage(), e);
                    showToast("Failed to select overlay video");
                }
            }
        }
    }
    
    private void loadGreenScreenVideo() {
        if (greenScreenVideoPath == null || greenScreenVideoView == null) return;
        
        try {
            Uri videoUri = Uri.parse(greenScreenVideoPath);
            greenScreenVideoView.setVideoURI(videoUri);
            greenScreenVideoView.setOnPreparedListener(mp -> {
                try {
                    mp.setLooping(true);
                    isGreenScreenVideoReady = true;
                    updateBgStatus();
                    Log.d(TAG, "Green screen video prepared successfully");
                } catch (Exception e) {
                    Log.e(TAG, "Error in green screen video prepared listener: " + e.getMessage(), e);
                }
            });
            
            greenScreenVideoView.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "Green screen video error: " + what + ", extra: " + extra);
                showToast("Error loading green screen video");
                isGreenScreenVideoReady = false;
                updateBgStatus();
                return true;
            });
            
        } catch (Exception e) {
            Log.e(TAG, "Error setting up green screen video: " + e.getMessage(), e);
            showToast("Failed to load green screen video");
            isGreenScreenVideoReady = false;
            updateBgStatus();
        }
    }
    
    private void selectBackground(String type) {
        selectedBackgroundType = type;
        
        if (videoContainer == null) return;
        
        try {
            switch (type) {
                case "none":
                    if (backgroundVideoView != null) backgroundVideoView.setVisibility(View.GONE);
                    videoContainer.setBackgroundColor(android.graphics.Color.TRANSPARENT);
                    break;
                    
                case "red":
                    if (backgroundVideoView != null) backgroundVideoView.setVisibility(View.GONE);
                    videoContainer.setBackgroundColor(android.graphics.Color.parseColor("#FF5722"));
                    break;
                    
                case "blue":
                    if (backgroundVideoView != null) backgroundVideoView.setVisibility(View.GONE);
                    videoContainer.setBackgroundColor(android.graphics.Color.parseColor("#2196F3"));
                    break;
                    
                case "green":
                    if (backgroundVideoView != null) backgroundVideoView.setVisibility(View.GONE);
                    videoContainer.setBackgroundColor(android.graphics.Color.parseColor("#4CAF50"));
                    break;
            }
            
            updateBgStatus();
            showToast("Background: " + type);
        } catch (Exception e) {
            Log.e(TAG, "Error selecting background: " + e.getMessage(), e);
        }
    }
    
    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }
        
        String info = String.format("Chroma Key - Similarity: %.0f%%, Blend: %.0f%%", 
            chromaSimilarity * 100, chromaBlend * 100);
        Log.d(TAG, "Real-time preview: " + info);
        // Visual feedback for real-time changes
        updateBgStatus();
    }
    
    private void generatePreview() {
        if (isProcessing) {
            showToast("Processing in progress...");
            return;
        }
        
        if (!isGreenScreenVideoReady) {
            showToast("Please select a green screen video first");
            return;
        }
        
        showToast("Generating preview with current settings...");
        
        // Start both videos synchronized
        try {
            if (isGreenScreenVideoReady && greenScreenVideoView != null) {
                greenScreenVideoView.start();
                isPlaying = true;
                if (btnPlayPause != null) {
                    btnPlayPause.setImageResource(R.drawable.ic_pause);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error generating preview: " + e.getMessage(), e);
            showToast("Error generating preview");
        }
    }
    
    private void resetAllSettings() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }
        
        try {
            // Reset chroma key settings
            chromaSimilarity = 0.1f;
            chromaBlend = 0.0f;
            if (seekBarSimilarity != null) seekBarSimilarity.setProgress(10);
            if (seekBarBlend != null) seekBarBlend.setProgress(0);
            
            // Reset transform
            scaleFactor = 1.0f;
            if (greenScreenVideoView != null) {
                greenScreenVideoView.setScaleX(1.0f);
                greenScreenVideoView.setScaleY(1.0f);
                greenScreenVideoView.setTranslationX(0);
                greenScreenVideoView.setTranslationY(0);
            }
            
            // Reset background
            selectBackground("none");
            
            updateAllDisplays();
            showToast("All settings reset");
        } catch (Exception e) {
            Log.e(TAG, "Error resetting settings: " + e.getMessage(), e);
            showToast("Error resetting settings");
        }
    }
    
    @Override
protected void applyChanges() {
    if (isProcessing) {
        showToast("Please wait, processing in progress...");
        return;
    }
    
    if (!isGreenScreenVideoReady) {
        showToast("Please select a green screen video first");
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
            
            // Build FFmpeg command with chroma key
            String command = buildFFmpegCommand(outputPath);
            
            // ✅ Check if command building failed
            if (command == null) {
                uiHandler.post(() -> {
                    if (progressDialog != null) progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Failed to build processing command");
                    returnResult(videoPath);
                });
                return;
            }
            
            Log.d(TAG, "FFmpeg command: " + command);
            
            FFmpegKit.executeAsync(command, session -> {
                uiHandler.post(() -> {
                    if (progressDialog != null) progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    
                    if (ReturnCode.isSuccess(session.getReturnCode())) {
                        File outputFile = new File(outputPath);
                        if (outputFile.exists() && outputFile.length() > 0) {
                            Log.d(TAG, "✅ Chroma key applied successfully");
                            showToast("Chroma key effect applied successfully!");
                            returnResult(outputPath);
                        } else {
                            Log.e(TAG, "Output file creation failed");
                            showToast("Processing failed");
                            returnResult(videoPath);
                        }
                    } else {
                        Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                        showToast("Failed to apply chroma key effect");
                        returnResult(videoPath);
                    }
                });
            });
            
        } catch (Exception e) {
            uiHandler.post(() -> {
                if (progressDialog != null) progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                showToast("Error: " + e.getMessage());
                Log.e(TAG, "Error in applyChanges: " + e.getMessage(), e);
                returnResult(videoPath);
            });
        }
    });
}

    
    private String buildFFmpegCommand(String outputPath) {
    StringBuilder cmd = new StringBuilder();
    
    try {
        // Input green screen video
        String inputPath = greenScreenVideoPath;
        if (greenScreenVideoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(greenScreenVideoPath);
            if (inputPath == null) {
                Log.e(TAG, "Failed to copy video to internal storage");
                return null; // Return null instead of throwing
            }
        }
        
        cmd.append("-y -i ").append(inputPath);
        
        // Build filter complex for chroma key
        cmd.append(" -vf \"chromakey=");
        cmd.append("color=green:");
        cmd.append("similarity=").append(chromaSimilarity).append(":");
        cmd.append("blend=").append(chromaBlend);
        
        // Apply scaling if needed
        if (scaleFactor != 1.0f) {
            float newWidth = 640 * scaleFactor;
            float newHeight = 480 * scaleFactor;
            cmd.append(",scale=").append((int)newWidth).append(":").append((int)newHeight);
        }
        
        cmd.append("\"");
        
        // Output settings
        cmd.append(" -c:a copy ").append(outputPath);
        
        return cmd.toString();
        
    } catch (Exception e) {
        Log.e(TAG, "Error building FFmpeg command: " + e.getMessage(), e);
        return null; // ✅ Return null instead of throwing
    }
}

    
    // Gesture Listeners
    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            scaleFactor *= detector.getScaleFactor();
            scaleFactor = Math.max(minScale, Math.min(scaleFactor, maxScale));
            
            if (greenScreenVideoView != null) {
                greenScreenVideoView.setScaleX(scaleFactor);
                greenScreenVideoView.setScaleY(scaleFactor);
            }
            
            showToast(String.format("Scale: %.1fx", scaleFactor));
            return true;
        }
    }
    
    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onDoubleTap(MotionEvent e) {
            // Reset to center and normal size
            scaleFactor = 1.0f;
            if (greenScreenVideoView != null) {
                greenScreenVideoView.setScaleX(1.0f);
                greenScreenVideoView.setScaleY(1.0f);
                greenScreenVideoView.setTranslationX(0);
                greenScreenVideoView.setTranslationY(0);
            }
            showToast("Video reset to center");
            return true;
        }
    }
    
    // Update Display Methods
    private void updateAllDisplays() {
        updateSimilarityDisplay();
        updateBlendDisplay();
        updateBgStatus();
    }
    
    private void updateSimilarityDisplay() {
        if (tvSimilarity != null) {
            tvSimilarity.setText(String.format("Similarity: %.0f%%", chromaSimilarity * 100));
        }
    }
    
    private void updateBlendDisplay() {
        if (tvBlend != null) {
            tvBlend.setText(String.format("Blend: %.0f%%", chromaBlend * 100));
        }
    }
    
    private void updateBgStatus() {
        if (tvBgStatus != null) {
            StringBuilder status = new StringBuilder("Status: ");
            if (isGreenScreenVideoReady) {
                status.append("Green screen ready • ");
            }
            status.append("Background: ").append(selectedBackgroundType);
            tvBgStatus.setText(status.toString());
        }
    }
    
    private void setButtonsEnabled(boolean enabled) {
        if (btnReset != null) btnReset.setEnabled(enabled);
        if (btnPreview != null) btnPreview.setEnabled(enabled);
        if (btnApply != null) btnApply.setEnabled(enabled);
        if (btnBack != null) btnBack.setEnabled(enabled);
        if (btnSelectOverlay != null) btnSelectOverlay.setEnabled(enabled);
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
        
        if (executor != null && !executor.isShutdown()) {
            executor.shutdownNow();
        }
        
        Log.d(TAG, "BGActivity destroyed successfully");
    }
}
