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

    // 🔧 FIXED: Proper file path handling
    previewPath = generateOutputPath("preview");
    String inputPath = videoPath;
    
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

    // 🔧 OFFICIAL FFMPEG-KIT COMMAND FORMAT (No quotes around paths)
    String ffmpegCmd = String.format("-y -i %s -vf %s -t 3 -c:a copy %s",
            finalInputPath, filterStr, finalPreviewPath);

    Log.d(TAG, "FFmpeg command: " + ffmpegCmd);

    isProcessing = true;
    setButtonsEnabled(false);
    progressDialog = new ProgressDialog(this);
    progressDialog.setMessage("Generating preview...");
    progressDialog.setCancelable(false);
    progressDialog.show();

    // 🔧 OFFICIAL FFMPEG-KIT ASYNC EXECUTION[63]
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
                    showToast("Preview: " + filterStr + " applied");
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

    StringBuilder filterCommand = new StringBuilder();
    if (horizontalFlip) filterCommand.append("hflip");
    if (verticalFlip) {
        if (filterCommand.length() > 0) filterCommand.append(",");
        filterCommand.append("vflip");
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
            String tempInputPath = videoPath;
            
            if (videoPath.startsWith("content://")) {
                tempInputPath = copyVideoToInternalStorage(videoPath);
                if (tempInputPath == null) throw new Exception("Failed to prepare video");
            }

            final String finalTempInputPath = tempInputPath;
            final String filterStr = filterCommand.toString();
            final String finalOutputPath = outputPath;

            // 🔧 OFFICIAL COMMAND FORMAT[21]
            String ffmpegCmd = String.format("-y -i %s -vf %s -c:a copy %s",
                    finalTempInputPath, filterStr, finalOutputPath);

            Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);

            FFmpegKit.executeAsync(ffmpegCmd, session -> {
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);

                    if (ReturnCode.isSuccess(session.getReturnCode())) {
                        File outputFile = new File(finalOutputPath);
                        if (outputFile.exists() && outputFile.length() > 0) {
                            Log.d(TAG, "✅ Flip applied successfully");
                            showToast("Flip applied successfully!");
                            returnResult(finalOutputPath);
                        } else {
                            Log.e(TAG, "Output file creation failed");
                            showToast("Processing failed");
                            returnResult(videoPath);
                        }
                    } else {
                        Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                        showToast("Failed to apply flip");
                        returnResult(videoPath);
                    }

                    // Cleanup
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
