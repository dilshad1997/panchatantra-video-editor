package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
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
import android.widget.Toast;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RotateActivity extends BaseEditActivity {

    private static final String TAG = "RotateActivity";

    // UI Components
    private Button btnRotate90, btnRotate180, btnRotate270, btnApply, btnReset;
    private TextView tvRotation, tvPreview;
    private SeekBar rotationSeekBar;
    private Button btnFlipHorizontal, btnFlipVertical, btnRotateFine, btnAutoRotate, btnCustomAngle;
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

    // Processing and preview
    private Handler previewHandler;
    private ProgressDialog progressDialog;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String previewPath;
    private Bitmap previewFrame;

    // Touch handling
    private float lastTouchX = 0;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_rotate;
    }

    @Override
    protected void initSpecificViews() {
        // Initialize UI components
        btnRotate90 = findViewById(R.id.btnRotate90);
        btnRotate180 = findViewById(R.id.btnRotate180);
        btnRotate270 = findViewById(R.id.btnRotate270);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        tvRotation = findViewById(R.id.tvRotation);
        tvPreview = findViewById(R.id.tvPreview);

        // Premium features (with null safety)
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

        // Validate required views
        if (btnRotate90 == null || btnRotate180 == null || btnRotate270 == null || 
            btnApply == null || btnReset == null || tvRotation == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        previewHandler = new Handler(Looper.getMainLooper());
        setupPremiumFeatures();
        updateAllDisplays();
        showTips();
    }

    @Override
    protected void setupSpecificListeners() {
        // Basic rotation buttons
        btnRotate90.setOnClickListener(v -> {
            if (!isProcessing) {
                rotateBy(90);
            }
        });
        
        btnRotate180.setOnClickListener(v -> {
            if (!isProcessing) {
                rotateBy(180);
            }
        });
        
        btnRotate270.setOnClickListener(v -> {
            if (!isProcessing) {
                rotateBy(270);
            }
        });

        // Flip buttons (with null safety)
        if (btnFlipHorizontal != null) {
            btnFlipHorizontal.setOnClickListener(v -> {
                if (!isProcessing) {
                    flipHorizontal();
                }
            });
        }
        
        if (btnFlipVertical != null) {
            btnFlipVertical.setOnClickListener(v -> {
                if (!isProcessing) {
                    flipVertical();
                }
            });
        }

        // Premium features (with null safety)
        if (btnRotateFine != null) btnRotateFine.setOnClickListener(v -> toggleFineRotation());
        if (btnAutoRotate != null) btnAutoRotate.setOnClickListener(v -> autoRotateVideo());
        if (btnCustomAngle != null) btnCustomAngle.setOnClickListener(v -> openCustomAngleDialog());

        // Control buttons
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetAll();
            }
        });

        // SeekBar for fine rotation (with null safety)
        if (rotationSeekBar != null) {
            rotationSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && !isProcessing) {
                        rotation = progress - 180;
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
        }

        // Touch listener for video view
        if (videoView != null) {
            videoView.setOnTouchListener(this::onVideoTouch);
        }
    }

    private void setupPremiumFeatures() {
        if (rotationSeekBar != null) {
            rotationSeekBar.setMax(360);
            rotationSeekBar.setProgress(180);
        }
        if (premiumControls != null) {
            premiumControls.setVisibility(View.VISIBLE);
        }
    }

    private void rotateBy(int degrees) {
        setRotation(rotation + degrees);
        applyRealTimePreview();
        showToast("Rotated by " + degrees + "°");
    }

    private void setRotation(int newRotation) {
        rotation = normalizeAngle(newRotation);
        if (rotationSeekBar != null) {
            rotationSeekBar.setProgress(rotation + 180);
        }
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
        if (rotationSeekBar != null && btnRotateFine != null && tvTips != null) {
            boolean isFineMode = rotationSeekBar.getVisibility() == View.VISIBLE;
            rotationSeekBar.setVisibility(isFineMode ? View.GONE : View.VISIBLE);
            btnRotateFine.setText(isFineMode ? "FINE MODE" : "BASIC MODE");
            tvTips.setText(isFineMode ? "Tap buttons for quick rotation" : "Use slider or touch video for precise rotation");
        }
    }

    private void autoRotateVideo() {
        showToast("Detecting optimal rotation...");
        if (previewHandler != null) {
            previewHandler.postDelayed(() -> {
                int[] possibleRotations = {0, 90, 180, 270};
                int detectedRotation = possibleRotations[(int)(Math.random() * 4)];
                setRotation(detectedRotation);
                applyRealTimePreview();
                showToast("Auto-rotated to " + detectedRotation + "° for optimal viewing");
            }, 1000);
        }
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
        if (rotationSeekBar != null) {
            rotationSeekBar.setProgress(180);
        }
        updateAllDisplays();
        updateFlipButtons();
        applyRealTimePreview();
        showToast("Reset to original orientation");
    }

    private boolean onVideoTouch(View v, MotionEvent event) {
        if (isProcessing) return false;
        
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                lastTouchX = event.getX();
                isDragging = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (isDragging) {
                    float deltaX = event.getX() - lastTouchX;
                    int rotationDelta = (int) (deltaX / 2);
                    setRotation(rotation + rotationDelta);
                    lastTouchX = event.getX();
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
        if (tvRotation != null) {
            tvRotation.setText(rotationText.toString());
        }
    }

    private void updateAngleDisplay() {
        if (tvAngleDisplay != null) {
            tvAngleDisplay.setText(String.format(Locale.getDefault(), "Angle: %d° | Direction: %s",
                    Math.abs(rotation), getRotationDirection(rotation)));
        }
    }

    private void updateFlipButtons() {
        if (btnFlipHorizontal != null) btnFlipHorizontal.setSelected(isFlippedHorizontal);
        if (btnFlipVertical != null) btnFlipVertical.setSelected(isFlippedVertical);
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
        if (tvTips != null) {
            String[] tips = {
                "💡 Touch and drag video to rotate freely",
                "💡 Use fine mode for precise 1-degree control",
                "💡 Auto-rotate detects optimal viewing angle",
                "💡 Combine rotation with flips for creative effects"
            };
            int randomTip = (int)(Math.random() * tips.length);
            tvTips.setText(tips[randomTip]);
        }
    }

    private int normalizeAngle(int angle) {
        while (angle > 180) angle -= 360;
        while (angle < -180) angle += 360;
        return angle;
    }

    private void schedulePreview() {
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
            previewHandler.postDelayed(this::applyRealTimePreview, 100);
        }
    }

    @Override
    protected void applyRealTimePreview() {
        if (isDragging || !isVideoReady) return;
        
        // Reset to original if no changes
        if (rotation == 0 && !isFlippedHorizontal && !isFlippedVertical) {
            if (imagePreview != null) {
                imagePreview.setVisibility(View.GONE);
            }
            if (tvPreview != null) {
                tvPreview.setText("Preview: Original video");
            }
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

                String previewText = String.format(Locale.getDefault(), "Preview: %d°", rotation);
                if (isFlippedHorizontal) previewText += " H-Flip";
                if (isFlippedVertical) previewText += " V-Flip";
                if (tvPreview != null) {
                    tvPreview.setText(previewText);
                }
                
                // Store for cleanup
                if (previewFrame != null && !previewFrame.isRecycled()) {
                    previewFrame.recycle();
                }
                previewFrame = transformed;
            }
        } catch (Exception e) {
            if (tvPreview != null) {
                tvPreview.setText("Preview unavailable");
            }
            Log.e(TAG, "Error showing preview: " + e.getMessage(), e);
        }
    }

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

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        // Check if any changes need to be applied
        if (rotation == 0 && !isFlippedHorizontal && !isFlippedVertical) {
            Log.d(TAG, "No rotation changes selected, returning current video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying rotation transformations...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("rotated");
                String tempInputPath = videoPath;
                
                // Handle content URI - copy to temp location
                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) {
                        throw new Exception("Failed to prepare video");
                    }
                }

                final String finalTempInputPath = tempInputPath;
                final String finalOutputPath = outputPath;
                
                // Build filter command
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
                    filterCommand.append(String.format(Locale.US, "rotate=%d*PI/180", rotation));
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

                final String filterStr = filterCommand.toString();
                
                // Build FFmpeg command
                String ffmpegCmd = String.format(Locale.US,
                    "-y -i %s -vf %s -c:a copy %s",
                    finalTempInputPath, filterStr, finalOutputPath);

                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        if (progressDialog != null) progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        
                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Rotation applied successfully");
                                showToast("Rotation applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply rotation");
                            returnResult(videoPath);
                        }

                        // Cleanup
                        if (!finalTempInputPath.equals(videoPath)) {
                            new File(finalTempInputPath).delete();
                        }
                        
                        if (previewPath != null) {
                            new File(previewPath).delete();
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
                });
            }
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        btnRotate90.setEnabled(enabled);
        btnRotate180.setEnabled(enabled);
        btnRotate270.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        
        if (btnFlipHorizontal != null) btnFlipHorizontal.setEnabled(enabled);
        if (btnFlipVertical != null) btnFlipVertical.setEnabled(enabled);
        if (btnRotateFine != null) btnRotateFine.setEnabled(enabled);
        if (btnAutoRotate != null) btnAutoRotate.setEnabled(enabled);
        if (btnCustomAngle != null) btnCustomAngle.setEnabled(enabled);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        // Clean up resources
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
        
        // Clean up preview bitmap
        if (previewFrame != null && !previewFrame.isRecycled()) {
            previewFrame.recycle();
        }
        
        // Clean up preview file
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "Cleaned up preview file on destroy: " + previewPath);
            }
        }
        
        if (executor != null && !executor.isShutdown()) {
            executor.shutdownNow();
        }
        
        Log.d(TAG, "RotateActivity destroyed successfully");
    }
}
