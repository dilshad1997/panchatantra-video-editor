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

    previewPath = generateOutputPath("preview");
    String inputPath = videoPath;
    
    // 🔧 Content URI को file path में convert करें
    if (videoPath.startsWith("content://")) {
        inputPath = copyVideoToInternalStorage(videoPath);
        if (inputPath == null) {
            showToast("Failed to prepare video for preview");
            return;
        }
    }

    final String finalInputPath = inputPath;
    final String filterStr = filterCommand.toString();
    final String finalPreviewPath = previewPath;

    // 🔧 Proper FFmpeg command format (no quotes around filter)
    String ffmpegCmd = String.format("-i \"%s\" -vf %s -t 5 -c:v libx264 -preset ultrafast -c:a copy -y \"%s\"",
            finalInputPath, filterStr, finalPreviewPath);

    Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);
    
    isProcessing = true;
    setButtonsEnabled(false);
    progressDialog = new ProgressDialog(this);
    progressDialog.setMessage("Generating preview...");
    progressDialog.setCancelable(false);
    progressDialog.show();

    executor.execute(() -> {
        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            Log.d(TAG, "FFmpeg session return code: " + session.getReturnCode());
            Log.d(TAG, "FFmpeg session output: " + session.getOutput());
            
            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                Log.e(TAG, "FFmpeg Error: " + session.getFailStackTrace());
            }
            
            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);

                File previewFile = new File(finalPreviewPath);
                Log.d(TAG, "Preview file exists: " + previewFile.exists() + ", size: " + previewFile.length());
                
                if (ReturnCode.isSuccess(session.getReturnCode()) && previewFile.exists() && previewFile.length() > 0) {
                    videoView.stopPlayback();
                    videoView.setVideoPath(finalPreviewPath);
                    videoView.start();
                    isPlaying = true;
                    btnPlayPause.setImageResource(R.drawable.ic_pause);
                    showToast("Preview: Flip " + filterStr);
                } else {
                    Log.e(TAG, "Preview generation failed");
                    showToast("Failed to generate preview. Check logs for details.");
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
