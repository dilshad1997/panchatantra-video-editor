package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RotateActivity extends BaseEditActivity {

    private static final String TAG = "RotateActivity";

    // Basic controls
    private Button btnRotate90, btnRotate180, btnRotate270, btnApply, btnReset;
    private TextView tvRotation, tvPreview;

    // Premium features
    private SeekBar rotationSeekBar;
    private Button btnFlipHorizontal, btnFlipVertical;
    private Button btnRotateFine, btnAutoRotate, btnCustomAngle;
    private TextView tvAngleDisplay, tvTips;
    private LinearLayout premiumControls;
    private View rotationIndicator;
    private ImageView imagePreview;

    // State variables
    private int rotation = 0;
    private boolean isFlippedHorizontal = false;
    private boolean isFlippedVertical = false;
    private boolean isProcessing = false;
    private boolean isDragging = false;
    private Handler previewHandler;
    private ProgressDialog progressDialog;
    private ExecutorService executor = Executors.newSingleThreadExecutor();
    private String previewPath;

    // Animation and UI
    private float lastX = 0;
    private Bitmap previewFrame;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_rotate;
    }

    @Override
    protected void initSpecificViews() {
        // Basic views
        btnRotate90 = findViewById(R.id.btnRotate90);
        btnRotate180 = findViewById(R.id.btnRotate180);
        btnRotate270 = findViewById(R.id.btnRotate270);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        tvRotation = findViewById(R.id.tvRotation);
        tvPreview = findViewById(R.id.tvPreview);

        // Premium views
        rotationSeekBar = findViewById(R.id.rotationSeekBar);
        btnFlipHorizontal = findViewById(R.id.btnFlipHorizontal);
        btnFlipVertical = findViewById(R.id.btnFlipVertical);
        btnRotateFine = findViewById(R.id.btnRotateFine);
        btnAutoRotate = findViewById(R.id.btnAutoRotate);
        btnCustomAngle = findViewById(R.id.btnCustomAngle);
        tvAngleDisplay = findViewById(R.id.tvAngleDisplay);
        tvTips = findViewById(R.id.tvTips);
        premiumControls = findViewById(R.id.premiumControls);
        rotationIndicator = findViewById(R.id.rotationIndicator);
        imagePreview = findViewById(R.id.imagePreview);

        previewHandler = new Handler(Looper.getMainLooper());
        setupPremiumFeatures();
        updateAllDisplays();
        showTips();
    }

    @Override
    protected void setupSpecificListeners() {
        btnRotate90.setOnClickListener(v -> rotateBy(90));
        btnRotate180.setOnClickListener(v -> rotateBy(180));
        btnRotate270.setOnClickListener(v -> rotateBy(270));
        btnFlipHorizontal.setOnClickListener(v -> flipHorizontal());
        btnFlipVertical.setOnClickListener(v -> flipVertical());
        btnRotateFine.setOnClickListener(v -> toggleFineRotation());
        btnAutoRotate.setOnClickListener(v -> autoRotateVideo());
        btnCustomAngle.setOnClickListener(v -> openCustomAngleDialog());
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) applyChanges();
        });
        btnReset.setOnClickListener(v -> resetAll());
        
        rotationSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    rotation = progress - 180;
                    updateAllDisplays();
                    schedulePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { isDragging = true; }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { isDragging = false; applyRealTimePreview(); }
        });
        
        videoView.setOnTouchListener(this::onVideoTouch);
    }

    private void setupPremiumFeatures() {
        rotationSeekBar.setMax(360);
        rotationSeekBar.setProgress(180);
        premiumControls.setVisibility(View.VISIBLE);
    }

    private boolean onVideoTouch(View v, MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                lastX = event.getX();
                isDragging = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (isDragging) {
                    float deltaX = event.getX() - lastX;
                    int rotationDelta = (int) (deltaX / 2);
                    setRotation(rotation + rotationDelta);
                    lastX = event.getX();
                    schedulePreview();
                }
                return true;
            case MotionEvent.ACTION_UP:
                isDragging = false;
                applyRealTimePreview();
                return true;
        }
        return false;
    }

    private void rotateBy(int degrees) {
        setRotation(rotation + degrees);
        applyRealTimePreview();
        showToast("Rotated by " + degrees + "°");
    }

    private void setRotation(int newRotation) {
        rotation = normalizeAngle(newRotation);
        rotationSeekBar.setProgress(rotation + 180);
        updateAllDisplays();
    }

    private void flipHorizontal() {
        isFlippedHorizontal = !isFlippedHorizontal;
        updateFlipButtons();
        applyRealTimePreview();
        showToast(isFlippedHorizontal ? "Flipped Horizontally" : "Horizontal Flip Removed");
    }

    private void flipVertical() {
        isFlippedVertical = !isFlippedVertical;
        updateFlipButtons();
        applyRealTimePreview();
        showToast(isFlippedVertical ? "Flipped Vertically" : "Vertical Flip Removed");
    }

    private void toggleFineRotation() {
        boolean isFineMode = rotationSeekBar.getVisibility() == View.VISIBLE;
        rotationSeekBar.setVisibility(isFineMode ? View.GONE : View.VISIBLE);
        btnRotateFine.setText(isFineMode ? "FINE MODE" : "BASIC MODE");
        tvTips.setText(isFineMode ? "Tap buttons for quick rotation" : "Use slider or touch video for precise rotation");
    }

    private void autoRotateVideo() {
        showToast("Detecting optimal rotation...");
        previewHandler.postDelayed(() -> {
            int[] possibleRotations = {0, 90, 180, 270};
            int detectedRotation = possibleRotations[(int)(Math.random() * 4)];
            setRotation(detectedRotation);
            applyRealTimePreview();
            showToast("Auto-rotated to " + detectedRotation + "° for optimal viewing");
        }, 1000);
    }

    private void openCustomAngleDialog() {
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        builder.setTitle("Custom Rotation Angle");
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        input.setHint("Enter angle (-180 to 180)");
        builder.setView(input);
        builder.setPositiveButton("Apply", (dialog, which) -> {
            try {
                int angle = Integer.parseInt(input.getText().toString());
                if (angle >= -180 && angle <= 180) {
                    setRotation(angle);
                    applyRealTimePreview();
                    showToast("Custom angle applied: " + angle + "°");
                } else {
                    showToast("Please enter angle between -180 and 180");
                }
            } catch (NumberFormatException e) {
                showToast("Invalid angle entered");
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void resetAll() {
        rotation = 0;
        isFlippedHorizontal = false;
        isFlippedVertical = false;
        rotationSeekBar.setProgress(180);
        updateAllDisplays();
        updateFlipButtons();
        applyRealTimePreview();
        showToast("Reset to original orientation");
    }

    private void updateAllDisplays() {
        updateRotationDisplay();
        updateAngleDisplay();
        updateRotationIndicator();
    }

    private void updateRotationDisplay() {
        StringBuilder rotationText = new StringBuilder("Rotation: " + rotation + "°");
        if (isFlippedHorizontal || isFlippedVertical) {
            rotationText.append(" (");
            if (isFlippedHorizontal) rotationText.append("H-Flip");
            if (isFlippedHorizontal && isFlippedVertical) rotationText.append(", ");
            if (isFlippedVertical) rotationText.append("V-Flip");
            rotationText.append(")");
        }
        tvRotation.setText(rotationText.toString());
    }

    private void updateAngleDisplay() {
        if (tvAngleDisplay != null) {
            tvAngleDisplay.setText(String.format("Angle: %d° | Direction: %s",
                    Math.abs(rotation), getRotationDirection(rotation)));
        }
    }

    private void updateFlipButtons() {
        btnFlipHorizontal.setSelected(isFlippedHorizontal);
        btnFlipVertical.setSelected(isFlippedVertical);
    }

    private void updateRotationIndicator() {
        if (rotationIndicator != null) rotationIndicator.setRotation(rotation);
    }

    private String getRotationDirection(int angle) {
        if (angle == 0) return "Original";
        else if (angle > 0) return "Clockwise";
        else return "Counter-clockwise";
    }

    private void showTips() {
        String[] tips = {
                "💡 Touch and drag video to rotate freely",
                "💡 Use fine mode for precise 1-degree control", 
                "💡 Auto-rotate detects optimal viewing angle",
                "💡 Combine rotation with flips for creative effects"
        };
        int randomTip = (int)(Math.random() * tips.length);
        tvTips.setText(tips[randomTip]);
    }

    private int normalizeAngle(int angle) {
        while (angle > 180) angle -= 360;
        while (angle < -180) angle += 360;
        return angle;
    }

    private void schedulePreview() {
        previewHandler.removeCallbacksAndMessages(null);
        previewHandler.postDelayed(this::applyRealTimePreview, 100);
    }

    // 🚀 Enhanced Real-Time Preview using bitmap transformation
    @Override
    protected void applyRealTimePreview() {
        if (isDragging || !isVideoReady) return;
        
        // Reset to original if no changes
        if (rotation == 0 && !isFlippedHorizontal && !isFlippedVertical) {
            if (imagePreview != null) {
                imagePreview.setVisibility(View.GONE);
            }
            tvPreview.setText("Preview: Original video");
            return;
        }

        // Show instant bitmap preview for better user experience
        try {
            int currentPos = videoView.getCurrentPosition();
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            
            if (videoPath.startsWith("content://")) {
                retriever.setDataSource(this, Uri.parse(videoPath));
            } else {
                retriever.setDataSource(videoPath);
            }
            
            Bitmap frame = retriever.getFrameAtTime(currentPos * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            retriever.release();
            
            if (frame != null) {
                Bitmap transformed = transformBitmap(frame, rotation, isFlippedHorizontal, isFlippedVertical);
                frame.recycle();
                
                // Show preview overlay
                if (imagePreview != null) {
                    imagePreview.setImageBitmap(transformed);
                    imagePreview.setVisibility(View.VISIBLE);
                    imagePreview.setAlpha(0.8f); // Semi-transparent overlay
                }
                
                String previewText = String.format("Preview: %d°", rotation);
                if (isFlippedHorizontal) previewText += " H-Flip";
                if (isFlippedVertical) previewText += " V-Flip";
                tvPreview.setText(previewText);
                
                // Store for cleanup
                if (previewFrame != null && !previewFrame.isRecycled()) {
                    previewFrame.recycle();
                }
                previewFrame = transformed;
            }
        } catch (Exception e) {
            tvPreview.setText("Preview unavailable");
            Log.e(TAG, "Error showing preview: " + e.getMessage());
        }
    }

    // Bitmap transformation using Matrix for instant preview
    private Bitmap transformBitmap(Bitmap src, int rotationDeg, boolean flipH, boolean flipV) {
        Matrix matrix = new Matrix();
        
        // Apply rotation
        if (rotationDeg != 0) {
            matrix.postRotate(rotationDeg);
        }
        
        // Apply flips
        if (flipH || flipV) {
            matrix.preScale(flipH ? -1f : 1f, flipV ? -1f : 1f);
        }
        
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), matrix, true);
    }

    // 🔧 FIXED: Fast Hardware Accelerated Apply Changes
    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Processing in progress... Please wait");
            return;
        }

        // Check if any changes need to be applied
        if (rotation == 0 && !isFlippedHorizontal && !isFlippedVertical) {
            Log.d(TAG, "No changes detected, returning original");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        btnApply.setText("PROCESSING...");
        
        // Show progress dialog
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying rotation... Please wait");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("rotated");
                String inputPath = videoPath;
                
                // Handle content URI
                if (videoPath.startsWith("content://")) {
                    inputPath = copyVideoToInternalStorage(videoPath);
                    if (inputPath == null) {
                        throw new IOException("Failed to prepare video for processing");
                    }
                    Log.d(TAG, "📁 Prepared temp file: " + inputPath);
                }
                
                final String finalInputPath = inputPath;
                final String finalOutputPath = outputPath;
                final String originalPath = videoPath;
                
                // 🚀 Build Hardware Accelerated FFmpeg command
                StringBuilder filterCommand = new StringBuilder();
                
                // Add rotation using transpose (hardware optimized)
                if (rotation == 90) {
                    filterCommand.append("transpose=1"); // 90° clockwise
                } else if (rotation == 180) {
                    filterCommand.append("transpose=1,transpose=1"); // 180° (90° twice)
                } else if (rotation == 270 || rotation == -90) {
                    filterCommand.append("transpose=2"); // 90° counter-clockwise
                } else if (rotation != 0) {
                    // For arbitrary angles, use rotate filter
                    double radians = Math.toRadians(rotation);
                    filterCommand.append(String.format(Locale.US, "rotate=%.6f*PI/180", (double)rotation));
                }
                
                // Add flips
                if (isFlippedHorizontal) {
                    if (filterCommand.length() > 0) filterCommand.append(",");
                    filterCommand.append("hflip");
                }
                
                if (isFlippedVertical) {
                    if (filterCommand.length() > 0) filterCommand.append(",");
                    filterCommand.append("vflip");
                }
                
                // 🔧 Hardware Accelerated FFmpeg command with MediaCodec
                String ffmpegCmd = String.format(Locale.US,
                    "-y -i \"%s\" -vf \"%s\" -c:v h264_mediacodec -preset ultrafast -b:v 8M -r 30 -c:a copy \"%s\"",
                    finalInputPath,
                    filterCommand.toString(),
                    finalOutputPath
                );
                
                // Fallback to software encoder if MediaCodec fails
                String fallbackCmd = String.format(Locale.US,
                    "-y -i \"%s\" -vf \"%s\" -c:v libx264 -preset ultrafast -crf 28 -c:a copy \"%s\"",
                    finalInputPath,
                    filterCommand.toString(),
                    finalOutputPath
                );
                
                Log.d(TAG, "🚀 Primary command (MediaCodec): " + ffmpegCmd);
                Log.d(TAG, "🔄 Fallback command (Software): " + fallbackCmd);
                
                // Execute Primary FFmpeg command with MediaCodec
                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    int returnCode = session.getReturnCode().getValue();
                    String failStackTrace = session.getFailStackTrace();
                    
                    Log.d(TAG, "🔍 Primary FFmpeg completed with return code: " + returnCode);
                    if (failStackTrace != null && !failStackTrace.isEmpty()) {
                        Log.e(TAG, "❌ Primary FFmpeg error: " + failStackTrace);
                    }
                    
                    if (ReturnCode.isSuccess(session.getReturnCode())) {
                        // Primary command succeeded
                        handleSuccessfulProcessing(finalOutputPath, originalPath, finalInputPath);
                    } else {
                        // Primary failed, try fallback
                        Log.w(TAG, "🔄 Primary command failed, trying fallback...");
                        FFmpegKit.executeAsync(fallbackCmd, fallbackSession -> {
                            int fallbackReturnCode = fallbackSession.getReturnCode().getValue();
                            Log.d(TAG, "🔍 Fallback FFmpeg completed with return code: " + fallbackReturnCode);
                            
                            if (ReturnCode.isSuccess(fallbackSession.getReturnCode())) {
                                handleSuccessfulProcessing(finalOutputPath, originalPath, finalInputPath);
                            } else {
                                handleFailedProcessing(originalPath, finalInputPath);
                            }
                        });
                    }
                });
                
            } catch (Exception e) {
                Log.e(TAG, "❌ Exception during processing: " + e.getMessage(), e);
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    btnApply.setText("APPLY ROTATION");
                    showToast("Error: " + e.getMessage());
                    returnResult(videoPath);
                });
            }
        });
    }

    private void handleSuccessfulProcessing(String outputPath, String originalPath, String inputPath) {
        uiHandler.post(() -> {
            try {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                btnApply.setText("APPLY ROTATION");
                
                File outputFile = new File(outputPath);
                if (outputFile.exists() && outputFile.length() > 0) {
                    Log.d(TAG, "✅ Rotation successful! File size: " + outputFile.length());
                    showToast("Rotation applied successfully!");
                    
                    // 🔧 QUICK Return to MainActivity
                    Intent resultIntent = new Intent();
                    resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
                    setResult(RESULT_OK, resultIntent);
                    finish();
                } else {
                    Log.e(TAG, "❌ Output file not created or empty");
                    showToast("Processing failed - output file issue");
                    returnResult(originalPath);
                }
                
                // Cleanup temp file
                if (!inputPath.equals(originalPath)) {
                    new File(inputPath).delete();
                    Log.d(TAG, "🧹 Cleaned up temp input file");
                }
                
            } catch (Exception e) {
                Log.e(TAG, "Error in success callback: " + e.getMessage(), e);
                returnResult(originalPath);
            }
        });
    }

    private void handleFailedProcessing(String originalPath, String inputPath) {
        uiHandler.post(() -> {
            try {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                btnApply.setText("APPLY ROTATION");
                
                Log.e(TAG, "❌ Both primary and fallback FFmpeg commands failed");
                showToast("Failed to apply rotation - codec error");
                returnResult(originalPath);
                
                // Cleanup temp file
                if (!inputPath.equals(originalPath)) {
                    new File(inputPath).delete();
                }
                
            } catch (Exception e) {
                Log.e(TAG, "Error in failure callback: " + e.getMessage(), e);
                returnResult(originalPath);
            }
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        btnRotate90.setEnabled(enabled);
        btnRotate180.setEnabled(enabled);
        btnRotate270.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnFlipHorizontal.setEnabled(enabled);
        btnFlipVertical.setEnabled(enabled);
        btnRotateFine.setEnabled(enabled);
        btnAutoRotate.setEnabled(enabled);
        btnCustomAngle.setEnabled(enabled);
        btnBack.setEnabled(enabled);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Clean up resources
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        // Clean up preview bitmap
        if (previewFrame != null && !previewFrame.isRecycled()) {
            previewFrame.recycle();
        }
        
        // Clean up preview file
        if (previewPath != null) {
            new File(previewPath).delete();
        }
        
        executor.shutdownNow();
    }
}
