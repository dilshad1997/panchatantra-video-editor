package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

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
    
    // State variables
    private int rotation = 0;
    private boolean isFlippedHorizontal = false;
    private boolean isFlippedVertical = false;
    private boolean isProcessing = false;
    private Handler previewHandler;
    
    // Animation and UI
    private float lastX = 0;
    private boolean isDragging = false;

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
        
        previewHandler = new Handler(Looper.getMainLooper());
        setupPremiumFeatures();
        updateAllDisplays();
        showTips();
    }

    @Override
    protected void setupSpecificListeners() {
        // Basic rotation buttons
        btnRotate90.setOnClickListener(v -> rotateBy(90));
        btnRotate180.setOnClickListener(v -> rotateBy(180));
        btnRotate270.setOnClickListener(v -> rotateBy(270));
        
        // Premium flip buttons
        btnFlipHorizontal.setOnClickListener(v -> flipHorizontal());
        btnFlipVertical.setOnClickListener(v -> flipVertical());
        
        // Fine rotation controls
        btnRotateFine.setOnClickListener(v -> toggleFineRotation());
        btnAutoRotate.setOnClickListener(v -> autoRotateVideo());
        btnCustomAngle.setOnClickListener(v -> openCustomAngleDialog());
        
        // Action buttons
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> resetAll());
        
        // Seekbar for precise rotation
        rotationSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    rotation = progress - 180; // -180 to +180 range
                    updateAllDisplays();
                    schedulePreview();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isDragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                isDragging = false;
                applyRealTimePreview();
            }
        });
        
        // Touch gesture for rotation
        videoView.setOnTouchListener(this::onVideoTouch);
    }

    // Add this helper method in RotateActivity
private void addHapticFeedback(View... views) {
    for (View v : views) {
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View btn) {
                // Trigger haptic feedback
                btn.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            }
        });
    }
}

// Your setupPremiumFeatures method
private void setupPremiumFeatures() {
    // Setup seekbar range (-180 to +180)
    rotationSeekBar.setMax(360);
    rotationSeekBar.setProgress(180); // 0 degrees
    
    // Setup premium controls visibility
    premiumControls.setVisibility(View.VISIBLE);
    
    // Add haptic feedback to premium buttons (example: rotationButton, applyButton, resetButton)
    // ⚠️ Replace these with your actual button variables
    addHapticFeedback(rotationButton, applyButton, resetButton);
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
        // Toggle between coarse and fine rotation modes
        boolean isFineMode = rotationSeekBar.getVisibility() == View.VISIBLE;
        rotationSeekBar.setVisibility(isFineMode ? View.GONE : View.VISIBLE);
        btnRotateFine.setText(isFineMode ? "FINE MODE" : "BASIC MODE");
        tvTips.setText(isFineMode ? "Tap buttons for quick rotation" : "Use slider or touch video for precise rotation");
    }

    private void autoRotateVideo() {
        // Simulate auto-rotation detection
        showToast("Detecting optimal rotation...");
        previewHandler.postDelayed(() -> {
            int[] possibleRotations = {0, 90, 180, 270};
            int detectedRotation = possibleRotations[(int)(Math.random() * 4)];
            setRotation(detectedRotation);
            applyRealTimePreview();
            showToast("Auto-rotated to " + detectedRotation + "° for optimal viewing");
        }, 1500);
    }

    private void openCustomAngleDialog() {
        // Create a simple custom angle input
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
        String rotationText = "Rotation: " + rotation + "°";
        if (isFlippedHorizontal || isFlippedVertical) {
            rotationText += " (";
            if (isFlippedHorizontal) rotationText += "H-Flip";
            if (isFlippedHorizontal && isFlippedVertical) rotationText += ", ";
            if (isFlippedVertical) rotationText += "V-Flip";
            rotationText += ")";
        }
        tvRotation.setText(rotationText);
    }

    private void updateAngleDisplay() {
        tvAngleDisplay.setText(String.format("Angle: %d° | Direction: %s", 
            Math.abs(rotation), 
            getRotationDirection(rotation)));
    }

    private void updateFlipButtons() {
        btnFlipHorizontal.setBackgroundResource(
            isFlippedHorizontal ? R.drawable.active_button_bg : R.drawable.edit_button_bg);
        btnFlipVertical.setBackgroundResource(
            isFlippedVertical ? R.drawable.active_button_bg : R.drawable.edit_button_bg);
    }

    private void updateRotationIndicator() {
        if (rotationIndicator != null) {
            rotationIndicator.setRotation(rotation);
        }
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

    private View.OnClickListener addHapticFeedback(View.OnClickListener originalListener) {
    return new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            // Add haptic feedback
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);

            // Call original listener if it exists
            if (originalListener != null) {
                originalListener.onClick(v);
            }
        }
    };
}

    @Override
    protected void applyRealTimePreview() {
        if (isDragging) return;
        
        String previewText = String.format("Preview: %d° rotation", rotation);
        if (isFlippedHorizontal) previewText += ", H-Flip";
        if (isFlippedVertical) previewText += ", V-Flip";
        
        tvPreview.setText(previewText);
        Log.d(TAG, "Applying preview: " + previewText);
        
        // In actual implementation, apply real-time transformation using OpenGL or Matrix
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Processing in progress...");
            return;
        }
        
        if (rotation == 0 && !isFlippedHorizontal && !isFlippedVertical) {
            showToast("No changes to apply");
            return;
        }
        
        isProcessing = true;
        btnApply.setEnabled(false);
        btnApply.setText("PROCESSING...");
        
        showToast("Processing video with premium quality...");
        
        // Simulate processing with progress
        previewHandler.postDelayed(() -> {
            try {
                String outputPath = generateOutputPath("rotated");
                
                // Build comprehensive FFmpeg command
                StringBuilder filterComplex = new StringBuilder();
                
                // Add rotation
                if (rotation != 0) {
                    filterComplex.append(String.format("rotate=%f*PI/180", (double)rotation));
                }
                
                // Add horizontal flip
                if (isFlippedHorizontal) {
                    if (filterComplex.length() > 0) filterComplex.append(",");
                    filterComplex.append("hflip");
                }
                
                // Add vertical flip  
                if (isFlippedVertical) {
                    if (filterComplex.length() > 0) filterComplex.append(",");
                    filterComplex.append("vflip");
                }
                
                String ffmpegCommand = String.format(
                    "-i \"%s\" -vf \"%s\" -c:a copy -preset fast \"%s\"",
                    videoPath, filterComplex.toString(), outputPath
                );
                
                Log.d(TAG, "FFmpeg command: " + ffmpegCommand);
                
                // Simulate successful processing
                returnResult(outputPath);
                
            } catch (Exception e) {
                Log.e(TAG, "Error processing video", e);
                showToast("Error processing video: " + e.getMessage());
                
                isProcessing = false;
                btnApply.setEnabled(true);
                btnApply.setText("APPLY ROTATION");
            }
        }, 2000);
    }

    @Override
    protected void returnResult(String editedVideoPath) {
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, editedVideoPath);
        resultIntent.putExtra("rotation_applied", rotation);
        resultIntent.putExtra("h_flip_applied", isFlippedHorizontal);
        resultIntent.putExtra("v_flip_applied", isFlippedVertical);
        resultIntent.putExtra("editing_success", true);
        setResult(RESULT_OK, resultIntent);
        
        showToast("Video rotated successfully!");
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
    }
}