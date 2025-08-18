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

    @@Override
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

    // 🔧 COMPREHENSIVE ERROR CHECKING
    previewPath = generateOutputPath("preview");
    String inputPath = videoPath;
    
    // Content URI handling with validation
    if (videoPath.startsWith("content://")) {
        inputPath = copyVideoToInternalStorage(videoPath);
        if (inputPath == null) {
            Log.e(TAG, "❌ Failed to copy content URI to temp file");
            showToast("Failed to prepare video for preview");
            return;
        }
    }

    // 🔍 DETAILED FILE VALIDATION
    File inputFile = new File(inputPath);
    if (!inputFile.exists()) {
        Log.e(TAG, "❌ Input file does not exist: " + inputPath);
        showToast("Input video file not found");
        return;
    }

    if (!inputFile.canRead()) {
        Log.e(TAG, "❌ Cannot read input file: " + inputPath);
        showToast("Cannot read video file");
        return;
    }

    if (inputFile.length() == 0) {
        Log.e(TAG, "❌ Input file is empty: " + inputPath);
        showToast("Video file is corrupted or empty");
        return;
    }

    // 🔍 OUTPUT DIRECTORY VALIDATION
    File previewFile = new File(previewPath);
    File outputDir = previewFile.getParentFile();
    
    if (!outputDir.exists()) {
        boolean created = outputDir.mkdirs();
        Log.d(TAG, "Output directory created: " + created);
        if (!created) {
            Log.e(TAG, "❌ Cannot create output directory: " + outputDir.getAbsolutePath());
            showToast("Cannot create output directory");
            return;
        }
    }

    if (!outputDir.canWrite()) {
        Log.e(TAG, "❌ Cannot write to output directory: " + outputDir.getAbsolutePath());
        showToast("No write permission to output directory");
        return;
    }

    // Check available space (at least 50MB required)
    long freeSpace = outputDir.getFreeSpace() / 1024 / 1024;
    if (freeSpace < 50) {
        Log.e(TAG, "❌ Insufficient storage space: " + freeSpace + " MB");
        showToast("Not enough storage space (need at least 50MB)");
        return;
    }

    final String finalInputPath = inputPath;
    final String filterStr = filterCommand.toString();
    final String finalPreviewPath = previewPath;

    // 🔧 OPTIMIZED FFMPEG COMMAND (Simplified for error debugging)
    String ffmpegCmd = String.format("-y -i \"%s\" -vf %s -t 3 -c:v libx264 -preset ultrafast -pix_fmt yuv420p \"%s\"",
            finalInputPath, filterStr, finalPreviewPath);

    Log.d(TAG, "=== FFMPEG EXECUTION ===");
    Log.d(TAG, "Input file: " + finalInputPath);
    Log.d(TAG, "Input size: " + inputFile.length() + " bytes");
    Log.d(TAG, "Output path: " + finalPreviewPath);
    Log.d(TAG, "Filter: " + filterStr);
    Log.d(TAG, "Command: " + ffmpegCmd);
    Log.d(TAG, "========================");

    isProcessing = true;
    setButtonsEnabled(false);
    progressDialog = new ProgressDialog(this);
    progressDialog.setMessage("Generating preview...");
    progressDialog.setCancelable(false);
    progressDialog.show();

    executor.execute(() -> {
        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            Log.d(TAG, "=== FFMPEG RESULT ===");
            Log.d(TAG, "Return code: " + session.getReturnCode().getValue());
            Log.d(TAG, "Session state: " + session.getState());
            
            // 🔍 GET DETAILED ERROR LOGS
            String allLogs = session.getAllLogsAsString();
            String output = session.getOutput();
            String errorTrace = session.getFailStackTrace();
            
            Log.d(TAG, "All logs: " + allLogs);
            Log.d(TAG, "Output: " + output);
            
            if (errorTrace != null && !errorTrace.isEmpty()) {
                Log.e(TAG, "Error trace: " + errorTrace);
            }
            
            // Log individual session logs for detailed debugging
            session.getLogs().forEach(log -> {
                Log.d(TAG, "FFmpeg: " + log.getMessage());
            });
            
            Log.d(TAG, "===================");

            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);

                File previewFileCheck = new File(finalPreviewPath);
                
                if (ReturnCode.isSuccess(session.getReturnCode()) && 
                    previewFileCheck.exists() && previewFileCheck.length() > 0) {
                    
                    Log.d(TAG, "✅ Preview generated successfully");
                    Log.d(TAG, "Preview file size: " + previewFileCheck.length() + " bytes");
                    
                    videoView.stopPlayback();
                    videoView.setVideoPath(finalPreviewPath);
                    videoView.start();
                    isPlaying = true;
                    btnPlayPause.setImageResource(R.drawable.ic_pause);
                    showToast("Preview: " + filterStr + " applied");
                    
                } else {
                    // 🔍 DETAILED ERROR ANALYSIS
                    String errorMsg = "Preview failed: ";
                    
                    if (!ReturnCode.isSuccess(session.getReturnCode())) {
                        int errorCode = session.getReturnCode().getValue();
                        errorMsg += "FFmpeg error code " + errorCode;
                        
                        // Specific error code meanings
                        switch (errorCode) {
                            case 1:
                                errorMsg += " (General error - check input file format)";
                                break;
                            case 2:
                                errorMsg += " (Misuse of shell or command)";
                                break;
                            default:
                                errorMsg += " (Unknown error)";
                                break;
                        }
                    } else if (!previewFileCheck.exists()) {
                        errorMsg += "Output file not created";
                    } else if (previewFileCheck.length() == 0) {
                        errorMsg += "Output file is empty";
                    }
                    
                    Log.e(TAG, "❌ " + errorMsg);
                    showToast(errorMsg);
                }

                // Cleanup temp input file
                if (!finalInputPath.equals(videoPath)) {
                    File tempFile = new File(finalInputPath);
                    if (tempFile.exists() && tempFile.delete()) {
                        Log.d(TAG, "Cleaned up temp input file");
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
