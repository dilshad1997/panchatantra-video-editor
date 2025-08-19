package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
// Media3 के सही imports ✅
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;


import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CropActivity extends BaseEditActivity {
    private static final String TAG = "CropActivity";
    
    // UI Components - Updated with ExoPlayer
    private PlayerView playerView;
    private ExoPlayer exoPlayer;
    private SeekBar cropTopSeekBar, cropBottomSeekBar, cropLeftSeekBar, cropRightSeekBar;
    private TextView tvCropInfo, tvAspectRatio, tvResolution;
    private Button btnApply, btnReset, btnPresetSquare, btnPreset169, btnPreset43, btnPresetPortrait;
    private LinearLayout presetContainer;
    private RelativeLayout videoContainer;
    private View cropOverlay;
    private Switch switchPreview;
    
    // Crop values
    private int cropTop = 0, cropBottom = 0, cropLeft = 0, cropRight = 0;
    private int originalWidth = 1920, originalHeight = 1080; // Default values
    private int croppedWidth = 0, croppedHeight = 0;
    
    // Processing and preview
    private Handler previewHandler;
    private ProgressDialog progressDialog;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean isRealTimePreview = true;
    private boolean isProcessing = false;
    private String previewPath;
    private String tempInputPath;
    
    // Preset ratios
    private static final float RATIO_SQUARE = 1.0f;
    private static final float RATIO_16_9 = 16.0f / 9.0f;
    private static final float RATIO_4_3 = 4.0f / 3.0f;
    private static final float RATIO_PORTRAIT = 9.0f / 16.0f;

    @Override
    protected int getLayoutResId() { 
        return R.layout.activity_crop; 
    }

    @Override
    protected void initSpecificViews() {
        initCropControls();
        initPresetButtons();
        initExoPlayer();
        setupSeekBars();
        updateCropInfo();
        
        previewHandler = new Handler(Looper.getMainLooper());
        
        // Get video dimensions after ExoPlayer is ready
        setupVideoDimensionDetection();
    }

    private void initCropControls() {
        cropTopSeekBar = findViewById(R.id.cropTopSeekBar);
        cropBottomSeekBar = findViewById(R.id.cropBottomSeekBar);
        cropLeftSeekBar = findViewById(R.id.cropLeftSeekBar);
        cropRightSeekBar = findViewById(R.id.cropRightSeekBar);
        tvCropInfo = findViewById(R.id.tvCropInfo);
        tvAspectRatio = findViewById(R.id.tvAspectRatio);
        tvResolution = findViewById(R.id.tvResolution);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        switchPreview = findViewById(R.id.switchPreview);
        
        // Set initial switch state
        switchPreview.setChecked(true);
        switchPreview.setOnCheckedChangeListener((buttonView, isChecked) -> {
            isRealTimePreview = isChecked;
            showToast(isChecked ? "Real-time preview enabled" : "Real-time preview disabled");
        });
    }

    private void initPresetButtons() {
        presetContainer = findViewById(R.id.presetContainer);
        btnPresetSquare = findViewById(R.id.btnPresetSquare);
        btnPreset169 = findViewById(R.id.btnPreset169);
        btnPreset43 = findViewById(R.id.btnPreset43);
        btnPresetPortrait = findViewById(R.id.btnPresetPortrait);
    }

    private void initExoPlayer() {
        // Replace VideoView with ExoPlayer
        videoContainer = findViewById(R.id.videoPlayerContainer);
        
        // Remove existing VideoView if present
        if (videoView != null) {
            ((ViewGroup) videoView.getParent()).removeView(videoView);
        }
        
        // Create PlayerView for ExoPlayer
        playerView = new PlayerView(this);
        playerView.setId(R.id.videoView); // Keep same ID for compatibility
        
        // Set layout params to center the video
        RelativeLayout.LayoutParams playerParams = new RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT
        );
        playerParams.addRule(RelativeLayout.CENTER_IN_PARENT);
        playerView.setLayoutParams(playerParams);
        
        // Configure player view settings
        playerView.setUseController(true);
        playerView.setControllerAutoShow(false);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        
        // Add to container
        videoContainer.addView(playerView, 0);
        
        // Initialize ExoPlayer
        exoPlayer = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(exoPlayer);
        
        // Set up player listener
        exoPlayer.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    isVideoReady = true;
                    onVideoPrepared();
                    Log.d(TAG, "ExoPlayer ready");
                }
            }
        });
        
        // Load video
        loadVideoInExoPlayer();
    }

    private void loadVideoInExoPlayer() {
        if (videoPath != null) {
            Uri videoUri;
            if (videoPath.startsWith("content://")) {
                videoUri = Uri.parse(videoPath);
            } else {
                videoUri = Uri.fromFile(new File(videoPath));
            }
            
            MediaItem mediaItem = MediaItem.fromUri(videoUri);
            exoPlayer.setMediaItem(mediaItem);
            exoPlayer.prepare();
            exoPlayer.setPlayWhenReady(true);
            exoPlayer.setRepeatMode(Player.REPEAT_MODE_ALL);
            
            Log.d(TAG, "Video loaded in ExoPlayer: " + videoPath);
        }
    }

    private void setupVideoDimensionDetection() {
        // Use a runnable to detect video dimensions after ExoPlayer is ready
        previewHandler.postDelayed(() -> {
            try {
                if (exoPlayer != null && exoPlayer.getVideoFormat() != null) {
                    originalWidth = exoPlayer.getVideoFormat().width;
                    originalHeight = exoPlayer.getVideoFormat().height;
                } else {
                    // Fallback: Try to get dimensions from MediaMetadataRetriever
                    android.media.MediaMetadataRetriever retriever = new android.media.MediaMetadataRetriever();
                    if (videoPath.startsWith("content://")) {
                        retriever.setDataSource(this, Uri.parse(videoPath));
                    } else {
                        retriever.setDataSource(videoPath);
                    }
                    
                    String width = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                    String height = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                    
                    if (width != null && height != null) {
                        originalWidth = Integer.parseInt(width);
                        originalHeight = Integer.parseInt(height);
                    }
                    retriever.release();
                }
                
                Log.d(TAG, "Video dimensions: " + originalWidth + "x" + originalHeight);
                updateResolutionInfo();
                setupCropOverlay();
                
            } catch (Exception e) {
                Log.e(TAG, "Error getting video dimensions: " + e.getMessage(), e);
                // Use default dimensions
                originalWidth = 1920;
                originalHeight = 1080;
            }
        }, 1000);
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> {
            if (!isProcessing && validateCropValues()) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> resetCrop());
        
        // Preset buttons with animations
        btnPresetSquare.setOnClickListener(v -> {
            animateButtonPress(v);
            applyPresetRatio(RATIO_SQUARE, "Square (1:1)");
        });
        btnPreset169.setOnClickListener(v -> {
            animateButtonPress(v);
            applyPresetRatio(RATIO_16_9, "Wide (16:9)");
        });
        btnPreset43.setOnClickListener(v -> {
            animateButtonPress(v);
            applyPresetRatio(RATIO_4_3, "Standard (4:3)");
        });
        btnPresetPortrait.setOnClickListener(v -> {
            animateButtonPress(v);
            applyPresetRatio(RATIO_PORTRAIT, "Portrait (9:16)");
        });
    }

    private void animateButtonPress(View button) {
        ObjectAnimator scaleDown = ObjectAnimator.ofFloat(button, "scaleX", 1f, 0.9f);
        scaleDown.setDuration(100);
        ObjectAnimator scaleUp = ObjectAnimator.ofFloat(button, "scaleX", 0.9f, 1f);
        scaleUp.setDuration(100);
        
        scaleDown.start();
        scaleDown.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                scaleUp.start();
            }
        });
    }

    private void setupSeekBars() {
        // Set max values based on video dimensions (limit to 80% to prevent over-cropping)
        cropTopSeekBar.setMax(80);
        cropBottomSeekBar.setMax(80);
        cropLeftSeekBar.setMax(80);
        cropRightSeekBar.setMax(80);
        
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    updateCropValues();
                    updateCropInfo();
                    updateResolutionInfo();
                    updateCropOverlay();
                    
                    if (isRealTimePreview) {
                        // Debounced real-time preview
                        schedulePreview();
                    }
                }
            }
            
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                animateSeekBar(seekBar, true);
            }
            
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                animateSeekBar(seekBar, false);
                if (isRealTimePreview) {
                    applyRealTimePreview();
                }
            }
        };
        
        cropTopSeekBar.setOnSeekBarChangeListener(listener);
        cropBottomSeekBar.setOnSeekBarChangeListener(listener);
        cropLeftSeekBar.setOnSeekBarChangeListener(listener);
        cropRightSeekBar.setOnSeekBarChangeListener(listener);
    }

    private void schedulePreview() {
        previewHandler.removeCallbacksAndMessages(null);
        previewHandler.postDelayed(() -> {
            if (isRealTimePreview && !isProcessing) {
                generateQuickPreview();
            }
        }, 300);
    }

    private void setupCropOverlay() {
        if (cropOverlay != null) {
            videoContainer.removeView(cropOverlay);
        }
        
        cropOverlay = new View(this) {
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                drawCropOverlay(canvas);
            }
        };
        
        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 
            ViewGroup.LayoutParams.MATCH_PARENT
        );
        
        cropOverlay.setLayoutParams(params);
        videoContainer.addView(cropOverlay);
    }

    private void drawCropOverlay(Canvas canvas) {
        if (originalWidth == 0 || originalHeight == 0) return;
        
        Paint overlayPaint = new Paint();
        overlayPaint.setColor(Color.parseColor("#80000000"));
        overlayPaint.setStyle(Paint.Style.FILL);
        
        Paint borderPaint = new Paint();
        borderPaint.setColor(Color.parseColor("#FF6B35"));
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(6f);
        
        Paint gridPaint = new Paint();
        gridPaint.setColor(Color.parseColor("#AAFFFFFF"));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(2f);
        
        Paint cornerPaint = new Paint();
        cornerPaint.setColor(Color.parseColor("#FFD700"));
        cornerPaint.setStyle(Paint.Style.FILL);
        
        int viewWidth = canvas.getWidth();
        int viewHeight = canvas.getHeight();
        
        // Calculate crop areas
        int leftCrop = (cropLeft * viewWidth) / 100;
        int rightCrop = (cropRight * viewWidth) / 100;
        int topCrop = (cropTop * viewHeight) / 100;
        int bottomCrop = (cropBottom * viewHeight) / 100;
        
        // Draw overlay areas (darkened regions)
        canvas.drawRect(0, 0, viewWidth, topCrop, overlayPaint);
        canvas.drawRect(0, viewHeight - bottomCrop, viewWidth, viewHeight, overlayPaint);
        canvas.drawRect(0, topCrop, leftCrop, viewHeight - bottomCrop, overlayPaint);
        canvas.drawRect(viewWidth - rightCrop, topCrop, viewWidth, viewHeight - bottomCrop, overlayPaint);
        
        // Draw crop area border
        Rect cropRect = new Rect(leftCrop, topCrop, viewWidth - rightCrop, viewHeight - bottomCrop);
        canvas.drawRect(cropRect, borderPaint);
        
        // Draw rule of thirds grid
        int cropWidth = cropRect.width();
        int cropHeight = cropRect.height();
        
        // Vertical grid lines
        canvas.drawLine(cropRect.left + cropWidth / 3, cropRect.top, 
                       cropRect.left + cropWidth / 3, cropRect.bottom, gridPaint);
        canvas.drawLine(cropRect.left + 2 * cropWidth / 3, cropRect.top, 
                       cropRect.left + 2 * cropWidth / 3, cropRect.bottom, gridPaint);
        
        // Horizontal grid lines
        canvas.drawLine(cropRect.left, cropRect.top + cropHeight / 3, 
                       cropRect.right, cropRect.top + cropHeight / 3, gridPaint);
        canvas.drawLine(cropRect.left, cropRect.top + 2 * cropHeight / 3, 
                       cropRect.right, cropRect.top + 2 * cropHeight / 3, gridPaint);
        
        // Draw corner handles
        int handleSize = 20;
        canvas.drawRect(cropRect.left - handleSize/2, cropRect.top - handleSize/2,
                       cropRect.left + handleSize/2, cropRect.top + handleSize/2, cornerPaint);
        canvas.drawRect(cropRect.right - handleSize/2, cropRect.top - handleSize/2,
                       cropRect.right + handleSize/2, cropRect.top + handleSize/2, cornerPaint);
        canvas.drawRect(cropRect.left - handleSize/2, cropRect.bottom - handleSize/2,
                       cropRect.left + handleSize/2, cropRect.bottom + handleSize/2, cornerPaint);
        canvas.drawRect(cropRect.right - handleSize/2, cropRect.bottom - handleSize/2,
                       cropRect.right + handleSize/2, cropRect.bottom + handleSize/2, cornerPaint);
    }

    private void updateCropValues() {
        cropTop = cropTopSeekBar.getProgress();
        cropBottom = cropBottomSeekBar.getProgress();
        cropLeft = cropLeftSeekBar.getProgress();
        cropRight = cropRightSeekBar.getProgress();
    }

    private void updateCropInfo() {
        String info = String.format("Crop: T:%d%% B:%d%% L:%d%% R:%d%%", 
            cropTop, cropBottom, cropLeft, cropRight);
        tvCropInfo.setText(info);
        
        // Calculate and display aspect ratio
        if (originalWidth > 0 && originalHeight > 0) {
            croppedWidth = originalWidth - (originalWidth * (cropLeft + cropRight) / 100);
            croppedHeight = originalHeight - (originalHeight * (cropTop + cropBottom) / 100);
            
            float aspectRatio = (float) croppedWidth / croppedHeight;
            String ratioText = String.format("Aspect Ratio: %.2f:1", aspectRatio);
            
            // Add ratio type indication
            if (Math.abs(aspectRatio - 1.0f) < 0.1f) ratioText += " (Square)";
            else if (Math.abs(aspectRatio - RATIO_16_9) < 0.1f) ratioText += " (16:9)";
            else if (Math.abs(aspectRatio - RATIO_4_3) < 0.1f) ratioText += " (4:3)";
            else if (Math.abs(aspectRatio - RATIO_PORTRAIT) < 0.1f) ratioText += " (9:16)";
            
            tvAspectRatio.setText(ratioText);
        }
    }

    private void updateResolutionInfo() {
        if (originalWidth > 0 && originalHeight > 0 && croppedWidth > 0 && croppedHeight > 0) {
            float reductionPercent = 100f - (float)(croppedWidth * croppedHeight) / (originalWidth * originalHeight) * 100f;
            String resolution = String.format("Resolution: %dx%d → %dx%d (%.1f%% smaller)", 
                originalWidth, originalHeight, croppedWidth, croppedHeight, reductionPercent);
            tvResolution.setText(resolution);
        }
    }

    private void updateCropOverlay() {
        if (cropOverlay != null) {
            cropOverlay.invalidate();
        }
    }

    private void applyPresetRatio(float targetRatio, String ratioName) {
        if (originalWidth == 0 || originalHeight == 0) return;
        
        float currentRatio = (float) originalWidth / originalHeight;
        
        // Animate preset application
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(500);
        
        int startCropTop = cropTop, startCropBottom = cropBottom;
        int startCropLeft = cropLeft, startCropRight = cropRight;
        
        int targetCropTop, targetCropBottom, targetCropLeft, targetCropRight;
        
        if (targetRatio > currentRatio) {
            // Need to crop height
            int newHeight = (int) (originalWidth / targetRatio);
            int totalCropHeight = originalHeight - newHeight;
            int cropPercentage = (totalCropHeight * 50) / originalHeight;
            
            targetCropTop = targetCropBottom = Math.min(cropPercentage, 40);
            targetCropLeft = targetCropRight = 0;
        } else {
            // Need to crop width
            int newWidth = (int) (originalHeight * targetRatio);
            int totalCropWidth = originalWidth - newWidth;
            int cropPercentage = (totalCropWidth * 50) / originalWidth;
            
            targetCropLeft = targetCropRight = Math.min(cropPercentage, 40);
            targetCropTop = targetCropBottom = 0;
        }
        
        animator.addUpdateListener(animation -> {
            float progress = animation.getAnimatedFraction();
            
            cropTop = (int) (startCropTop + (targetCropTop - startCropTop) * progress);
            cropBottom = (int) (startCropBottom + (targetCropBottom - startCropBottom) * progress);
            cropLeft = (int) (startCropLeft + (targetCropLeft - startCropLeft) * progress);
            cropRight = (int) (startCropRight + (targetCropRight - startCropRight) * progress);
            
            cropTopSeekBar.setProgress(cropTop);
            cropBottomSeekBar.setProgress(cropBottom);
            cropLeftSeekBar.setProgress(cropLeft);
            cropRightSeekBar.setProgress(cropRight);
            
            updateCropInfo();
            updateResolutionInfo();
            updateCropOverlay();
        });
        
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (isRealTimePreview) {
                    applyRealTimePreview();
                }
                showToast("Applied " + ratioName + " ratio");
            }
        });
        
        animator.start();
    }

    private void animateSeekBar(SeekBar seekBar, boolean isActive) {
        float scale = isActive ? 1.05f : 1.0f;
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(seekBar, "scaleX", scale);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(seekBar, "scaleY", scale);
        scaleX.setDuration(200);
        scaleY.setDuration(200);
        scaleX.start();
        scaleY.start();
    }

    private boolean validateCropValues() {
        if (cropLeft + cropRight >= 90) {
            showToast("Crop values too high for width. Maximum 90% total crop allowed.");
            return false;
        }
        if (cropTop + cropBottom >= 90) {
            showToast("Crop values too high for height. Maximum 90% total crop allowed.");
            return false;
        }
        if (croppedWidth < 100 || croppedHeight < 100) {
            showToast("Resulting video would be too small (minimum 100x100). Please adjust crop values.");
            return false;
        }
        return true;
    }

    private void resetCrop() {
        ValueAnimator animator = ValueAnimator.ofFloat(1f, 0f);
        animator.setDuration(300);
        
        int startCropTop = cropTop, startCropBottom = cropBottom;
        int startCropLeft = cropLeft, startCropRight = cropRight;
        
        animator.addUpdateListener(animation -> {
            float progress = 1f - animation.getAnimatedFraction();
            
            cropTop = (int) (startCropTop * progress);
            cropBottom = (int) (startCropBottom * progress);
            cropLeft = (int) (startCropLeft * progress);
            cropRight = (int) (startCropRight * progress);
            
            cropTopSeekBar.setProgress(cropTop);
            cropBottomSeekBar.setProgress(cropBottom);
            cropLeftSeekBar.setProgress(cropLeft);
            cropRightSeekBar.setProgress(cropRight);
            
            updateCropInfo();
            updateResolutionInfo();
            updateCropOverlay();
        });
        
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                // Load original video back
                if (exoPlayer != null) {
                    loadVideoInExoPlayer();
                }
                showToast("Crop values reset to original");
            }
        });
        
        animator.start();
    }

    private void generateQuickPreview() {
        if (isProcessing || cropTop == 0 && cropBottom == 0 && cropLeft == 0 && cropRight == 0) {
            return;
        }
        
        // Quick visual preview without FFmpeg processing
        String previewText = String.format("Preview: %dx%d (%.1f%% of original area)", 
            croppedWidth, croppedHeight, 
            (float)(croppedWidth * croppedHeight) / (originalWidth * originalHeight) * 100);
        
        // Show preview info briefly
        Toast.makeText(this, previewText, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void applyRealTimePreview() {
        if (isProcessing || !isVideoReady) return;
        
        // Check if any changes exist
        if (cropTop == 0 && cropBottom == 0 && cropLeft == 0 && cropRight == 0) {
            loadVideoInExoPlayer(); // Load original
            return;
        }

        generateFFmpegPreview();
    }

    private void generateFFmpegPreview() {
        if (isProcessing) return;
        
        previewPath = generateOutputPath("crop_preview");
        String inputPath = videoPath;
        
        if (videoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(videoPath);
            if (inputPath == null) {
                showToast("Failed to prepare video for preview");
                return;
            }
        }

        tempInputPath = inputPath;
        final String finalInputPath = inputPath;
        final String finalPreviewPath = previewPath;

        // Calculate actual pixel values for FFmpeg
        int actualCropLeft = (originalWidth * cropLeft) / 100;
        int actualCropTop = (originalHeight * cropTop) / 100;
        int actualCroppedWidth = originalWidth - (originalWidth * (cropLeft + cropRight) / 100);
        int actualCroppedHeight = originalHeight - (originalHeight * (cropTop + cropBottom) / 100);

        // FFmpeg crop command: crop=w:h:x:y
        String ffmpegCmd = String.format("-y -i %s -vf crop=%d:%d:%d:%d -t 5 -c:a copy %s",
                finalInputPath, 
                actualCroppedWidth, actualCroppedHeight,
                actualCropLeft, actualCropTop,
                finalPreviewPath);

        Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);

        executor.execute(() -> {
            FFmpegKit.executeAsync(ffmpegCmd, session -> {
                uiHandler.post(() -> {
                    isProcessing = false;
                    setButtonsEnabled(true);

                    if (ReturnCode.isSuccess(session.getReturnCode())) {
                        File previewFile = new File(finalPreviewPath);
                        if (previewFile.exists() && previewFile.length() > 0) {
                            Log.d(TAG, "✅ Preview generated successfully");
                            
                            // Load preview in ExoPlayer
                            Uri previewUri = Uri.fromFile(previewFile);
                            MediaItem previewItem = MediaItem.fromUri(previewUri);
                            exoPlayer.setMediaItem(previewItem);
                            exoPlayer.prepare();
                            exoPlayer.setPlayWhenReady(true);
                            
                            showToast("Preview updated");
                        } else {
                            Log.e(TAG, "❌ Preview file not created properly");
                        }
                    } else {
                        Log.e(TAG, "❌ FFmpeg preview failed: " + session.getFailStackTrace());
                    }

                    // Cleanup temp input file
                    if (!finalInputPath.equals(videoPath)) {
                        new File(finalInputPath).delete();
                    }
                });
            });
        });
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Processing already in progress...");
            return;
        }
        
        if (!validateCropValues()) return;
        
        // Check if no changes to apply
        if (cropTop == 0 && cropBottom == 0 && cropLeft == 0 && cropRight == 0) {
            Log.d(TAG, "No changes to apply, returning original video");
            returnResult(videoPath);
            return;
        }
        
        isProcessing = true;
        setButtonsEnabled(false);
        btnApply.setText("PROCESSING...");
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying crop transformation...\nThis may take a few moments.");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("cropped");
                String inputPath = videoPath;
                
                if (videoPath.startsWith("content://")) {
                    inputPath = copyVideoToInternalStorage(videoPath);
                    if (inputPath == null) throw new Exception("Failed to prepare video for processing");
                }

                final String finalInputPath = inputPath;
                final String finalOutputPath = outputPath;

                // Calculate actual pixel values for FFmpeg
                int actualCropLeft = (originalWidth * cropLeft) / 100;
                int actualCropTop = (originalHeight * cropTop) / 100;
                int actualCroppedWidth = originalWidth - (originalWidth * (cropLeft + cropRight) / 100);
                int actualCroppedHeight = originalHeight - (originalHeight * (cropTop + cropBottom) / 100);

                // Ensure dimensions are even (required for some codecs)
                actualCroppedWidth = actualCroppedWidth % 2 == 0 ? actualCroppedWidth : actualCroppedWidth - 1;
                actualCroppedHeight = actualCroppedHeight % 2 == 0 ? actualCroppedHeight : actualCroppedHeight - 1;

                // FFmpeg crop command: crop=width:height:x:y
                String ffmpegCmd = String.format("-y -i %s -vf crop=%d:%d:%d:%d -c:a copy %s",
                        finalInputPath, 
                        actualCroppedWidth, actualCroppedHeight,
                        actualCropLeft, actualCropTop,
                        finalOutputPath);

                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);
                Log.d(TAG, String.format("Crop parameters: width=%d, height=%d, x=%d, y=%d", 
                    actualCroppedWidth, actualCroppedHeight, actualCropLeft, actualCropTop));

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        btnApply.setText("APPLY CROP");

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Crop applied successfully");
                                showToast("Crop applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed - output file not created");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply crop transformation");
                            returnResult(videoPath);
                        }

                        // Cleanup temp files
                        if (!finalInputPath.equals(videoPath)) {
                            new File(finalInputPath).delete();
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
                    btnApply.setText("APPLY CROP");
                    Log.e(TAG, "Error during crop processing: " + e.getMessage(), e);
                    showToast("Error: " + e.getMessage());
                    returnResult(videoPath);
                });
            }
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnPresetSquare.setEnabled(enabled);
        btnPreset169.setEnabled(enabled);
        btnPreset43.setEnabled(enabled);
        btnPresetPortrait.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        
        cropTopSeekBar.setEnabled(enabled);
        cropBottomSeekBar.setEnabled(enabled);
        cropLeftSeekBar.setEnabled(enabled);
        cropRightSeekBar.setEnabled(enabled);
    }

    @Override
    protected void togglePlayPause() {
        if (exoPlayer != null && isVideoReady) {
            if (exoPlayer.isPlaying()) {
                exoPlayer.pause();
                isPlaying = false;
            } else {
                exoPlayer.play();
                isPlaying = true;
            }
            btnPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play_arrow);
        }
    }

    @Override
    protected void onVideoPrepared() {
        // Override from BaseEditActivity
        Log.d(TAG, "Video prepared in CropActivity");
        if (playerView != null) {
            // Configure PlayerView for better display
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
        if (exoPlayer != null) {
            exoPlayer.pause();
            isPlaying = false;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (exoPlayer != null && !isPlaying && isVideoReady) {
            // Auto-resume playback
            previewHandler.postDelayed(() -> {
                if (exoPlayer != null) {
                    exoPlayer.play();
                    isPlaying = true;
                }
            }, 100);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Cleanup handlers
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
        
        // Cleanup ExoPlayer
        if (exoPlayer != null) {
            exoPlayer.release();
            exoPlayer = null;
        }
        
        // Cleanup progress dialog
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        // Cleanup temp files
        if (previewPath != null) {
            try {
                new File(previewPath).delete();
            } catch (Exception e) {
                Log.w(TAG, "Could not delete preview file: " + previewPath);
            }
        }
        
        if (tempInputPath != null && !tempInputPath.equals(videoPath)) {
            try {
                new File(tempInputPath).delete();
            } catch (Exception e) {
                Log.w(TAG, "Could not delete temp input file: " + tempInputPath);
            }
        }
        
        // Shutdown executor
        executor.shutdownNow();
        
        Log.d(TAG, "CropActivity destroyed and resources cleaned up");
    }

    // Additional utility methods for better user experience
    
    private void showProcessingToast(String message) {
        Toast.makeText(this, "🎬 " + message, Toast.LENGTH_SHORT).show();
    }
    
    @Override
    protected void showToast(String message) {
        // Enhanced toast with emoji for better UX
        if (message.contains("successfully") || message.contains("Applied")) {
            Toast.makeText(this, "✅ " + message, Toast.LENGTH_SHORT).show();
        } else if (message.contains("Error") || message.contains("Failed")) {
            Toast.makeText(this, "❌ " + message, Toast.LENGTH_SHORT).show();
        } else if (message.contains("Preview")) {
            Toast.makeText(this, "👁️ " + message, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "ℹ️ " + message, Toast.LENGTH_SHORT).show();
        }
    }

    // Method to get crop statistics for analytics/debugging
    private void logCropStatistics() {
        if (originalWidth > 0 && originalHeight > 0) {
            long originalArea = (long) originalWidth * originalHeight;
            long croppedArea = (long) croppedWidth * croppedHeight;
            float reductionPercent = 100f - (float) croppedArea / originalArea * 100f;
            
            Log.d(TAG, String.format("Crop Statistics - Original: %dx%d (%d pixels), " +
                    "Cropped: %dx%d (%d pixels), Reduction: %.1f%%",
                    originalWidth, originalHeight, originalArea,
                    croppedWidth, croppedHeight, croppedArea, reductionPercent));
        }
    }
}