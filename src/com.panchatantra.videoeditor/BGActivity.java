package com.panchatantra.videoeditor.fragments;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.method.ScrollingMovementMethod;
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
            
            Log.d(TAG, "Video duration: " + totalDurationMs + "ms");
            
            calculateSegments();
            updateUI();
            
        } catch (Exception e) {
            Log.e(TAG, "Error analyzing video: " + e.getMessage(), e);
            showErrorDialog("Video Analysis Error", "Failed to read video information:\n" + e.getMessage());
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
        
        Log.d(TAG, String.format("Segments: %d, Final duration: %dms", totalSegments, finalDurationMs));
    }

    private void recalculateSegments() {
        calculateSegments();
        updateUI();
    }

    private void updateUI() {
        if (tvVideoInfo != null) {
            tvVideoInfo.setText(String.format(Locale.getDefault(), 
                "📹 Original: %s", formatDuration(totalDurationMs)));
        }
        
        if (tvSegmentInfo != null) {
            tvSegmentInfo.setText(String.format(Locale.getDefault(), 
                "📊 Segments: %d (Each %ds)", totalSegments, keepDurationSeconds));
        }
        
        if (tvDurationInfo != null) {
            tvDurationInfo.setText(String.format(Locale.getDefault(), 
                "✅ Final: %s", formatDuration(finalDurationMs)));
        }
        
        if (tvRemovalInfo != null) {
            long removedMs = totalDurationMs - finalDurationMs;
            float removalPercent = totalDurationMs > 0 ? (removedMs * 100.0f) / totalDurationMs : 0;
            tvRemovalInfo.setText(String.format(Locale.getDefault(), 
                "🗑️ Removed: %s (%.1f%%)", formatDuration(removedMs), removalPercent));
        }
    }

    @Override
    protected void applyRealTimePreview() {
        if (isProcessing || !isVideoReady) {
            showToast("Video not ready");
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
                showErrorDialog("Preview Error", "Failed to prepare video file for preview");
                return;
            }
        }

        final String finalInputPath = inputPath;
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating preview...\n(First 5 segments)");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                int previewSegments = Math.min(5, keepSegments.size());
                List<TimeSegment> previewSegs = keepSegments.subList(0, previewSegments);
                
                // Build list of input files for concat
                List<String> tempFiles = new ArrayList<>();
                
                for (int i = 0; i < previewSegs.size(); i++) {
                    TimeSegment seg = previewSegs.get(i);
                    String tempOutput = generateOutputPath("temp_seg_" + i);
                    
                    // Extract each segment
                    String extractCmd = String.format(Locale.US,
                        "-ss %.3f -i %s -t %.3f -c copy -avoid_negative_ts 1 -y %s",
                        seg.startSeconds, finalInputPath, 
                        seg.endSeconds - seg.startSeconds, tempOutput);
                    
                    Log.d(TAG, "Extract command " + i + ": " + extractCmd);
                    
                    FFmpegSession extractSession = FFmpegKit.execute(extractCmd);
                    
                    if (!ReturnCode.isSuccess(extractSession.getReturnCode())) {
                        throw new Exception("Failed to extract segment " + i + "\n" + extractSession.getOutput());
                    }
                    
                    tempFiles.add(tempOutput);
                }
                
                // Concat all segments
                if (tempFiles.size() == 1) {
                    // Only one segment, just copy
                    new File(tempFiles.get(0)).renameTo(new File(previewPath));
                } else {
                    // Create concat list file
                    String concatListPath = generateOutputPath("concat_list.txt");
                    File concatFile = new File(concatListPath);
                    java.io.FileWriter writer = new java.io.FileWriter(concatFile);
                    for (String tempFile : tempFiles) {
                        writer.write("file '" + tempFile + "'\n");
                    }
                    writer.close();
                    
                    // Concat command
                    String concatCmd = String.format("-f concat -safe 0 -i %s -c copy -y %s",
                        concatListPath, previewPath);
                    
                    Log.d(TAG, "Concat command: " + concatCmd);
                    
                    FFmpegSession concatSession = FFmpegKit.execute(concatCmd);
                    
                    if (!ReturnCode.isSuccess(concatSession.getReturnCode())) {
                        throw new Exception("Failed to concat segments\n" + concatSession.getOutput());
                    }
                    
                    // Cleanup
                    concatFile.delete();
                }
                
                // Cleanup temp files
                for (String tempFile : tempFiles) {
                    new File(tempFile).delete();
                }

                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    
                    File previewFile = new File(previewPath);
                    if (previewFile.exists() && previewFile.length() > 0) {
                        Log.d(TAG, "✅ Preview OK: " + previewFile.length() + " bytes");
                        videoView.stopPlayback();
                        videoView.setVideoPath(previewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast("Preview ready!");
                    } else {
                        showErrorDialog("Preview Error", "Preview file not created");
                    }
                    
                    if (!finalInputPath.equals(videoPath)) {
                        new File(finalInputPath).delete();
                    }
                });
                
            } catch (Exception e) {
                final String errorMsg = e.getMessage();
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showErrorDialog("Preview Failed", errorMsg);
                    
                    if (!finalInputPath.equals(videoPath)) {
                        new File(finalInputPath).delete();
                    }
                });
            }
        });
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Processing in progress...");
            return;
        }
        
        if (keepSegments.isEmpty()) {
            showToast("No segments to process");
            return;
        }
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        List<TimeSegment> segmentsToProcess = isPreviewMode ? 
            keepSegments.subList(0, Math.min(5, keepSegments.size())) : keepSegments;
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(String.format("Processing %d segments...\nThis will take time", segmentsToProcess.size()));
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
                
                // Build list of temp segment files
                List<String> tempFiles = new ArrayList<>();
                
                for (int i = 0; i < segmentsToProcess.size(); i++) {
                    TimeSegment seg = segmentsToProcess.get(i);
                    String tempOutput = generateOutputPath("segment_" + i);
                    
                    // Extract segment
                    String extractCmd = String.format(Locale.US,
                        "-ss %.3f -i %s -t %.3f -c copy -avoid_negative_ts 1 -y %s",
                        seg.startSeconds, finalTempInputPath, 
                        seg.endSeconds - seg.startSeconds, tempOutput);
                    
                    Log.d(TAG, "Extracting segment " + (i+1) + "/" + segmentsToProcess.size());
                    
                    FFmpegSession extractSession = FFmpegKit.execute(extractCmd);
                    
                    if (!ReturnCode.isSuccess(extractSession.getReturnCode())) {
                        throw new Exception("Failed at segment " + (i+1) + "\n" + extractSession.getOutput());
                    }
                    
                    tempFiles.add(tempOutput);
                    
                    // Update progress
                    final int progress = i + 1;
                    uiHandler.post(() -> {
                        progressDialog.setMessage(String.format("Processing segment %d/%d...", 
                            progress, segmentsToProcess.size()));
                    });
                }
                
                // Concat all segments
                if (tempFiles.size() == 1) {
                    new File(tempFiles.get(0)).renameTo(new File(outputPath));
                } else {
                    uiHandler.post(() -> progressDialog.setMessage("Merging segments..."));
                    
                    String concatListPath = generateOutputPath("concat_list.txt");
                    File concatFile = new File(concatListPath);
                    java.io.FileWriter writer = new java.io.FileWriter(concatFile);
                    for (String tempFile : tempFiles) {
                        writer.write("file '" + tempFile + "'\n");
                    }
                    writer.close();
                    
                    String concatCmd = String.format("-f concat -safe 0 -i %s -c copy -y %s",
                        concatListPath, outputPath);
                    
                    FFmpegSession concatSession = FFmpegKit.execute(concatCmd);
                    
                    if (!ReturnCode.isSuccess(concatSession.getReturnCode())) {
                        throw new Exception("Failed to merge segments\n" + concatSession.getOutput());
                    }
                    
                    concatFile.delete();
                }
                
                // Cleanup temp files
                for (String tempFile : tempFiles) {
                    new File(tempFile).delete();
                }

                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);

                    File outputFile = new File(outputPath);
                    if (outputFile.exists() && outputFile.length() > 0) {
                        Log.d(TAG, "✅ Success: " + outputFile.length() + " bytes");
                        showToast("Processing complete!");
                        returnResult(outputPath);
                    } else {
                        showErrorDialog("Processing Error", "Output file not created");
                        returnResult(videoPath);
                    }

                    if (!finalTempInputPath.equals(videoPath)) {
                        new File(finalTempInputPath).delete();
                    }
                    
                    if (previewPath != null) {
                        new File(previewPath).delete();
                    }
                });

            } catch (Exception e) {
                final String errorMsg = e.getMessage();
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showErrorDialog("Processing Failed", errorMsg);
                });
            }
        });
    }

    // Show detailed error dialog
    private void showErrorDialog(String title, String message) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("❌ " + title);
        
        TextView textView = new TextView(this);
        textView.setText(message);
        textView.setPadding(50, 30, 50, 30);
        textView.setTextSize(14);
        textView.setTextIsSelectable(true);
        textView.setMovementMethod(new ScrollingMovementMethod());
        textView.setMaxLines(15);
        
        builder.setView(textView);
        builder.setPositiveButton("OK", null);
        builder.setNegativeButton("Copy Error", (dialog, which) -> {
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            android.content.ClipData clip = android.content.ClipData.newPlainText("Error", message);
            clipboard.setPrimaryClip(clip);
            showToast("Error copied to clipboard");
        });
        builder.show();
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
        
        showToast("Reset to default");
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
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        if (previewPath != null) {
            new File(previewPath).delete();
        }
        
        executor.shutdownNow();
    }

    private static class TimeSegment {
        double startSeconds;
        double endSeconds;
        
        TimeSegment(long startSeconds, long endSeconds) {
            this.startSeconds = startSeconds;
            this.endSeconds = endSeconds;
        }
    }
}