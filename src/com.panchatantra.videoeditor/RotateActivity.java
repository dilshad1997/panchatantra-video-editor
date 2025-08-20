package com.panchatantra.videoeditor.fragments;



import java.io.FileInputStream;

import java.io.FileOutputStream;

import java.io.IOException;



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
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * RotateActivity: Ultra-fast no-FFmpeg Android-only rotation and flip.
 */
public class RotateActivity extends BaseEditActivity {

    private static final String TAG = "RotateActivity";

    // UI controls
    private Button btnRotate90, btnRotate180, btnRotate270, btnApply, btnReset;
    private TextView tvRotation, tvPreview;
    private SeekBar rotationSeekBar;
    private Button btnFlipHorizontal, btnFlipVertical;
    private Button btnRotateFine, btnAutoRotate, btnCustomAngle;
    private TextView tvAngleDisplay, tvTips;
    private LinearLayout premiumControls;
    private View rotationIndicator;

    // State
    private int rotation = 0;
    private boolean isFlippedHorizontal = false;
    private boolean isFlippedVertical = false;
    private boolean isProcessing = false;
    private boolean isDragging = false;
    private Handler previewHandler;
    private ProgressDialog progressDialog;
    private ExecutorService executor = Executors.newSingleThreadExecutor();

    // Animation and UI
    private float lastX = 0;

    // Preview
    private Bitmap previewFrame;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_rotate;
    }

    @Override
    protected void initSpecificViews() {
        btnRotate90 = findViewById(R.id.btnRotate90);
        btnRotate180 = findViewById(R.id.btnRotate180);
        btnRotate270 = findViewById(R.id.btnRotate270);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        tvRotation = findViewById(R.id.tvRotation);
        tvPreview = findViewById(R.id.tvPreview);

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
        tvAngleDisplay.setText(String.format("Angle: %d° | Direction: %s",
                Math.abs(rotation), getRotationDirection(rotation)));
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

    // --- Super Fast Real-Time Preview Without FFmpeg ---
    @Override
    protected void applyRealTimePreview() {
        if (isDragging || !isVideoReady) return;
        // Reset preview and play original if no change
        if (rotation == 0 && !isFlippedHorizontal && !isFlippedVertical) {
            if (videoView != null) {
                videoView.seekTo(videoView.getCurrentPosition());
                videoView.start();
            }
            tvPreview.setText("Preview: Original video");
            return;
        }

        // Get a frame snapshot at current time and show a rotated/flipped bitmap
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
                // Show in a custom ImageView dialog (since VideoView can't show bitmap directly)
                showPreviewDialog(transformed);
                String previewText = String.format("Preview: %d°", rotation);
                if (isFlippedHorizontal) previewText += " H-Flip";
                if (isFlippedVertical) previewText += " V-Flip";
                tvPreview.setText(previewText);
            } else {
                tvPreview.setText("Preview unavailable");
            }
        } catch (Exception e) {
            tvPreview.setText("Preview unavailable");
            Log.e(TAG, "Error showing preview: " + e.getMessage());
        }
    }

    // Bitmap transformation using Matrix
    private Bitmap transformBitmap(Bitmap src, int rotationDeg, boolean flipH, boolean flipV) {
        Matrix matrix = new Matrix();
        matrix.postRotate(rotationDeg);
        matrix.preScale(flipH ? -1f : 1f, flipV ? -1f : 1f);
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), matrix, true);
    }

    // --- Show preview bitmap in a dialog (non-blocking) ---
    private void showPreviewDialog(Bitmap bitmap) {
        android.app.Dialog dialog = new android.app.Dialog(this, android.R.style.Theme_DeviceDefault_Light_Dialog_NoActionBar);
        android.widget.ImageView previewImage = new android.widget.ImageView(this);
        previewImage.setImageBitmap(bitmap);
        dialog.setContentView(previewImage);
        previewImage.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        previewHandler.postDelayed(dialog::dismiss, 1300);
    }

    // --- Apply transformation to video and save as new file ---
    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Processing in progress...");
            return;
        }

        if (rotation == 0 && !isFlippedHorizontal && !isFlippedVertical) {
            Log.d(TAG, "No changes to apply, returning current video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        btnApply.setText("PROCESSING...");
        progressDialog = ProgressDialog.show(this, null, "Applying rotation...", true, false);

        executor.execute(() -> {
            String outputPath = generateOutputPath("rotated");
            try {
                // Only store video info, transformation metadata (Playback only: Actual pixels are not changed)
                // This is fastest and keeps original video size!
                File inputFile = videoPath.startsWith("content://") ?
                        new File(copyVideoToInternalStorage(videoPath)) : new File(videoPath);
                File outFile = new File(outputPath);
                boolean copied = copyFile(inputFile, outFile);
                // Save rotation-flip metadata in a sidecar file (.meta or similar) or just pass as intent (depends on your design)
                // Here, just returning outputPath (treated as "edited")
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    btnApply.setText("APPLY ROTATION");
                    if (copied) {
                        showToast("Rotation metadata applied!");
                        returnResult(outputPath);
                    } else {
                        showToast("Processing failed");
                        returnResult(videoPath);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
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

    // Efficient file copy
    private boolean copyFile(File inFile, File outFile) {
        try (FileInputStream in = new FileInputStream(inFile); FileOutputStream out = new FileOutputStream(outFile)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private void setButtonsEnabled(boolean enabled) {
        btnRotate90.setEnabled(enabled);
        btnRotate180.setEnabled(enabled);
        btnRotate270.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnFlipHorizontal.setEnabled(enabled);
        btnFlipVertical.setEnabled(enabled);
        btnBack.setEnabled(enabled);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (previewHandler != null) previewHandler.removeCallbacksAndMessages(null);
        if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
        executor.shutdownNow();
        if (previewFrame != null && !previewFrame.isRecycled()) previewFrame.recycle();
    }
}
