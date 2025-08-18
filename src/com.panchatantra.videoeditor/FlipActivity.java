package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;
import java.io.File;
import java.util.concurrent.Executors;

public class FlipActivity extends BaseEditActivity {
    private Button btnFlipHorizontal, btnFlipVertical, btnApply, btnReset;
    private TextView tvFlipStatus;
    private boolean horizontalFlip = false, verticalFlip = false;
    private boolean isProcessing = false;
    private static final String TAG = "FlipActivity";
    private ProgressDialog progressDialog;
    private String previewPath;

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

        previewPath = generateOutputPath("preview");
        String inputPath = videoPath;
        if (videoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(videoPath);
            if (inputPath == null) {
                showToast("Failed to prepare video for preview");
                return;
            }
        }

        String[] ffmpegCommand = {
            "-i", inputPath,
            "-vf", filterCommand.toString(),
            "-t", "5", // Limit to 5 seconds for preview
            "-c:v", "libx264",
            "-preset", "ultrafast",
            "-c:a", "copy",
            previewPath
        };

        isProcessing = true;
        setButtonsEnabled(false);
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        String finalInputPath = inputPath;
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                FFmpegKit.executeAsync(String.join(" ", ffmpegCommand), new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        File previewFile = new File(previewPath);
                        if (ReturnCode.isSuccess(session.getReturnCode()) && previewFile.exists() && previewFile.length() > 0) {
                            uiHandler.post(() -> {
                                progressDialog.dismiss();
                                isProcessing = false;
                                setButtonsEnabled(true);
                                videoView.stopPlayback();
                                videoView.setVideoPath(previewPath);
                                videoView.start();
                                isPlaying = true;
                                btnPlayPause.setImageResource(R.drawable.ic_pause);
                                showToast("Preview: Flip " + (filterCommand.length() > 0 ? filterCommand.toString() : "None"));
                            });
                        } else {
                            uiHandler.post(() -> {
                                progressDialog.dismiss();
                                isProcessing = false;
                                setButtonsEnabled(true);
                                showToast("Failed to generate preview");
                            });
                        }
                        if (!finalInputPath.equals(videoPath)) {
                            File tempFile = new File(finalInputPath);
                            if (tempFile.exists() && tempFile.delete()) {
                                Log.d(TAG, "Cleaned up temp input file: " + finalInputPath);
                            }
                        }
                    }
                });
            } catch (Exception e) {
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Failed to generate preview: " + e.getMessage());
                });
                if (!finalInputPath.equals(videoPath)) {
                    File tempFile = new File(finalInputPath);
                    if (tempFile.exists() && tempFile.delete()) {
                        Log.d(TAG, "Cleaned up temp input file: " + finalInputPath);
                    }
                }
            }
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

        Executors.newSingleThreadExecutor().execute(() -> {
            String result = performFlipOperation();
            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                if (result != null && new File(result).exists()) {
                    Log.d(TAG, "Flip applied successfully, returning: " + result);
                    showToast("Flip applied successfully!");
                    returnResult(result);
                } else {
                    Log.e(TAG, "Flip processing failed");
                    showToast("Failed to apply flip. Please try again.");
                    returnResult(videoPath);
                }
            });
        });
    }

    private String performFlipOperation() {
        String tempInputPath = null;
        String finalTempInputPath = null;
        try 
       
       {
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

            String inputPath = videoPath;
            if (videoPath.startsWith("content://")) {
                tempInputPath = copyVideoToInternalStorage(videoPath);
                if (tempInputPath == null) return null;
                inputPath = tempInputPath;
            }
            finalTempInputPath = tempInputPath; // Store in final variable for callback

            String[] ffmpegCommand = {
                "-i", inputPath,
                "-vf", filterCommand.toString(),
                "-c:v", "libx264",
                "-preset", "medium",
                "-c:a", "copy",
                outputPath
            };

            Log.d(TAG, "FFmpeg command: " + String.join(" ", ffmpegCommand));
            FFmpegKit.executeAsync(String.join(" ", ffmpegCommand), new FFmpegSessionCompleteCallback() {
                @Override
                private String performFlipOperation() {
    String tempInputPath = videoPath; // Initialize with videoPath
    final String finalTempInputPath; // Final variable for callback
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

        // Determine inputPath and finalTempInputPath in one step
        if (videoPath.startsWith("content://")) {
            tempInputPath = copyVideoToInternalStorage(videoPath);
            if (tempInputPath == null) return null;
            finalTempInputPath = tempInputPath;
        } else {
            finalTempInputPath = null; // No temp file needed for file paths
        }

        String[] ffmpegCommand = {
            "-i", tempInputPath,
            "-vf", filterCommand.toString(),
            "-c:v", "libx264",
            "-preset", "medium",
            "-c:a", "copy",
            outputPath
        };

        Log.d(TAG, "FFmpeg command: " + String.join(" ", ffmpegCommand));
        FFmpegKit.executeAsync(String.join(" ", ffmpegCommand), new FFmpegSessionCompleteCallback() {
            @Override
            public void apply(FFmpegSession session) {
                File outputFileCheck = new File(outputPath);
                if (ReturnCode.isSuccess(session.getReturnCode()) && outputFileCheck.exists() && outputFileCheck.length() > 0) {
                    uiHandler.post(() -> {
                        Log.d(TAG, "Flip processing completed: " + outputPath);
                        // Handled in applyChanges callback
                    });
                } else {
                    uiHandler.post(() -> {
                        Log.e(TAG, "FFmpeg failed with return code: " + session.getReturnCode());
                    });
                }
                if (finalTempInputPath != null && !finalTempInputPath.equals(videoPath)) {
                    File tempFile = new File(finalTempInputPath);
                    if (tempFile.exists() && tempFile.delete()) {
                        Log.d(TAG, "Cleaned up temp input file: " + finalTempInputPath);
                    }
                }
            }
        });

        return outputPath;

    } catch (Exception e) {
        Log.e(TAG, "Error in flip processing: " + e.getMessage(), e);
        if (finalTempInputPath != null && !finalTempInputPath.equals(videoPath)) {
            File tempFile = new File(finalTempInputPath);
            if (tempFile.exists() && tempFile.delete()) {
                Log.d(TAG, "Cleaned up temp input file: " + finalTempInputPath);
            }
        }
        return null;
    } finally {
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "Cleaned up preview file: " + previewPath);
            }
        }
    }
}

    private void setButtonsEnabled(boolean enabled) {
        btnFlipHorizontal.setEnabled(enabled);
        btnFlipVertical.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
    }

    private void copyFile(File source, File dest) throws Exception {
        try (java.io.FileInputStream inStream = new java.io.FileInputStream(source);
             java.io.FileOutputStream outStream = new java.io.FileOutputStream(dest)) {
            java.nio.channels.FileChannel inChannel = inStream.getChannel();
            java.nio.channels.FileChannel outChannel = outStream.getChannel();
            inChannel.transferTo(0, inChannel.size(), outChannel);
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
                Log.d(TAG, "Cleaned up preview file on destroy: " + previewPath);
            }
        }
    }
