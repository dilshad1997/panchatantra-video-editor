package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FlipActivity extends BaseEditActivity {
    private Button btnFlipHorizontal, btnFlipVertical, btnApply, btnReset;
    private TextView tvFlipStatus;
    private boolean horizontalFlip = false, verticalFlip = false;
    private boolean isProcessing = false;
    private static final String TAG = "FlipActivity";
    private ProgressDialog progressDialog;
    private String previewPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_flip;
    }

    @Override
    protected void initSpecificViews() {
        btnFlipHorizontal = findViewById(R.id.btnFlipHorizontal);
        btnFlipVertical = findViewById(R.id.btnFlipVertical);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        tvFlipStatus = findViewById(R.id.tvFlipStatus);

        if (btnFlipHorizontal == null || btnFlipVertical == null || btnApply == null ||
                btnReset == null || tvFlipStatus == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }
        updateFlipStatus();
    }

    @Override
    protected void setupSpecificListeners() {
        btnFlipHorizontal.setOnClickListener(v -> {
            if (!isProcessing) {
                horizontalFlip = !horizontalFlip;
                updateFlipStatus();
                applyRealTimePreview();
            }
        });

        btnFlipVertical.setOnClickListener(v -> {
            if (!isProcessing) {
                verticalFlip = !verticalFlip;
                updateFlipStatus();
                applyRealTimePreview();
            }
        });

        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });

        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                horizontalFlip = verticalFlip = false;
                updateFlipStatus();
                applyRealTimePreview();
            }
        });
    }

    private void updateFlipStatus() {
        String status = "Flip: ";
        if (horizontalFlip) status += "Horizontal ";
        if (verticalFlip) status += "Vertical ";
        if (!horizontalFlip && !verticalFlip) status += "None";
        tvFlipStatus.setText(status);
    }

    @Override
protected void applyRealTimePreview() {
    if (!isVideoReady) {
        showToast("Video not ready for preview");
        return;
    }

    StringBuilder filterCommand = new StringBuilder();
    if (horizontalFlip) filterCommand.append("hflip");
    if (verticalFlip) {
        if (filterCommand.length() > 0) filterCommand.append(",");
        filterCommand.append("vflip");
    }

    if (filterCommand.length() == 0) {
        videoView.stopPlayback();
        videoView.setVideoPath(videoPath);
        videoView.start();
        isPlaying = true;
        btnPlayPause.setImageResource(R.drawable.ic_pause);
        showToast("Preview: No flip applied");
        return;
    }

    // 🔍 DETAILED DEBUGGING LOGS
    Log.d(TAG, "=== PREVIEW GENERATION DEBUG ===");
    Log.d(TAG, "Original videoPath: " + videoPath);
    Log.d(TAG, "Filter command: " + filterCommand.toString());
    
    previewPath = generateOutputPath("preview");
    Log.d(TAG, "Generated preview path: " + previewPath);
    
    String inputPath = videoPath;
    if (videoPath.startsWith("content://")) {
        Log.d(TAG, "Converting content URI to file path...");
        inputPath = copyVideoToInternalStorage(videoPath);
        if (inputPath == null) {
            Log.e(TAG, "❌ Failed to copy content URI to internal storage");
            showToast("Failed to prepare video for preview");
            return;
        }
        Log.d(TAG, "✅ Content URI converted to: " + inputPath);
    }

    // File validation
    File inputFile = new File(inputPath);
    Log.d(TAG, "Input file exists: " + inputFile.exists());
    Log.d(TAG, "Input file readable: " + inputFile.canRead());
    Log.d(TAG, "Input file size: " + inputFile.length() + " bytes");
    
    // Output directory validation
    File previewFile = new File(previewPath);
    File outputDir = previewFile.getParentFile();
    Log.d(TAG, "Output directory: " + outputDir.getAbsolutePath());
    Log.d(TAG, "Output directory exists: " + outputDir.exists());
    Log.d(TAG, "Output directory writable: " + outputDir.canWrite());
    Log.d(TAG, "Available space: " + (outputDir.getFreeSpace() / 1024 / 1024) + " MB");

    final String finalInputPath = inputPath;
    final String filterStr = filterCommand.toString();
    final String finalPreviewPath = previewPath;

    // 🔧 IMPROVED FFMPEG COMMAND with better error handling
    String ffmpegCmd = String.format("-y -i \"%s\" -vf %s -t 5 -c:v libx264 -preset ultrafast -crf 28 -c:a copy \"%s\"",
            finalInputPath, filterStr, finalPreviewPath);

    Log.d(TAG, "FFmpeg command to execute: " + ffmpegCmd);
    Log.d(TAG, "===================================");

    isProcessing = true;
    setButtonsEnabled(false);
    progressDialog = new ProgressDialog(this);
    progressDialog.setMessage("Generating preview...");
    progressDialog.setCancelable(false);
    progressDialog.show();

    executor.execute(() -> {
        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            // 🔍 DETAILED SESSION DEBUGGING
            Log.d(TAG, "=== FFMPEG SESSION RESULT ===");
            Log.d(TAG, "Session ID: " + session.getSessionId());
            Log.d(TAG, "Return code: " + session.getReturnCode());
            Log.d(TAG, "Session state: " + session.getState());
            Log.d(TAG, "Command: " + session.getCommand());
            
            // Get detailed output and error logs
            String output = session.getOutput();
            String failStackTrace = session.getFailStackTrace();
            
            Log.d(TAG, "FFmpeg output: " + (output != null ? output : "No output"));
            Log.e(TAG, "FFmpeg error/fail trace: " + (failStackTrace != null ? failStackTrace : "No errors"));
            
            // Check all logs from session
            try {
                for (com.arthenica.ffmpegkit.Log log : session.getLogs()) {
                    Log.d(TAG, "FFmpeg log: " + log.getMessage());
                }
            } catch (Exception e) {
                Log.e(TAG, "Error reading FFmpeg logs: " + e.getMessage());
            }
            
            Log.d(TAG, "============================");

            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);

                File previewFileCheck = new File(finalPreviewPath);
                Log.d(TAG, "Preview file exists after processing: " + previewFileCheck.exists());
                Log.d(TAG, "Preview file size: " + previewFileCheck.length() + " bytes");
                
                if (ReturnCode.isSuccess(session.getReturnCode()) && previewFileCheck.exists() && previewFileCheck.length() > 0) {
                    Log.d(TAG, "✅ Preview generated successfully");
                    videoView.stopPlayback();
                    videoView.setVideoPath(finalPreviewPath);
                    videoView.start();
                    isPlaying = true;
                    btnPlayPause.setImageResource(R.drawable.ic_pause);
                    showToast("Preview: Flip " + filterStr);
                } else {
                    Log.e(TAG, "❌ Preview generation failed");
                    
                    // Detailed error analysis
                    String errorMsg = "Preview failed: ";
                    if (!ReturnCode.isSuccess(session.getReturnCode())) {
                        errorMsg += "FFmpeg error (code: " + session.getReturnCode() + ")";
                    } else if (!previewFileCheck.exists()) {
                        errorMsg += "Output file not created";
                    } else if (previewFileCheck.length() == 0) {
                        errorMsg += "Output file is empty";
                    }
                    
                    Log.e(TAG, errorMsg);
                    showToast(errorMsg);
                }

                // Cleanup temp input file
                if (!finalInputPath.equals(videoPath)) {
                    File tempFile = new File(finalInputPath);
                    if (tempFile.exists() && tempFile.delete()) {
                        Log.d(TAG, "Cleaned up temp input file: " + finalInputPath);
                    }
                }
            });
        });
    });
}


    @Override
protected void applyChanges() {
    if (isProcessing) {
        showToast("Please wait, processing in progress...");
        return;
    }

    if (!horizontalFlip && !verticalFlip) {
        Log.d(TAG, "No flip changes selected, returning current video");
        returnResult(videoPath);
        return;
    }

    isProcessing = true;
    setButtonsEnabled(false);
    progressDialog = new ProgressDialog(this);
    progressDialog.setMessage("Applying flip transformations...");
    progressDialog.setCancelable(false);
    progressDialog.show();

    executor.execute(() -> {
        try {
            String outputPath = generateOutputPath("flipped");
            File outputFile = new File(outputPath);
            if (!outputFile.getParentFile().exists()) {
                outputFile.getParentFile().mkdirs();
            }

            StringBuilder filterCommand = new StringBuilder();
            if (horizontalFlip) filterCommand.append("hflip");
            if (verticalFlip) {
                if (filterCommand.length() > 0) filterCommand.append(",");
                filterCommand.append("vflip");
            }

            String tempInputPath = videoPath;
            if (videoPath.startsWith("content://")) {
                tempInputPath = copyVideoToInternalStorage(videoPath);
                if (tempInputPath == null) throw new Exception("Failed to prepare video for processing");
            }

            final String finalTempInputPath = tempInputPath;
            final String filterStr = filterCommand.toString();
            final String finalOutputPath = outputPath;

            // 🔧 Add -y flag to overwrite existing files
            String ffmpegCmd = String.format("-i \"%s\" -vf %s -c:v libx264 -preset medium -c:a copy -y \"%s\"",
                    finalTempInputPath, filterStr, finalOutputPath);

            Log.d(TAG, "Apply FFmpeg command: " + ffmpegCmd);

            FFmpegKit.executeAsync(ffmpegCmd, session -> {
                Log.d(TAG, "Apply FFmpeg return code: " + session.getReturnCode());
                
                if (!ReturnCode.isSuccess(session.getReturnCode())) {
                    Log.e(TAG, "Apply FFmpeg Error: " + session.getFailStackTrace());
                }
                
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);

                    File outputFileCheck = new File(finalOutputPath);
                    if (ReturnCode.isSuccess(session.getReturnCode()) && outputFileCheck.exists() && outputFileCheck.length() > 0) {
                        Log.d(TAG, "Flip applied successfully: " + finalOutputPath);
                        showToast("Flip applied successfully!");
                        returnResult(finalOutputPath);
                    } else {
                        Log.e(TAG, "Flip processing failed");
                        showToast("Failed to apply flip. Check logs for details.");
                        returnResult(videoPath);
                    }

                    // Cleanup
                    if (!finalTempInputPath.equals(videoPath)) {
                        File tempFile = new File(finalTempInputPath);
                        if (tempFile.exists() && tempFile.delete()) {
                            Log.d(TAG, "Cleaned up temp input file: " + finalTempInputPath);
                        }
                    }

                    if (previewPath != null) {
                        File previewFile = new File(previewPath);
                        if (previewFile.exists() && previewFile.delete()) {
                            Log.d(TAG, "Cleaned up preview file: " + previewPath);
                        }
                    }
                });
            });

        } catch (Exception e) {
            Log.e(TAG, "Exception in applyChanges: " + e.getMessage(), e);
            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                showToast("Error applying flip: " + e.getMessage());
            });
        }
    });
}

    private void setButtonsEnabled(boolean enabled) {
        btnFlipHorizontal.setEnabled(enabled);
        btnFlipVertical.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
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
                Log.d(TAG, "Cleaned up preview file on destroy: " + previewPath);
            }
        }
        executor.shutdownNow();
    }
}
