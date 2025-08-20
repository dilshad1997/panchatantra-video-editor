package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.media.MediaPlayer;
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
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.annotation.NonNull;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;
import com.panchatantra.videoeditor.utils.VideoUtils;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BGActivity extends BaseEditActivity {
    
    private static final String TAG = "BGActivity";
    
    // UI Components
    private VideoView backgroundVideoView;
    private VideoView greenScreenVideoView;
    private TextView tvSimilarity, tvBlend, tvBgStatus;
    private SeekBar seekBarSimilarity, seekBarBlend;
    private LinearLayout bgSelectContainer;
    private Button btnReset, btnPreview, btnApply;
    private Button btnBgNone, btnBgColor1, btnBgColor2, btnBgColor3, btnBgImage;
    private FrameLayout videoContainer, overlayContainer;
    
    // Chroma Key Properties
    private float chromaSimilarity = 0.1f;
    private float chromaBlend = 0.0f;
    private boolean isProcessing = false;
    
    // Touch & Gesture Properties
    private ScaleGestureDetector scaleGestureDetector;
    private GestureDetector gestureDetector;
    private float scaleFactor = 1.0f;
    private float maxScale = 3.0f;
    private float minScale = 0.3f;
    private PointF lastTouch = new PointF();
    private PointF startTouch = new PointF();
    private Matrix transformMatrix = new Matrix();
    
    // Video Properties
    private String backgroundVideoPath;
    private String greenScreenVideoPath;
    private String selectedBackgroundType = "none";
    private boolean isBackgroundVideoReady = false;
    private boolean isGreenScreenVideoReady = false;
    
    // Processing
    private ProgressDialog progressDialog;
    private ExecutorService processingExecutor;
    private Handler uiHandler;
    
    @Override
    protected int getLayoutResId() {
        return R.layout.activity_bg;
    }
    
    @Override
    protected void initSpecificViews() {
        Log.d(TAG, "Initializing BGActivity with video: " + videoPath);
        
        // Initialize executors
        processingExecutor = Executors.newSingleThreadExecutor();
        uiHandler = new Handler(Looper.getMainLooper());
        
        // Initialize views
        initVideoViews();
        initControlViews();
        initBackgroundSelection();
        
        // Setup gesture detectors
        setupGestureDetectors();
        
        // Load initial video as green screen video
        greenScreenVideoPath = videoPath;
        loadGreenScreenVideo();
        
        // Update displays
        updateAllDisplays();
    }
    
    private void initVideoViews() {
        videoContainer = findViewById(R.id.videoContainer);
        overlayContainer = findViewById(R.id.overlayContainer);
        
        backgroundVideoView = findViewById(R.id.backgroundVideoView);
        greenScreenVideoView = findViewById(R.id.greenScreenVideoView);
        
        if (backgroundVideoView == null || greenScreenVideoView == null) {
            Log.e(TAG, "Video views not found in layout");
            showToast("Error: Video views missing");
            finish();
            return;
        }
        
        // Make green screen video draggable and zoomable
        greenScreenVideoView.setOnTouchListener(this::handleVideoTouch);
        
        // Initialize with default overlay size (quarter screen)
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) greenScreenVideoView.getLayoutParams();
        params.width = 400;  // dp
        params.height = 300; // dp
        greenScreenVideoView.setLayoutParams(params);
    }
    
    private void initControlViews() {
        tvSimilarity = findViewById(R.id.tvSimilarity);
        tvBlend = findViewById(R.id.tvBlend);
        tvBgStatus = findViewById(R.id.tvBgStatus);
        seekBarSimilarity = findViewById(R.id.seekBarSimilarity);
        seekBarBlend = findViewById(R.id.seekBarBlend);
        
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        btnApply = findViewById(R.id.btnApply);
        
        // Validate required views
        if (tvSimilarity == null || seekBarSimilarity == null || btnApply == null) {
            Log.e(TAG, "Required control views not found");
            showToast("Error: Control views missing");
            finish();
            return;
        }
    }
    
    private void initBackgroundSelection() {
        bgSelectContainer = findViewById(R.id.bgSelectContainer);
        btnBgNone = findViewById(R.id.btnBgNone);
        btnBgColor1 = findViewById(R.id.btnBgColor1);
        btnBgColor2 = findViewById(R.id.btnBgColor2);
        btnBgColor3 = findViewById(R.id.btnBgColor3);
        btnBgImage = findViewById(R.id.btnBgImage);
        
        if (bgSelectContainer == null || btnBgNone == null) {
            Log.e(TAG, "Background selection views not found");
            showToast("Error: Background selection missing");
            finish();
        }
    }
    
    private void setupGestureDetectors() {
        scaleGestureDetector = new ScaleGestureDetector(this, new ScaleListener());
        gestureDetector = new GestureDetector(this, new GestureListener());
    }
    
    @Override
    protected void setupSpecificListeners() {
        // SeekBar listeners
        seekBarSimilarity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    chromaSimilarity = progress / 100.0f;
                    updateSimilarityDisplay();
                    applyRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        seekBarBlend.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    chromaBlend = progress / 100.0f;
                    updateBlendDisplay();
                    applyRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        // Button listeners
        btnReset.setOnClickListener(v -> resetAllSettings());
        btnPreview.setOnClickListener(v -> generatePreview());
        btnApply.setOnClickListener(v -> applyChanges());
        
        // Background selection listeners
        btnBgNone.setOnClickListener(v -> selectBackground("none"));
        btnBgColor1.setOnClickListener(v -> selectBackground("red"));
        btnBgColor2.setOnClickListener(v -> selectBackground("blue"));
        btnBgColor3.setOnClickListener(v -> selectBackground("green"));
        btnBgImage.setOnClickListener(v -> selectBackgroundImage());
    }
    
    private boolean handleVideoTouch(View v, MotionEvent event) {
        if (v != greenScreenVideoView) return false;
        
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
    
    private void loadGreenScreenVideo() {
        if (greenScreenVideoPath == null) return;
        
        try {
            Uri videoUri;
            if (greenScreenVideoPath.startsWith("content://")) {
                videoUri = Uri.parse(greenScreenVideoPath);
            } else {
                File videoFile = new File(greenScreenVideoPath.startsWith("file://") ? 
                    greenScreenVideoPath.substring(7) : greenScreenVideoPath);
                videoUri = Uri.fromFile(videoFile);
            }
            
            greenScreenVideoView.setVideoURI(videoUri);
            greenScreenVideoView.setOnPreparedListener(mp -> {
                mp.setLooping(true);
                isGreenScreenVideoReady = true;
                Log.d(TAG, "Green screen video prepared");
                updateVideoInfo();
            });
            
            greenScreenVideoView.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "Green screen video error: " + what);
                showToast("Error loading green screen video");
                return true;
            });
            
        } catch (Exception e) {
            Log.e(TAG, "Error setting up green screen video: " + e.getMessage(), e);
            showToast("Failed to load green screen video");
        }
    }
    
    private void selectBackground(String type) {
        selectedBackgroundType = type;
        
        switch (type) {
            case "none":
                backgroundVideoView.setVisibility(View.GONE);
                videoContainer.setBackgroundColor(Color.TRANSPARENT);
                break;
                
            case "red":
                backgroundVideoView.setVisibility(View.GONE);
                videoContainer.setBackgroundColor(Color.parseColor("#FF5722"));
                break;
                
            case "blue":
                backgroundVideoView.setVisibility(View.GONE);
                videoContainer.setBackgroundColor(Color.parseColor("#2196F3"));
                break;
                
            case "green":
                backgroundVideoView.setVisibility(View.GONE);
                videoContainer.setBackgroundColor(Color.parseColor("#4CAF50"));
                break;
                
            default:
                backgroundVideoView.setVisibility(View.VISIBLE);
                videoContainer.setBackgroundColor(Color.BLACK);
                break;
        }
        
        updateBackgroundStatus();
        showToast("Background: " + type);
    }
    
    private void selectBackgroundImage() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, 200);
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == 200 && resultCode == RESULT_OK && data != null) {
            Uri backgroundUri = data.getData();
            if (backgroundUri != null) {
                backgroundVideoPath = backgroundUri.toString();
                loadBackgroundVideo();
            }
        }
    }
    
    private void loadBackgroundVideo() {
        if (backgroundVideoPath == null) return;
        
        try {
            Uri videoUri = Uri.parse(backgroundVideoPath);
            backgroundVideoView.setVideoURI(videoUri);
            backgroundVideoView.setOnPreparedListener(mp -> {
                mp.setLooping(true);
                isBackgroundVideoReady = true;
                backgroundVideoView.setVisibility(View.VISIBLE);
                videoContainer.setBackgroundColor(Color.BLACK);
                selectedBackgroundType = "video";
                updateBackgroundStatus();
                Log.d(TAG, "Background video prepared");
            });
            
        } catch (Exception e) {
            Log.e(TAG, "Error loading background video: " + e.getMessage(), e);
            showToast("Failed to load background video");
        }
    }
    
    @Override
    protected void applyRealTimePreview() {
        // Visual feedback for real-time chroma key preview
        String info = String.format("Chroma Key - Similarity: %.0f%%, Blend: %.0f%%", 
            chromaSimilarity * 100, chromaBlend * 100);
        updateBackgroundStatus();
        Log.d(TAG, "Real-time preview: " + info);
    }
    
    private void generatePreview() {
        if (isProcessing) {
            showToast("Processing in progress...");
            return;
        }
        
        showToast("Generating preview with current settings...");
        // Apply current zoom and position to green screen video
        applyTransformToVideo();
        
        // Start both videos synchronized
        if (isBackgroundVideoReady && selectedBackgroundType.equals("video")) {
            backgroundVideoView.start();
        }
        
        if (isGreenScreenVideoReady) {
            greenScreenVideoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
    }
    
    private void resetAllSettings() {
        // Reset chroma key settings
        chromaSimilarity = 0.1f;
        chromaBlend = 0.0f;
        seekBarSimilarity.setProgress(10);
        seekBarBlend.setProgress(0);
        
        // Reset transform
        scaleFactor = 1.0f;
        greenScreenVideoView.setScaleX(1.0f);
        greenScreenVideoView.setScaleY(1.0f);
        greenScreenVideoView.setTranslationX(0);
        greenScreenVideoView.setTranslationY(0);
        
        // Reset background
        selectBackground("none");
        
        updateAllDisplays();
        showToast("All settings reset");
    }
    
    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }
        
        if (!isGreenScreenVideoReady) {
            showToast("Green screen video not ready");
            return;
        }
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying chroma key effect...");
        progressDialog.setCancelable(false);
        progressDialog.show();
        
        processingExecutor.execute(() -> {
            try {
                String outputPath = generateOutputPath("chroma_keyed");
                
                // Build FFmpeg command with chroma key and overlay
                String command = buildFFmpegCommand(outputPath);
                
                Log.d(TAG, "FFmpeg command: " + command);
                
                FFmpegKit.executeAsync(command, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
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
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Error: " + e.getMessage());
                    Log.e(TAG, "Error in applyChanges: " + e.getMessage(), e);
                });
            }
        });
    }
    
    private String buildFFmpegCommand(String outputPath) {
        StringBuilder cmd = new StringBuilder();
        
        // Input green screen video
        String inputPath = greenScreenVideoPath;
        if (greenScreenVideoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(greenScreenVideoPath);
        }
        
        cmd.append("-i ").append(inputPath);
        
        // Add background if selected
        if (selectedBackgroundType.equals("video") && backgroundVideoPath != null) {
            String bgPath = backgroundVideoPath;
            if (backgroundVideoPath.startsWith("content://")) {
                bgPath = copyVideoToInternalStorage(backgroundVideoPath);
            }
            cmd.append(" -i ").append(bgPath);
        }
        
        // Build filter complex for chroma key and overlay
        cmd.append(" -filter_complex \"");
        
        // Chroma key on green screen video
        cmd.append("[0:v]chromakey=");
        cmd.append("color=green:");
        cmd.append("similarity=").append(chromaSimilarity).append(":");
        cmd.append("blend=").append(chromaBlend);
        
        // Apply scaling and positioning
        if (scaleFactor != 1.0f) {
            float newWidth = 640 * scaleFactor;  // Base width
            float newHeight = 480 * scaleFactor; // Base height
            cmd.append(",scale=").append((int)newWidth).append(":").append((int)newHeight);
        }
        
        cmd.append("[keyed];");
        
        // Overlay on background
        if (selectedBackgroundType.equals("video")) {
            cmd.append("[1:v][keyed]overlay=");
        } else {
            // Create solid color background
            String bgColor = "black";
            switch (selectedBackgroundType) {
                case "red": bgColor = "red"; break;
                case "blue": bgColor = "blue"; break;
                case "green": bgColor = "green"; break;
            }
            cmd.append("color=").append(bgColor).append(":size=1280x720[bg];");
            cmd.append("[bg][keyed]overlay=");
        }
        
        // Calculate overlay position (center by default)
        float overlayX = (1280 - 640 * scaleFactor) / 2 + greenScreenVideoView.getTranslationX();
        float overlayY = (720 - 480 * scaleFactor) / 2 + greenScreenVideoView.getTranslationY();
        
        cmd.append((int)overlayX).append(":").append((int)overlayY);
        cmd.append("\"");
        
        // Output settings
        cmd.append(" -c:a copy -y ").append(outputPath);
        
        return cmd.toString();
    }
    
    private void applyTransformToVideo() {
        // Apply current transformation to video view
        greenScreenVideoView.setScaleX(scaleFactor);
        greenScreenVideoView.setScaleY(scaleFactor);
    }
    
    // Gesture Listeners
    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            scaleFactor *= detector.getScaleFactor();
            scaleFactor = Math.max(minScale, Math.min(scaleFactor, maxScale));
            
            greenScreenVideoView.setScaleX(scaleFactor);
            greenScreenVideoView.setScaleY(scaleFactor);
            
            showToast(String.format("Scale: %.1fx", scaleFactor));
            return true;
        }
    }
    
    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onDoubleTap(MotionEvent e) {
            // Reset to center and normal size
            scaleFactor = 1.0f;
            greenScreenVideoView.setScaleX(1.0f);
            greenScreenVideoView.setScaleY(1.0f);
            greenScreenVideoView.setTranslationX(0);
            greenScreenVideoView.setTranslationY(0);
            showToast("Video reset to center");
            return true;
        }
    }
    
    // Update Display Methods
    private void updateAllDisplays() {
        updateSimilarityDisplay();
        updateBlendDisplay();
        updateBackgroundStatus();
    }
    
    private void updateSimilarityDisplay() {
        tvSimilarity.setText(String.format("Similarity: %.0f%%", chromaSimilarity * 100));
    }
    
    private void updateBlendDisplay() {
        tvBlend.setText(String.format("Blend: %.0f%%", chromaBlend * 100));
    }
    
    private void updateBackgroundStatus() {
        String status = "Background: " + selectedBackgroundType;
        if (selectedBackgroundType.equals("video") && backgroundVideoPath != null) {
            status += " (video loaded)";
        }
        tvBgStatus.setText(status);
    }
    
    private void updateVideoInfo() {
        if (greenScreenVideoPath != null) {
            VideoUtils.VideoInfo info = VideoUtils.getVideoInfo(this, greenScreenVideoPath);
            if (info.isValid) {
                String videoInfo = String.format("Green Screen: %dx%d • %s", 
                    info.width, info.height, VideoUtils.formatTime(info.duration));
                Log.d(TAG, "Video info: " + videoInfo);
            }
        }
    }
    
    private void setButtonsEnabled(boolean enabled) {
        btnReset.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        
        btnBgNone.setEnabled(enabled);
        btnBgColor1.setEnabled(enabled);
        btnBgColor2.setEnabled(enabled);
        btnBgColor3.setEnabled(enabled);
        btnBgImage.setEnabled(enabled);
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        if (processingExecutor != null && !processingExecutor.isShutdown()) {
            processingExecutor.shutdownNow();
        }
        
        Log.d(TAG, "BGActivity destroyed");
    }
}
