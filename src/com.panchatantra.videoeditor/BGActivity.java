package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.Toast;
import android.widget.VideoView;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BGActivity extends BaseEditActivity {

    private static final String TAG = "BGActivity";
    private static final int REQUEST_GREEN_SCREEN_VIDEO = 200;

    // UI Components
    private Button btnSelectGreenVideo, btnApply, btnReset;
    private TextView tvGreenVideoStatus, tvChromaSettings;
    private SeekBar seekSimilarity, seekBlend;
    private ImageView previewOverlay;
    private VideoView overlayVideoView;

    // State variables
    private String greenScreenVideoPath;
    private boolean isProcessing = false;
    private float similarity = 0.3f; // Chroma key similarity
    private float blend = 0.1f; // Chroma key blend
    private String chromaColor = "0x00ff00"; // Green color

    // Processing and preview
    private ProgressDialog progressDialog;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Handler previewHandler;
    private String previewPath;
    private Bitmap previewBitmap;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_bg;
    }

    @Override
    protected void initSpecificViews() {
        // Initialize UI components
        btnSelectGreenVideo = findViewById(R.id.btnSelectGreenVideo);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        tvGreenVideoStatus = findViewById(R.id.tvGreenVideoStatus);
        tvChromaSettings = findViewById(R.id.tvChromaSettings);
        seekSimilarity = findViewById(R.id.seekSimilarity);
        seekBlend = findViewById(R.id.seekBlend);
        previewOverlay = findViewById(R.id.previewOverlay);
        overlayVideoView = findViewById(R.id.overlayVideoView);

        // Validate required views
        if (btnSelectGreenVideo == null || btnApply == null || btnReset == null || tvGreenVideoStatus == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        previewHandler = new Handler(Looper.getMainLooper());
        setupChromaControls();
        updateGreenVideoStatus();
        updateChromaSettings();
    }

    @Override
    protected void setupSpecificListeners() {
        btnSelectGreenVideo.setOnClickListener(v -> {
            if (!isProcessing) {
                selectGreenScreenVideo();
            }
        });

        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChromaKey();
            }
        });

        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetChromaKey();
            }
        });

        // Similarity SeekBar
        if (seekSimilarity != null) {
            seekSimilarity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && !isProcessing) {
                        similarity = progress / 100.0f; // 0.0 to 1.0
                        updateChromaSettings();
                        schedulePreview();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) { applyRealTimePreview(); }
            });
        }

        // Blend SeekBar
        if (seekBlend != null) {
            seekBlend.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && !isProcessing) {
                        blend = progress / 100.0f; // 0.0 to 1.0
                        updateChromaSettings();
                        schedulePreview();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) { applyRealTimePreview(); }
            });
        }
    }

    private void setupChromaControls() {
        if (seekSimilarity != null) {
            seekSimilarity.setMax(100);
            seekSimilarity.setProgress((int)(similarity * 100));
        }
        if (seekBlend != null) {
            seekBlend.setMax(100);
            seekBlend.setProgress((int)(blend * 100));
        }
    }

    private void selectGreenScreenVideo() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, REQUEST_GREEN_SCREEN_VIDEO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == REQUEST_GREEN_SCREEN_VIDEO && resultCode == RESULT_OK && data != null) {
            Uri videoUri = data.getData();
            if (videoUri != null) {
                handleGreenScreenVideoSelection(videoUri);
            }
        }
    }

    private void handleGreenScreenVideoSelection(Uri videoUri) {
        try {
            getContentResolver().takePersistableUriPermission(videoUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            greenScreenVideoPath = videoUri.toString();
            
            Log.d(TAG, "Green screen video selected: " + greenScreenVideoPath);
            updateGreenVideoStatus();
            showToast("Green screen video selected successfully!");
            
            // Load overlay video for preview
            setupOverlayVideo();
            applyRealTimePreview();
            
        } catch (Exception e) {
            Log.e(TAG, "Error handling green screen video selection: " + e.getMessage(), e);
            showToast("Failed to load green screen video");
        }
    }

    private void setupOverlayVideo() {
        if (overlayVideoView != null && greenScreenVideoPath != null) {
            try {
                overlayVideoView.setVideoURI(Uri.parse(greenScreenVideoPath));
                overlayVideoView.setOnPreparedListener(mp -> {
                    mp.setLooping(true);
                    mp.setVideoScalingMode(android.media.MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);
                    overlayVideoView.start();
                    
                    // Sync with main video
                    if (videoView != null && videoView.getCurrentPosition() > 0) {
                        overlayVideoView.seekTo(videoView.getCurrentPosition());
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error setting up overlay video: " + e.getMessage(), e);
            }
        }
    }

    private void updateGreenVideoStatus() {
        if (tvGreenVideoStatus != null) {
            if (greenScreenVideoPath != null) {
                tvGreenVideoStatus.setText("✅ Green screen video selected");
                tvGreenVideoStatus.setTextColor(Color.GREEN);
            } else {
                tvGreenVideoStatus.setText("❌ No green screen video selected");
                tvGreenVideoStatus.setTextColor(Color.RED);
            }
        }
    }

    private void updateChromaSettings() {
        if (tvChromaSettings != null) {
            tvChromaSettings.setText(String.format(Locale.getDefault(), 
                "Chroma Key - Similarity: %.1f%%, Blend: %.1f%%", 
                similarity * 100, blend * 100));
        }
    }

    private void schedulePreview() {
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
            previewHandler.postDelayed(this::applyRealTimePreview, 200);
        }
    }

    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady || greenScreenVideoPath == null) return;

        try {
            // Generate preview bitmap with chroma key effect
            generateChromaPreviewBitmap();
        } catch (Exception e) {
            Log.e(TAG, "Error generating chroma preview: " + e.getMessage(), e);
        }
    }

    private void generateChromaPreviewBitmap() {
        try {
            // Get current frame from main video
            int currentPos = videoView.getCurrentPosition();
            MediaMetadataRetriever mainRetriever = new MediaMetadataRetriever();
            
            if (videoPath.startsWith("content://")) {
                mainRetriever.setDataSource(this, Uri.parse(videoPath));
            } else {
                mainRetriever.setDataSource(videoPath);
            }
            
            Bitmap mainFrame = mainRetriever.getFrameAtTime(currentPos * 1000, 
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            mainRetriever.release();

            // Get current frame from green screen video
            MediaMetadataRetriever overlayRetriever = new MediaMetadataRetriever();
            overlayRetriever.setDataSource(this, Uri.parse(greenScreenVideoPath));
            
            Bitmap overlayFrame = overlayRetriever.getFrameAtTime(currentPos * 1000, 
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            overlayRetriever.release();

            if (mainFrame != null && overlayFrame != null) {
                // Apply chroma key effect
                Bitmap result = applyChromaKeyToBitmap(mainFrame, overlayFrame);
                
                // Display preview
                if (previewOverlay != null) {
                    previewOverlay.setImageBitmap(result);
                    previewOverlay.setVisibility(View.VISIBLE);
                    previewOverlay.setAlpha(0.7f); // Semi-transparent overlay
                }
                
                // Cleanup
                if (previewBitmap != null && !previewBitmap.isRecycled()) {
                    previewBitmap.recycle();
                }
                previewBitmap = result;
                
                mainFrame.recycle();
                overlayFrame.recycle();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in generateChromaPreviewBitmap: " + e.getMessage(), e);
        }
    }

    private Bitmap applyChromaKeyToBitmap(Bitmap background, Bitmap overlay) {
        Bitmap result = Bitmap.createBitmap(background.getWidth(), background.getHeight(), 
            Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        
        // Draw background
        canvas.drawBitmap(background, 0, 0, paint);
        
        // Process overlay with chroma key (simplified version)
        Bitmap processedOverlay = removeGreenScreen(overlay);
        
        // Draw processed overlay
        canvas.drawBitmap(processedOverlay, 0, 0, paint);
        
        processedOverlay.recycle();
        return result;
    }

    private Bitmap removeGreenScreen(Bitmap overlay) {
        int width = overlay.getWidth();
        int height = overlay.getHeight();
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        
        int[] pixels = new int[width * height];
        overlay.getPixels(pixels, 0, width, 0, 0, width, height);
        
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            int red = Color.red(pixel);
            int green = Color.green(pixel);
            int blue = Color.blue(pixel);
            
            // Check if pixel is close to green screen color
            if (isGreenScreenColor(red, green, blue)) {
                pixels[i] = Color.TRANSPARENT;
            }
        }
        
        result.setPixels(pixels, 0, width, 0, 0, width, height);
        return result;
    }

    private boolean isGreenScreenColor(int red, int green, int blue) {
        // Simple green screen detection (can be improved)
        return green > red + 50 && green > blue + 50 && green > 100;
    }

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
                
                // Build FFmpeg command with chroma key
                String ffmpegCmd = String.format(Locale.US,
                    "-i %s -i %s -filter_complex " +
                    "'[1:v]colorkey=%s:%.2f:%.2f[ckout];[0:v][ckout]overlay=0:0[out]' " +
                    "-map '[out]' -c:v libx264 -preset ultrafast -crf 23 -c:a copy %s",
                    finalMainPath, finalGreenPath, chromaColor, similarity, blend, finalOutputPath);

                Log.d(TAG, "FFmpeg chroma key command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        if (progressDialog != null) progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        
                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Chroma key applied successfully");
                                showToast("Green screen effect applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply chroma key");
                            returnResult(videoPath);
                        }

                        // Cleanup temp files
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

    private void resetChromaKey() {
        greenScreenVideoPath = null;
        similarity = 0.3f;
        blend = 0.1f;
        
        if (seekSimilarity != null) seekSimilarity.setProgress(30);
        if (seekBlend != null) seekBlend.setProgress(10);
        if (previewOverlay != null) previewOverlay.setVisibility(View.GONE);
        if (overlayVideoView != null) overlayVideoView.setVisibility(View.GONE);
        
        updateGreenVideoStatus();
        updateChromaSettings();
        showToast("Chroma key settings reset");
    }

    private void setButtonsEnabled(boolean enabled) {
        btnSelectGreenVideo.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        
        if (seekSimilarity != null) seekSimilarity.setEnabled(enabled);
        if (seekBlend != null) seekBlend.setEnabled(enabled);
    }

    private void cleanupTempFiles(String mainPath, String greenPath) {
        try {
            if (!mainPath.equals(videoPath)) {
                new File(mainPath).delete();
            }
            if (!greenPath.equals(greenScreenVideoPath)) {
                new File(greenPath).delete();
            }
            if (previewPath != null) {
                new File(previewPath).delete();
            }
        } catch (Exception e) {
            Log.w(TAG, "Error cleaning temp files: " + e.getMessage());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
        
        if (previewBitmap != null && !previewBitmap.isRecycled()) {
            previewBitmap.recycle();
        }
        
        cleanupTempFiles("", "");
        
        if (executor != null && !executor.isShutdown()) {
            executor.shutdownNow();
        }
        
        Log.d(TAG, "BGActivity destroyed successfully");
    }
}
