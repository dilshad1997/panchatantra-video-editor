package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AutoRemoveActivity extends BaseEditActivity {
    private static final String TAG = "AutoRemoveActivity";
    
    // UI Components
    private TextView tvVideoInfo, tvSegmentInfo, tvDurationInfo, tvRemovalInfo;
    private SeekBar seekBarKeepDuration, seekBarRemoveDuration;
    private TextView tvKeepDuration, tvRemoveDuration;
    private Button btnApply, btnReset, btnPreview;
    private Switch switchPreviewMode;
    private LinearLayout controlsContainer;
    
    // Processing variables
    private boolean isProcessing = false;
    private ProgressDialog progressDialog;
    private String previewPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    
    // Video analysis data
    private long totalDurationMs = 0;
    private int keepDurationSeconds = 3;
    private int removeDurationSeconds = 10;
    private int totalSegments = 0;
    private long finalDurationMs = 0;
    private List<TimeSegment> keepSegments = new ArrayList<>();
    
    // Preview settings
    private boolean isPreviewMode = false;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_auto_remove;
    }

    @Override
    protected void initSpecificViews() {
        Log.d(TAG, "Initializing AutoRemoveActivity with video: " + videoPath);
        
        initControls();
        setupSeekBars();
        analyzeVideoAndCalculateSegments();
    }

    private void initControls() {
        tvVideoInfo = findViewById(R.id.tvVideoInfo);
        tvSegmentInfo = findViewById(R.id.tvSegmentInfo);
        tvDurationInfo = findViewById(R.id.tvDurationInfo);
        tvRemovalInfo = findViewById(R.id.tvRemovalInfo);
        
        seekBarKeepDuration = findViewById(R.id.seekBarKeepDuration);
        seekBarRemoveDuration = findViewById(R.id.seekBarRemoveDuration);
        tvKeepDuration = findViewById(R.id.tvKeepDuration);
        tvRemoveDuration = findViewById(R.id.tvRemoveDuration);
        
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        switchPreviewMode = findViewById(R.id.switchPreviewMode);
        controlsContainer = findViewById(R.id.controlsContainer);
        
        // Validation
        if (btnApply == null || btnReset == null || seekBarKeepDuration == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }
    }

    private void setupSeekBars() {
        seekBarKeepDuration.setMax(29);
        seekBarKeepDuration.setProgress(2);
        
        seekBarRemoveDuration.setMax(59);
        seekBarRemoveDuration.setProgress(9);
        
        seekBarKeepDuration.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    keepDurationSeconds = progress + 1;
                    tvKeepDuration.setText(String.format(Locale.getDefault(), "%d seconds", keepDurationSeconds));
                    recalculateSegments();
                }
            }
            
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        seekBarRemoveDuration.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    removeDurationSeconds = progress + 1;
                    tvRemoveDuration.setText(String.format(Locale.getDefault(), "%d seconds", removeDurationSeconds));
                    recalculateSegments();
                }
            }
            
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        tvKeepDuration.setText("3 seconds");
        tvRemoveDuration.setText("10 seconds");
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetToDefaults();
            }
        });
        
        if (btnPreview != null) {
            btnPreview.setOnClickListener(v -> {
                if (!isProcessing) {
                    applyRealTimePreview();
                }
            });
        }
        
        if (switchPreviewMode != null) {
            switchPreviewMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!isProcessing) {
                    isPreviewMode = isChecked;
                    showToast(isChecked ? "Preview mode: First 5 segments only" : "Full video processing");
                }
            });
        }
    }

    private void analyzeVideoAndCalculateSegments() {
        if (!isVideoReady) {
            uiHandler.postDelayed(this::analyzeVideoAndCalculateSegments, 500);
            return;
        }
        
        try {
            android.media.MediaMetadataRetriever retriever = new android.media.MediaMetadataRetriever();
            String filePath = videoPath;
            
            if (videoPath.startsWith("content://")) {
                retriever.setDataSource(this, android.net.Uri.parse(videoPath));
            } else {
                if (videoPath.startsWith("file://")) {
                    filePath = videoPath.substring(7);
                }
                retriever.setDataSource(filePath);
            }
            
            String durationStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (durationStr != null) {
                totalDurationMs = Long.parseLong(durationStr);
            }
            retriever.release();
            
            Log.d(TAG, "Video duration: " + totalDurationMs + "ms (" + formatDuration(totalDurationMs) + ")");
            
            calculateSegments();
            updateUI();
            
        } catch (Exception e) {
            Log.e(TAG, "Error analyzing video: " + e.getMessage(), e);
            showToast("Error analyzing video");
        }
    }

    private void calculateSegments() {
        keepSegments.clear();
        
        long totalDurationSeconds = totalDurationMs / 1000;
        int cycleLength = keepDurationSeconds + removeDurationSeconds;
        
        long currentTimeSeconds = 0;
        totalSegments = 0;
        finalDurationMs = 0;
        
        while (currentTimeSeconds < totalDurationSeconds) {
            long keepStart = currentTimeSeconds;
            long keepEnd = Math.min(currentTimeSeconds + keepDurationSeconds, totalDurationSeconds);
            
            if (keepEnd > keepStart) {
                keepSegments.add(new TimeSegment(keepStart, keepEnd));
                finalDurationMs += (keepEnd - keepStart) * 1000;
                totalSegments++;
            }
            
            currentTimeSeconds += cycleLength;
        }
        
        Log.d(TAG, String.format("Calculated %d segments to keep (each %ds), final duration: %s", 
            totalSegments, keepDurationSeconds, formatDuration(finalDurationMs)));
    }

    private void recalculateSegments() {
        calculateSegments();
        updateUI();
    }

    private void updateUI() {
        if (tvVideoInfo != null) {
            tvVideoInfo.setText(String.format(Locale.getDefault(), 
                "📹 Original Duration: %s", formatDuration(totalDurationMs)));
        }
        
        if (tvSegmentInfo != null) {
            tvSegmentInfo.setText(String.format(Locale.getDefault(), 
                "📊 Total Segments: %d (Each %ds kept)", totalSegments, keepDurationSeconds));
        }
        
        if (tvDurationInfo != null) {
            tvDurationInfo.setText(String.format(Locale.getDefault(), 
                "✅ Final Duration: %s", formatDuration(finalDurationMs)));
        }
        
        if (tvRemovalInfo != null) {
            long removedMs = totalDurationMs - finalDurationMs;
            float removalPercent = totalDurationMs > 0 ? (removedMs * 100.0f) / totalDurationMs : 0;
            tvRemovalInfo.setText(String.format(Locale.getDefault(), 
                "🗑️ Removed: %s (%.1f%%) - %ds per cycle", 
                formatDuration(removedMs), removalPercent, removeDurationSeconds));
        }
    }

    @Override
    protected void applyRealTimePreview() {
        if (isProcessing || !isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }
        
        if (keepSegments.isEmpty()) {
            showToast("No segments to preview");
            return;
        }
        
        generatePreview();
    }

    private void generatePreview() {
        if (isProcessing) return;
        
        previewPath = generateOutputPath("auto_remove_preview");
        String inputPath = videoPath;
        
        if (videoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(videoPath);
            if (inputPath == null) {
                showToast("Failed to prepare video for preview");
                return;
            }
        }

        final String finalInputPath = inputPath;
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating preview (first 5 segments)...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                int previewSegments = Math.min(5, keepSegments.size());
                List<TimeSegment> previewSegs = keepSegments.subList(0, previewSegments);
                
                String ffmpegCmd = buildFFmpegCommand(finalInputPath, previewPath, previewSegs);
                Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        
                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File previewFile = new File(previewPath);
                            if (previewFile.exists() && previewFile.length() > 0) {
                                Log.d(TAG, "✅ Preview generated successfully: " + previewFile.length() + " bytes");
                                videoView.stopPlayback();
                                videoView.setVideoPath(previewPath);
                                videoView.start();
                                isPlaying = true;
                                btnPlayPause.setImageResource(R.drawable.ic_pause);
                                showToast(String.format("Preview: First %d cycles", previewSegments));
                            } else {
                                Log.e(TAG, "Preview file not created or empty");
                                showToast("Preview file creation failed");
                            }
                        } else {
                            String output = session.getOutput();
                            String failStack = session.getFailStackTrace();
                            Log.e(TAG, "❌ FFmpeg Preview failed");
                            Log.e(TAG, "Output: " + output);
                            Log.e(TAG, "Error: " + failStack);
                            showToast("Preview generation failed - Check logs");
                        }
                        
                        if (!finalInputPath.equals(videoPath)) {
                            new File(finalInputPath).delete();
                        }
                    });
                });
                
            } catch (Exception e) {
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Error: " + e.getMessage());
                    Log.e(TAG, "Preview error: " + e.getMessage(), e);
                });
            }
        });
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }
        
        if (keepSegments.isEmpty()) {
            showToast("No segments to process");
            return;
        }
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(String.format("Processing %d segments...\nKeep: %ds, Remove: %ds per cycle\nThis may take several minutes", 
            isPreviewMode ? Math.min(5, keepSegments.size()) : keepSegments.size(), 
            keepDurationSeconds, removeDurationSeconds));
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("auto_removed");
                String tempInputPath = videoPath;
                
                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) throw new Exception("Failed to prepare video");
                }

                final String finalTempInputPath = tempInputPath;
                final String finalOutputPath = outputPath;
                
                List<TimeSegment> segmentsToProcess = isPreviewMode ? 
                    keepSegments.subList(0, Math.min(5, keepSegments.size())) : keepSegments;
                
                String ffmpegCmd = buildFFmpegCommand(finalTempInputPath, finalOutputPath, segmentsToProcess);
                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Processing completed: " + outputFile.length() + " bytes");
                                showToast(String.format("Processed %d segments successfully!", segmentsToProcess.size()));
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file not created or empty");
                                showToast("Processing failed - output file issue");
                                returnResult(videoPath);
                            }
                        } else {
                            String output = session.getOutput();
                            String failStack = session.getFailStackTrace();
                            Log.e(TAG, "❌ FFmpeg processing failed");
                            Log.e(TAG, "Output: " + output);
                            Log.e(TAG, "Error: " + failStack);
                            showToast("Failed to process video - Check logs");
                            returnResult(videoPath);
                        }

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
                    showToast("Error: " + e.getMessage());
                    Log.e(TAG, "Exception in applyChanges: " + e.getMessage(), e);
                });
            }
        });
    }

    // 🔧 FIXED: Proper FFmpeg command with correct syntax
    private String buildFFmpegCommand(String inputPath, String outputPath, List<TimeSegment> segments) {
        if (segments.isEmpty()) {
            Log.e(TAG, "No segments to process!");
            return "";
        }

        // Build select filter for keeping specific segments
        StringBuilder selectFilter = new StringBuilder();
        for (int i = 0; i < segments.size(); i++) {
            TimeSegment seg = segments.get(i);
            if (i > 0) selectFilter.append("+");
            selectFilter.append(String.format(Locale.US, "between(t,%.3f,%.3f)", seg.startSeconds, seg.endSeconds));
        }

        // Simple and reliable FFmpeg command using select and concat
        String command = String.format(Locale.US,
            "-i %s -vf \"select='%s',setpts=N/FRAME_RATE/TB\" -af \"aselect='%s',asetpts=N/SR/TB\" -c:v libx264 -preset ultrafast -crf 23 -c:a aac -b:a 128k -y %s",
            inputPath,
            selectFilter.toString(),
            selectFilter.toString(),
            outputPath
        );

        Log.d(TAG, "Built FFmpeg command with " + segments.size() + " segments");
        Log.d(TAG, "Select filter: " + selectFilter.toString());
        
        return command;
    }

    private void resetToDefaults() {
        seekBarKeepDuration.setProgress(2);
        seekBarRemoveDuration.setProgress(9);
        keepDurationSeconds = 3;
        removeDurationSeconds = 10;
        
        tvKeepDuration.setText("3 seconds");
        tvRemoveDuration.setText("10 seconds");
        
        recalculateSegments();
        
        videoView.stopPlayback();
        videoView.setVideoPath(videoPath);
        videoView.start();
        isPlaying = true;
        btnPlayPause.setImageResource(R.drawable.ic_pause);
        
        showToast("Reset to default: Keep 3s, Remove 10s");
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        
        if (btnPreview != null) btnPreview.setEnabled(enabled);
        
        seekBarKeepDuration.setEnabled(enabled);
        seekBarRemoveDuration.setEnabled(enabled);
        
        if (switchPreviewMode != null) switchPreviewMode.setEnabled(enabled);
    }

    private String formatDuration(long durationMs) {
        long seconds = durationMs / 1000;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        
        if (hours > 0) {
            return String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, secs);
        } else {
            return String.format(Locale.getDefault(), "%d:%02d", minutes, secs);
        }
    }

    @Override
    protected void showToast(String message) {
        if (message.contains("successfully") || message.contains("completed") || message.contains("Processed")) {
            Toast.makeText(this, "✅ " + message, Toast.LENGTH_LONG).show();
        } else if (message.contains("Error") || message.contains("Failed")) {
            Toast.makeText(this, "❌ " + message, Toast.LENGTH_LONG).show();
        } else if (message.contains("Preview")) {
            Toast.makeText(this, "👁️ " + message, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "ℹ️ " + message, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "Cleaned up preview file: " + previewPath);
            }
        }
        
        executor.shutdownNow();
        Log.d(TAG, "AutoRemoveActivity destroyed");
    }

    // Helper class for time segments
    private static class TimeSegment {
        double startSeconds;
        double endSeconds;
        
        TimeSegment(long startSeconds, long endSeconds) {
            this.startSeconds = startSeconds;
            this.endSeconds = endSeconds;
        }
    }
}