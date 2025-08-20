package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.net.Uri;
import android.util.Log;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TrimActivity extends BaseEditActivity {

    private static final String TAG = "TrimActivity";

    // UI Components
    private SeekBar seekBarStart, seekBarEnd;
    private TextView tvStartTime, tvEndTime, tvDuration, tvTrimStatus;
    private Button btnApply, btnReset, btnPreview, btnSetStart, btnSetEnd;

    // Trim values
    private int videoDurationMs = 0;
    private int startTimeMs = 0;
    private int endTimeMs = 0;

    // 🔧 NEW: Processing variables like FlipActivity
    private boolean isProcessing = false;
    private ProgressDialog progressDialog;
    private String previewPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_trim;
    }

    @Override
    protected void initSpecificViews() {
        Log.d(TAG, "Initializing TrimActivity with video: " + videoPath);

        initTrimControls();
        setupSeekBars();
        
        // 🔧 VALIDATION: Check if all required views are found
        if (seekBarStart == null || seekBarEnd == null || btnApply == null || 
            btnReset == null || tvTrimStatus == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        // Get video duration after video is ready
        setupVideoDurationDetection();
    }

    private void initTrimControls() {
        seekBarStart = findViewById(R.id.seekBarStart);
        seekBarEnd = findViewById(R.id.seekBarEnd);
        tvStartTime = findViewById(R.id.tvStartTime);
        tvEndTime = findViewById(R.id.tvEndTime);
        tvDuration = findViewById(R.id.tvDuration);
        tvTrimStatus = findViewById(R.id.tvTrimStatus);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        btnSetStart = findViewById(R.id.btnSetStart);
        btnSetEnd = findViewById(R.id.btnSetEnd);
    }

    private void setupVideoDurationDetection() {
        uiHandler.postDelayed(() -> {
            try {
                // Get video duration from MediaMetadataRetriever
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                if (videoPath.startsWith("content://")) {
                    retriever.setDataSource(this, Uri.parse(videoPath));
                } else {
                    String filePath = videoPath.startsWith("file://") ? videoPath.substring(7) : videoPath;
                    retriever.setDataSource(filePath);
                }
                
                String durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (durationStr != null) {
                    videoDurationMs = Integer.parseInt(durationStr);
                }
                retriever.release();
                
                Log.d(TAG, "Video duration: " + videoDurationMs + "ms");
                initializeTrimControls();
                
            } catch (Exception e) {
                Log.e(TAG, "Error getting video duration: " + e.getMessage(), e);
                videoDurationMs = 30000; // Default 30 seconds
                initializeTrimControls();
            }
        }, 1000);
    }

    private void initializeTrimControls() {
        endTimeMs = videoDurationMs;
        
        seekBarStart.setMax(videoDurationMs);
        seekBarEnd.setMax(videoDurationMs);
        
        seekBarStart.setProgress(0);
        seekBarEnd.setProgress(videoDurationMs);
        
        updateTrimInfo();
        updateTrimStatus();
    }

    @Override
    protected void setupSpecificListeners() {
        // 🔧 FIXED: Add processing state checks like FlipActivity
        btnApply.setOnClickListener(v -> {
            if (!isProcessing && validateTrimValues()) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetTrim();
            }
        });

        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                applyRealTimePreview();
            }
        });

        btnSetStart.setOnClickListener(v -> {
            if (!isProcessing && videoView != null) {
                int currentPos = videoView.getCurrentPosition();
                if (currentPos < endTimeMs) {
                    startTimeMs = currentPos;
                    seekBarStart.setProgress(startTimeMs);
                    updateTrimInfo();
                    updateTrimStatus();
                    showToast("Start position set: " + formatTime(startTimeMs));
                }
            }
        });

        btnSetEnd.setOnClickListener(v -> {
            if (!isProcessing && videoView != null) {
                int currentPos = videoView.getCurrentPosition();
                if (currentPos > startTimeMs) {
                    endTimeMs = currentPos;
                    seekBarEnd.setProgress(endTimeMs);
                    updateTrimInfo();
                    updateTrimStatus();
                    showToast("End position set: " + formatTime(endTimeMs));
                }
            }
        });
    }

    private void setupSeekBars() {
        seekBarStart.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    startTimeMs = Math.min(progress, endTimeMs - 1000); // Minimum 1 second
                    updateTrimInfo();
                    updateTrimStatus();
                    
                    // Seek video to start position
                    if (videoView != null && isVideoReady) {
                        videoView.seekTo(startTimeMs);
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
            }
        });

        seekBarEnd.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    endTimeMs = Math.max(progress, startTimeMs + 1000); // Minimum 1 second
                    updateTrimInfo();
                    updateTrimStatus();
                    
                    // Seek video to end position
                    if (videoView != null && isVideoReady) {
                        videoView.seekTo(endTimeMs);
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
            }
        });
    }

    private void animateSeekBar(SeekBar seekBar, boolean isActive) {
        float scale = isActive ? 1.05f : 1.0f;
        seekBar.animate()
                .scaleX(scale)
                .scaleY(scale)
                .setDuration(200)
                .start();
    }

    private void updateTrimInfo() {
        tvStartTime.setText("Start: " + formatTime(startTimeMs));
        tvEndTime.setText("End: " + formatTime(endTimeMs));
        
        int trimDuration = endTimeMs - startTimeMs;
        tvDuration.setText("Duration: " + formatTime(trimDuration));
    }

    private void updateTrimStatus() {
        int trimDuration = endTimeMs - startTimeMs;
        float percentage = (float) trimDuration / videoDurationMs * 100;
        
        String status = String.format("Trim: %s - %s (%.1f%% of original)", 
            formatTime(startTimeMs), formatTime(endTimeMs), percentage);
        tvTrimStatus.setText(status);
    }

    private String formatTime(int milliseconds) {
        if (milliseconds <= 0) return "00:00";
        int totalSeconds = milliseconds / 1000;
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private boolean validateTrimValues() {
        if (startTimeMs >= endTimeMs) {
            showToast("Start time must be before end time");
            return false;
        }
        
        int minDuration = 1000; // 1 second minimum
        if (endTimeMs - startTimeMs < minDuration) {
            showToast("Minimum trim duration is 1 second");
            return false;
        }
        
        return true;
    }

    private void resetTrim() {
        startTimeMs = 0;
        endTimeMs = videoDurationMs;
        
        seekBarStart.setProgress(0);
        seekBarEnd.setProgress(videoDurationMs);
        
        updateTrimInfo();
        updateTrimStatus();
        
        // Reset video to beginning
        if (videoView != null && isVideoReady) {
            videoView.seekTo(0);
        }
        
        showToast("Trim values reset");
    }

    // 🔧 NEW: Real-time preview like FlipActivity
    @Override
    protected void applyRealTimePreview() {
        if (isProcessing || !isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }
        
        // Check if any changes exist
        if (startTimeMs == 0 && endTimeMs == videoDurationMs) {
            showToast("Preview: No trim applied");
            return;
        }

        generateFFmpegPreview();
    }

    private void generateFFmpegPreview() {
        if (isProcessing) return;
        
        previewPath = generateOutputPath("trim_preview");
        String inputPath = videoPath;
        
        if (videoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(videoPath);
            if (inputPath == null) {
                showToast("Failed to prepare video for preview");
                return;
            }
        }

        final String finalInputPath = inputPath;
        final String finalPreviewPath = previewPath;

        // Convert milliseconds to seconds for FFmpeg
        double startSec = startTimeMs / 1000.0;
        double durationSec = (endTimeMs - startTimeMs) / 1000.0;

        // 🔧 OFFICIAL FFMPEG-KIT COMMAND FORMAT
        String ffmpegCmd = String.format("-y -ss %.2f -i %s -t %.2f -c copy %s",
                startSec, finalInputPath, Math.min(durationSec, 5.0), finalPreviewPath);

        Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating trim preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        // 🔧 OFFICIAL FFMPEG-KIT ASYNC EXECUTION
        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                
                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    File previewFile = new File(finalPreviewPath);
                    if (previewFile.exists() && previewFile.length() > 0) {
                        Log.d(TAG, "✅ Preview generated successfully");
                        videoView.stopPlayback();
                        videoView.setVideoPath(finalPreviewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast("Preview: Trim applied");
                    } else {
                        Log.e(TAG, "❌ Preview file not created properly");
                        showToast("Preview file creation failed");
                    }
                } else {
                    Log.e(TAG, "❌ FFmpeg failed: " + session.getFailStackTrace());
                    showToast("Preview generation failed");
                }
                
                // Cleanup
                if (!finalInputPath.equals(videoPath)) {
                    new File(finalInputPath).delete();
                }
            });
        });
    }

    // 🔧 COMPLETELY REWRITTEN: Real FFmpeg processing like FlipActivity
    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }
        
        if (!validateTrimValues()) return;
        
        // Check if no changes to apply
        if (startTimeMs == 0 && endTimeMs == videoDurationMs) {
            Log.d(TAG, "No trim changes selected, returning current video");
            returnResult(videoPath);
            return;
        }
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying trim transformation...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("trimmed");
                String tempInputPath = videoPath;
                
                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) throw new Exception("Failed to prepare video");
                }

                final String finalTempInputPath = tempInputPath;
                final String finalOutputPath = outputPath;

                // Convert milliseconds to seconds for FFmpeg
                double startSec = startTimeMs / 1000.0;
                double durationSec = (endTimeMs - startTimeMs) / 1000.0;

                // 🔧 OFFICIAL COMMAND FORMAT - Fast copy without re-encoding
                String ffmpegCmd = String.format("-y -ss %.2f -i %s -t %.2f -c copy %s",
                        startSec, finalTempInputPath, durationSec, finalOutputPath);

                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);
                Log.d(TAG, String.format("Trim parameters: start=%.2fs, duration=%.2fs", 
                    startSec, durationSec));

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Trim applied successfully");
                                showToast("Trim applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply trim");
                            returnResult(videoPath);
                        }

                        // Cleanup temp files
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
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    Log.e(TAG, "Error during trim processing: " + e.getMessage(), e);
                    showToast("Error: " + e.getMessage());
                    returnResult(videoPath);
                });
            }
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
        btnSetStart.setEnabled(enabled);
        btnSetEnd.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        
        seekBarStart.setEnabled(enabled);
        seekBarEnd.setEnabled(enabled);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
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
        
        // Shutdown executor
        executor.shutdownNow();
        
        Log.d(TAG, "TrimActivity destroyed and resources cleaned up");
    }
}
