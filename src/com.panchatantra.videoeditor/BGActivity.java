package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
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

    // UI Components - EXACT XML IDs
    private TextView tvBgStatus;
    private FrameLayout videoContainer;
    private VideoView backgroundVideoView, greenScreenVideoView;
    private Button btnSelectOverlay, btnReset, btnPreview, btnApply;
    private TextView tvSimilarity, tvBlend;
    private SeekBar seekBarSimilarity, seekBarBlend;
    private ImageButton btnBgNone, btnBgColor1, btnBgColor2, btnBgColor3;

    // State variables
    private String greenScreenVideoPath;
    private boolean isProcessing = false;
    private float similarity = 0.1f; // 10% default
    private float blend = 0.0f; // 0% default
    private String chromaColor = "0x00ff00"; // Green color
    private String selectedBgColor = null;

    // Processing and preview
    private ProgressDialog progressDialog;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String previewPath;
    
    // 🔧 NEW: Overlay sync variables
    private Handler syncHandler;
    private Runnable syncRunnable;
    private boolean shouldSync = false;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_bg;
    }

    @Override
    protected void initSpecificViews() {
        // Initialize UI components with EXACT XML IDs
        tvBgStatus = findViewById(R.id.tvBgStatus);
        videoContainer = findViewById(R.id.videoContainer);
        backgroundVideoView = findViewById(R.id.backgroundVideoView);
        greenScreenVideoView = findViewById(R.id.greenScreenVideoView);
        
        btnSelectOverlay = findViewById(R.id.btnSelectOverlay);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        btnApply = findViewById(R.id.btnApply);
        
        tvSimilarity = findViewById(R.id.tvSimilarity);
        tvBlend = findViewById(R.id.tvBlend);
        seekBarSimilarity = findViewById(R.id.seekBarSimilarity);
        seekBarBlend = findViewById(R.id.seekBarBlend);
        
        btnBgNone = findViewById(R.id.btnBgNone);
        btnBgColor1 = findViewById(R.id.btnBgColor1);
        btnBgColor2 = findViewById(R.id.btnBgColor2);
        btnBgColor3 = findViewById(R.id.btnBgColor3);

        // Validate required views
        if (tvBgStatus == null || btnSelectOverlay == null || btnApply == null || 
            btnReset == null || btnPreview == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        // 🔧 Initialize sync handler
        syncHandler = new Handler(Looper.getMainLooper());
        
        setupChromaControls();
        updateBgStatus();
        updateChromaSettings();
    }

    @Override
    protected void setupSpecificListeners() {
        // Green screen video selection
        btnSelectOverlay.setOnClickListener(v -> {
            if (!isProcessing) {
                selectGreenScreenVideo();
            }
        });

        // Action buttons
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChromaKey();
            }
        });

        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                applyRealTimePreview();
            }
        });

        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetChromaKey();
            }
        });

        // Similarity SeekBar
        if (seekBarSimilarity != null) {
            seekBarSimilarity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && !isProcessing) {
                        similarity = progress / 100.0f; // Convert to 0.0-1.0
                        updateChromaSettings();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {
                    if (greenScreenVideoPath != null) {
                        applyRealTimePreview();
                    }
                }
            });
        }

        // Blend SeekBar
        if (seekBarBlend != null) {
            seekBarBlend.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && !isProcessing) {
                        blend = progress / 100.0f; // Convert to 0.0-1.0
                        updateChromaSettings();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {
                    if (greenScreenVideoPath != null) {
                        applyRealTimePreview();
                    }
                }
            });
        }

        // Background selection buttons
        btnBgNone.setOnClickListener(v -> selectBackground(null));
        btnBgColor1.setOnClickListener(v -> selectBackground("#FF5722"));
        btnBgColor2.setOnClickListener(v -> selectBackground("#2196F3"));
        btnBgColor3.setOnClickListener(v -> selectBackground("#4CAF50"));
    }

    private void setupChromaControls() {
        if (seekBarSimilarity != null) {
            seekBarSimilarity.setMax(100);
            seekBarSimilarity.setProgress((int)(similarity * 100)); // 10%
        }
        if (seekBarBlend != null) {
            seekBarBlend.setMax(100);
            seekBarBlend.setProgress((int)(blend * 100)); // 0%
        }
    }

    private void selectGreenScreenVideo() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, REQUEST_GREEN_SCREEN_VIDEO);
    }

    private void selectBackground(String bgColor) {
        selectedBgColor = bgColor;
        updateBgStatus();
        
        // Update background selection visual feedback
        resetBackgroundButtons();
        if (bgColor == null && btnBgNone != null) {
            btnBgNone.setAlpha(1.0f);
        } else if ("#FF5722".equals(bgColor) && btnBgColor1 != null) {
            btnBgColor1.setAlpha(1.0f);
        } else if ("#2196F3".equals(bgColor) && btnBgColor2 != null) {
            btnBgColor2.setAlpha(1.0f);
        } else if ("#4CAF50".equals(bgColor) && btnBgColor3 != null) {
            btnBgColor3.setAlpha(1.0f);
        }
        
        if (greenScreenVideoPath != null) {
            applyRealTimePreview();
        }
    }

    private void resetBackgroundButtons() {
        if (btnBgNone != null) btnBgNone.setAlpha(0.6f);
        if (btnBgColor1 != null) btnBgColor1.setAlpha(0.6f);
        if (btnBgColor2 != null) btnBgColor2.setAlpha(0.6f);
        if (btnBgColor3 != null) btnBgColor3.setAlpha(0.6f);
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
            updateBgStatus();
            showToast("Green screen video selected successfully!");
            
            // 🔧 FIXED: Setup overlay video view properly
            setupOverlayVideo();
            
        } catch (Exception e) {
            Log.e(TAG, "Error handling green screen video selection: " + e.getMessage(), e);
            showToast("Failed to load green screen video");
        }
    }

    // 🔧 KEY FIX: Proper overlay video setup
    private void setupOverlayVideo() {
        if (greenScreenVideoView != null && greenScreenVideoPath != null) {
            try {
                // 🔧 CRITICAL: Make overlay video visible and on top
                greenScreenVideoView.setVisibility(View.VISIBLE);
                greenScreenVideoView.setZOrderOnTop(true); // Ensures it renders on top
                
                greenScreenVideoView.setVideoURI(Uri.parse(greenScreenVideoPath));
                greenScreenVideoView.setOnPreparedListener(mp -> {
                    mp.setLooping(true);
                    
                    // 🔧 Start sync with main video
                    startVideoSync();
                    
                    Log.d(TAG, "✅ Green screen video prepared and synced");
                    showToast("Green screen overlay ready!");
                });
                
                greenScreenVideoView.setOnErrorListener((mp, what, extra) -> {
                    Log.e(TAG, "Green screen video error: " + what);
                    showToast("Error loading green screen video");
                    return true;
                });
                
                // 🔧 Enable touch for moving overlay
                setupOverlayTouch();
                
            } catch (Exception e) {
                Log.e(TAG, "Error setting up overlay video: " + e.getMessage(), e);
            }
        }
    }

    // 🔧 NEW: Video synchronization between main and overlay
    private void startVideoSync() {
        shouldSync = true;
        
        syncRunnable = new Runnable() {
            @Override
            public void run() {
                if (shouldSync && videoView != null && greenScreenVideoView != null) {
                    try {
                        // Sync play state
                        if (videoView.isPlaying() && !greenScreenVideoView.isPlaying()) {
                            greenScreenVideoView.start();
                        } else if (!videoView.isPlaying() && greenScreenVideoView.isPlaying()) {
                            greenScreenVideoView.pause();
                        }
                        
                        // Sync position (less frequently to avoid glitches)
                        if (videoView.isPlaying()) {
                            int mainPos = videoView.getCurrentPosition();
                            int overlayPos = greenScreenVideoView.getCurrentPosition();
                            
                            // Only seek if difference is significant
                            if (Math.abs(mainPos - overlayPos) > 200) {
                                greenScreenVideoView.seekTo(mainPos);
                            }
                        }
                        
                    } catch (Exception e) {
                        Log.e(TAG, "Error in video sync: " + e.getMessage());
                    }
                    
                    // Continue syncing
                    if (shouldSync && syncHandler != null) {
                        syncHandler.postDelayed(this, 100); // Sync every 100ms
                    }
                }
            }
        };
        
        if (syncHandler != null) {
            syncHandler.post(syncRunnable);
        }
    }

    private void stopVideoSync() {
        shouldSync = false;
        if (syncHandler != null && syncRunnable != null) {
            syncHandler.removeCallbacks(syncRunnable);
        }
    }

    // 🔧 NEW: Touch handler for moving overlay
    private void setupOverlayTouch() {
        if (greenScreenVideoView != null) {
            greenScreenVideoView.setOnTouchListener(new View.OnTouchListener() {
                private float dX, dY;
                
                @Override
                public boolean onTouch(View view, MotionEvent event) {
                    switch (event.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            dX = view.getX() - event.getRawX();
                            dY = view.getY() - event.getRawY();
                            return true;
                            
                        case MotionEvent.ACTION_MOVE:
                            view.setX(event.getRawX() + dX);
                            view.setY(event.getRawY() + dY);
                            return true;
                            
                        default:
                            return false;
                    }
                }
            });
        }
    }

    private void updateBgStatus() {
        if (tvBgStatus != null) {
            if (greenScreenVideoPath != null) {
                String bgText = selectedBgColor != null ? 
                    "Status: Green screen video + background selected" : 
                    "Status: Green screen video selected, choose background";
                tvBgStatus.setText(bgText);
                tvBgStatus.setTextColor(Color.GREEN);
            } else {
                tvBgStatus.setText("Status: Select green screen video");
                tvBgStatus.setTextColor(Color.WHITE);
            }
        }
    }

    private void updateChromaSettings() {
        if (tvSimilarity != null) {
            tvSimilarity.setText(String.format(Locale.getDefault(), 
                "Similarity: %d%%", (int)(similarity * 100)));
        }
        if (tvBlend != null) {
            tvBlend.setText(String.format(Locale.getDefault(), 
                "Blend: %d%%", (int)(blend * 100)));
        }
    }

    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady || greenScreenVideoPath == null) {
            showToast("Please select green screen video first");
            return;
        }
        
        // 🔧 Simple preview by adjusting overlay video alpha/transparency
        if (greenScreenVideoView != null) {
            float alpha = 0.9f - (similarity * 0.3f);
            greenScreenVideoView.setAlpha(alpha);
        }
        
        showToast("Preview updated - Similarity: " + (int)(similarity * 100) + 
                 "%, Blend: " + (int)(blend * 100) + "%");
    }

    // REQUIRED: Implement abstract method from BaseEditActivity
    @Override
    protected void applyChanges() {
        applyChromaKey();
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
                String bgFilter = selectedBgColor != null ? 
                    String.format("color=c=%s:size=640x480:d=10[bg];[bg]", selectedBgColor) : 
                    "";
                
                String ffmpegCmd = String.format(Locale.US,
                    "-i %s -i %s -filter_complex " +
                    "'[1:v]colorkey=%s:%.2f:%.2f[ckout];[0:v][ckout]overlay[out]' " +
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
        // Stop video sync
        stopVideoSync();
        
        greenScreenVideoPath = null;
        selectedBgColor = null;
        similarity = 0.1f;
        blend = 0.0f;
        
        if (seekBarSimilarity != null) seekBarSimilarity.setProgress(10);
        if (seekBarBlend != null) seekBarBlend.setProgress(0);
        if (greenScreenVideoView != null) {
            greenScreenVideoView.setVisibility(View.GONE);
            greenScreenVideoView.stopPlayback();
        }
        
        resetBackgroundButtons();
        updateBgStatus();
        updateChromaSettings();
        showToast("Chroma key settings reset");
    }

    private void setButtonsEnabled(boolean enabled) {
        btnSelectOverlay.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        
        if (seekBarSimilarity != null) seekBarSimilarity.setEnabled(enabled);
        if (seekBarBlend != null) seekBarBlend.setEnabled(enabled);
        
        btnBgNone.setEnabled(enabled);
        btnBgColor1.setEnabled(enabled);
        btnBgColor2.setEnabled(enabled);
        btnBgColor3.setEnabled(enabled);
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
        // Stop video sync
        stopVideoSync();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        cleanupTempFiles("", "");
        
        if (executor != null && !executor.isShutdown()) {
            executor.shutdownNow();
        }
        
        Log.d(TAG, "BGActivity destroyed successfully");
        super.onDestroy();
    }
}
