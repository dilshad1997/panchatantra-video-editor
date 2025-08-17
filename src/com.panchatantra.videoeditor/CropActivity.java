package com.panchatantra.videoeditor.fragments;




import android.util.Log;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class CropActivity extends BaseEditActivity {
    
    // UI Components
    private SeekBar cropTopSeekBar, cropBottomSeekBar, cropLeftSeekBar, cropRightSeekBar;
    private TextView tvCropInfo, tvAspectRatio, tvResolution;
    private Button btnApply, btnReset, btnPresetSquare, btnPreset169, btnPreset43, btnPresetPortrait;
    private LinearLayout presetContainer;
    private RelativeLayout videoContainer;
    private View cropOverlay;
    
    // Crop values
    private int cropTop = 0, cropBottom = 0, cropLeft = 0, cropRight = 0;
    private int originalWidth = 0, originalHeight = 0;
    private int croppedWidth = 0, croppedHeight = 0;
    
    // Animation and preview
    private Handler previewHandler;
    private ValueAnimator cropAnimator;
    private boolean isRealTimePreview = true;
    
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
        initVideoContainer();
        setupSeekBars();
        updateCropInfo();
        
        previewHandler = new Handler(Looper.getMainLooper());
        
        // Get video dimensions
        videoView.post(() -> {
            originalWidth = videoView.getWidth();
            originalHeight = videoView.getHeight();
            updateResolutionInfo();
            setupCropOverlay();
        });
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
    }

    private void initPresetButtons() {
        presetContainer = findViewById(R.id.presetContainer);
        btnPresetSquare = findViewById(R.id.btnPresetSquare);
        btnPreset169 = findViewById(R.id.btnPreset169);
        btnPreset43 = findViewById(R.id.btnPreset43);
        btnPresetPortrait = findViewById(R.id.btnPresetPortrait);
    }

    private void initVideoContainer() {
        videoContainer = (RelativeLayout) videoView.getParent();
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> {
            if (validateCropValues()) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> resetCrop());
        
        // Preset buttons
        btnPresetSquare.setOnClickListener(v -> applyPresetRatio(RATIO_SQUARE, "Square (1:1)"));
        btnPreset169.setOnClickListener(v -> applyPresetRatio(RATIO_16_9, "Wide (16:9)"));
        btnPreset43.setOnClickListener(v -> applyPresetRatio(RATIO_4_3, "Standard (4:3)"));
        btnPresetPortrait.setOnClickListener(v -> applyPresetRatio(RATIO_PORTRAIT, "Portrait (9:16)"));
    }

    private void setupSeekBars() {
        // Set max values based on video dimensions
        cropTopSeekBar.setMax(40);
        cropBottomSeekBar.setMax(40);
        cropLeftSeekBar.setMax(40);
        cropRightSeekBar.setMax(40);
        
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
                        previewHandler.removeCallbacksAndMessages(null);
                        previewHandler.postDelayed(() -> applyRealTimePreview(), 200);
                    }
                }
            }
            
            @Override public void onStartTrackingTouch(SeekBar seekBar) {
                animateSeekBar(seekBar, true);
            }
            
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                animateSeekBar(seekBar, false);
            }
        };
        
        cropTopSeekBar.setOnSeekBarChangeListener(listener);
        cropBottomSeekBar.setOnSeekBarChangeListener(listener);
        cropLeftSeekBar.setOnSeekBarChangeListener(listener);
        cropRightSeekBar.setOnSeekBarChangeListener(listener);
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
        overlayPaint.setColor(Color.parseColor("#80000000")); // Semi-transparent black
        overlayPaint.setStyle(Paint.Style.FILL);
        
        Paint borderPaint = new Paint();
        borderPaint.setColor(Color.parseColor("#FF6B35")); // Orange border
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(4f);
        
        Paint gridPaint = new Paint();
        gridPaint.setColor(Color.parseColor("#AAFFFFFF")); // Semi-transparent white
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1f);
        
        int viewWidth = getWidth();
        int viewHeight = getHeight();
        
        // Calculate crop area
        int leftCrop = (cropLeft * viewWidth) / 100;
        int rightCrop = (cropRight * viewWidth) / 100;
        int topCrop = (cropTop * viewHeight) / 100;
        int bottomCrop = (cropBottom * viewHeight) / 100;
        
        // Draw overlay areas
        canvas.drawRect(0, 0, viewWidth, topCrop, overlayPaint); // Top
        canvas.drawRect(0, viewHeight - bottomCrop, viewWidth, viewHeight, overlayPaint); // Bottom
        canvas.drawRect(0, topCrop, leftCrop, viewHeight - bottomCrop, overlayPaint); // Left
        canvas.drawRect(viewWidth - rightCrop, topCrop, viewWidth, viewHeight - bottomCrop, overlayPaint); // Right
        
        // Draw crop area border
        Rect cropRect = new Rect(leftCrop, topCrop, viewWidth - rightCrop, viewHeight - bottomCrop);
        canvas.drawRect(cropRect, borderPaint);
        
        // Draw grid lines (rule of thirds)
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
            
            if (Math.abs(aspectRatio - 1.0f) < 0.1f) ratioText += " (Square)";
            else if (Math.abs(aspectRatio - RATIO_16_9) < 0.1f) ratioText += " (16:9)";
            else if (Math.abs(aspectRatio - RATIO_4_3) < 0.1f) ratioText += " (4:3)";
            else if (Math.abs(aspectRatio - RATIO_PORTRAIT) < 0.1f) ratioText += " (9:16)";
            
            tvAspectRatio.setText(ratioText);
        }
    }

    private void updateResolutionInfo() {
        if (originalWidth > 0 && originalHeight > 0) {
            String resolution = String.format("Resolution: %dx%d → %dx%d", 
                originalWidth, originalHeight, croppedWidth, croppedHeight);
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
        
        if (targetRatio > currentRatio) {
            // Need to crop height
            int newHeight = (int) (originalWidth / targetRatio);
            int totalCropHeight = originalHeight - newHeight;
            cropTop = cropBottom = (totalCropHeight * 50) / originalHeight; // Split equally
            cropLeft = cropRight = 0;
        } else {
            // Need to crop width
            int newWidth = (int) (originalHeight * targetRatio);
            int totalCropWidth = originalWidth - newWidth;
            cropLeft = cropRight = (totalCropWidth * 50) / originalWidth; // Split equally
            cropTop = cropBottom = 0;
        }
        
        // Animate to new values
        animateToCropValues();
        showToast("Applied " + ratioName + " ratio");
    }

    private void animateToCropValues() {
        cropTopSeekBar.setProgress(cropTop);
        cropBottomSeekBar.setProgress(cropBottom);
        cropLeftSeekBar.setProgress(cropLeft);
        cropRightSeekBar.setProgress(cropRight);
        
        updateCropInfo();
        updateResolutionInfo();
        updateCropOverlay();
        applyRealTimePreview();
    }

    private void animateSeekBar(SeekBar seekBar, boolean isActive) {
        float scale = isActive ? 1.1f : 1.0f;
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(seekBar, "scaleX", scale);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(seekBar, "scaleY", scale);
        scaleX.setDuration(200);
        scaleY.setDuration(200);
        scaleX.start();
        scaleY.start();
    }

    private boolean validateCropValues() {
        if (cropLeft + cropRight >= 80) {
            showToast("Crop values too high for width. Please reduce left or right crop.");
            return false;
        }
        if (cropTop + cropBottom >= 80) {
            showToast("Crop values too high for height. Please reduce top or bottom crop.");
            return false;
        }
        if (croppedWidth < 100 || croppedHeight < 100) {
            showToast("Resulting video would be too small. Please adjust crop values.");
            return false;
        }
        return true;
    }

    private void resetCrop() {
        cropTop = cropBottom = cropLeft = cropRight = 0;
        animateToCropValues();
        showToast("Crop values reset");
    }

    @Override
    protected void applyRealTimePreview() {
        if (croppedWidth > 0 && croppedHeight > 0) {
            String previewText = String.format("Preview: %dx%d (%.1f%% of original)", 
                croppedWidth, croppedHeight, 
                (float)(croppedWidth * croppedHeight) / (originalWidth * originalHeight) * 100);
            
            // Show subtle toast for real-time feedback
            if (isRealTimePreview) {
                Toast toast = Toast.makeText(this, previewText, Toast.LENGTH_SHORT);
                toast.show();
            }
        }
    }

    @Override
    protected void applyChanges() {
        if (!validateCropValues()) return;
        
        String outputPath = generateOutputPath("cropped_video");
        
        // Calculate actual pixel values for FFmpeg
        int actualCropLeft = (originalWidth * cropLeft) / 100;
        int actualCropTop = (originalHeight * cropTop) / 100;
        int actualCroppedWidth = originalWidth - (originalWidth * (cropLeft + cropRight) / 100);
        int actualCroppedHeight = originalHeight - (originalHeight * (cropTop + cropBottom) / 100);
        
        // FFmpeg command for cropping
        String ffmpegCommand = String.format(
            "-i \"%s\" -vf \"crop=%d:%d:%d:%d\" -c:a copy \"%s\"",
            videoPath, 
            actualCroppedWidth, actualCroppedHeight,
            actualCropLeft, actualCropTop,
            outputPath
        );

        // Show processing dialog
        showToast("Processing crop... This may take a few moments.");
        
        // In real implementation, execute FFmpeg command here
        // For demo, simulate processing delay
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            showToast("Crop applied successfully!");
            returnResult(outputPath);
        }, 2000);
        
        Log.d("CropActivity", "FFmpeg command: " + ffmpegCommand);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
        if (cropAnimator != null && cropAnimator.isRunning()) {
            cropAnimator.cancel();
        }
    }
}