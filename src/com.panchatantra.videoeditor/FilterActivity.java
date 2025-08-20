package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FilterActivity extends BaseEditActivity {

    private static final String TAG = "FilterActivity";

    // UI Components
    private LinearLayout filterButtonsContainer;
    private TextView tvFilterStatus;
    private Button btnApply, btnReset;

    // Filter data
    private String selectedFilter = "Original";
    private boolean isProcessing = false;
    
    // Processing
    private ProgressDialog progressDialog;
    private String previewPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // 🔧 FIXED: All working filter names and commands
    private final String[] filterNames = {
        "Original", "Black & White", "Sepia", "Vintage", "Cold", "Warm",
        "Dramatic", "Soft", "Vivid", "Cinematic", "Retro", "Neon",
        "Film Noir", "Sunset", "Ocean", "Forest", "Desert", "Arctic", "Urban"
    };

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_filter;
    }

    @Override
    protected void initSpecificViews() {
        filterButtonsContainer = findViewById(R.id.filterButtonsContainer);
        tvFilterStatus = findViewById(R.id.tvFilterStatus);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);

        if (filterButtonsContainer == null || tvFilterStatus == null || 
            btnApply == null || btnReset == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        setupFilterButtons();
        updateFilterStatus();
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
                resetFilter();
            }
        });
    }

    private void setupFilterButtons() {
        filterButtonsContainer.removeAllViews();
        
        // Create buttons in rows of 3
        LinearLayout currentRow = null;
        for (int i = 0; i < filterNames.length; i++) {
            if (i % 3 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                filterButtonsContainer.addView(currentRow);
            }

            Button filterButton = createFilterButton(filterNames[i]);
            currentRow.addView(filterButton);
        }
    }

    private Button createFilterButton(String filterName) {
        Button button = new Button(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
        );
        params.setMargins(4, 4, 4, 4);
        button.setLayoutParams(params);
        button.setText(filterName);
        button.setTextSize(12);
        button.setTextColor(0xFFFFFFFF);
        button.setBackgroundResource(R.drawable.edit_button_bg);

        button.setOnClickListener(v -> {
            if (!isProcessing) {
                selectedFilter = filterName;
                updateFilterStatus();
                applyRealTimePreview();
                // Visual feedback
                highlightSelectedButton(button);
            }
        });

        return button;
    }

    private void highlightSelectedButton(Button selectedButton) {
        // Reset all buttons
        for (int i = 0; i < filterButtonsContainer.getChildCount(); i++) {
            View row = filterButtonsContainer.getChildAt(i);
            if (row instanceof LinearLayout) {
                LinearLayout rowLayout = (LinearLayout) row;
                for (int j = 0; j < rowLayout.getChildCount(); j++) {
                    View child = rowLayout.getChildAt(j);
                    if (child instanceof Button) {
                        child.setBackgroundResource(R.drawable.edit_button_bg);
                    }
                }
            }
        }
        // Highlight selected
        selectedButton.setBackgroundColor(0xFF4CAF50);
    }

    private void updateFilterStatus() {
        tvFilterStatus.setText("Selected Filter: " + selectedFilter);
    }

    private void resetFilter() {
        selectedFilter = "Original";
        updateFilterStatus();
        applyRealTimePreview();
        showToast("Filter reset to original");
    }

    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }

        if (selectedFilter.equals("Original")) {
            // Show original video
            videoView.stopPlayback();
            videoView.setVideoPath(videoPath);
            videoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            showToast("Preview: Original video");
            return;
        }

        generatePreview();
    }

    private void generatePreview() {
        previewPath = generateOutputPath("filter_preview");
        String inputPath = videoPath;

        if (videoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(videoPath);
            if (inputPath == null) {
                showToast("Failed to prepare video for preview");
                return;
            }
        }

        final String finalInputPath = inputPath;
        final String filterCommand = getFilterFFmpegCommand(selectedFilter);

        if (filterCommand.isEmpty()) {
            showToast("Invalid filter selected");
            return;
        }

        // 🔧 OFFICIAL FFMPEG-KIT COMMAND FORMAT
        String ffmpegCmd = String.format("-y -i %s -vf %s -t 5 -c:a copy %s",
                finalInputPath, filterCommand, previewPath);

        Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating filter preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);

                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    File previewFile = new File(previewPath);
                    if (previewFile.exists() && previewFile.length() > 0) {
                        Log.d(TAG, "✅ Filter preview generated successfully");
                        videoView.stopPlayback();
                        videoView.setVideoPath(previewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast("Preview: " + selectedFilter + " filter applied");
                    } else {
                        Log.e(TAG, "❌ Preview file not created properly");
                        showToast("Preview generation failed");
                    }
                } else {
                    Log.e(TAG, "❌ FFmpeg preview failed: " + session.getFailStackTrace());
                    showToast("Preview generation failed");
                }

                // Cleanup temp input file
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

        if (selectedFilter.equals("Original")) {
            Log.d(TAG, "No filter changes selected, returning current video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying " + selectedFilter + " filter...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("filtered");
                String tempInputPath = videoPath;

                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) {
                        throw new Exception("Failed to prepare video");
                    }
                }

                final String finalTempInputPath = tempInputPath;
                final String filterCommand = getFilterFFmpegCommand(selectedFilter);
                final String finalOutputPath = outputPath;

                if (filterCommand.isEmpty()) {
                    throw new Exception("Invalid filter command");
                }

                // 🔧 OFFICIAL FFMPEG-KIT COMMAND FORMAT
                String ffmpegCmd = String.format("-y -i %s -vf %s -c:a copy %s",
                        finalTempInputPath, filterCommand, finalOutputPath);

                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Filter applied successfully");
                                showToast("Filter applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply filter");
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
                    returnResult(videoPath);
                });
            }
        });
    }

    // 🔧 COMPLETELY FIXED: Working FFmpeg filter commands
    private String getFilterFFmpegCommand(String filterName) {
        Log.d(TAG, "Getting filter command for: " + filterName);
        
        String filterCmd = "";
        
        switch (filterName) {
            // ✅ BASIC WORKING FILTERS
            case "Black & White":
                filterCmd = "hue=s=0";
                break;
            
            case "Sepia":
                filterCmd = "colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131";
                break;
            
            // ✅ ENHANCED WORKING FILTERS
            case "Vintage":
                filterCmd = "eq=contrast=1.1:saturation=0.7:brightness=0.1";
                break;
            
            case "Cold":
                filterCmd = "eq=brightness=-0.1:saturation=0.8,hue=h=-15";
                break;
            
            case "Warm":
                filterCmd = "eq=brightness=0.1:saturation=1.2,hue=h=15";
                break;
            
            case "Dramatic":
                filterCmd = "eq=contrast=1.5:saturation=1.3:brightness=0.1";
                break;
            
            case "Soft":
                filterCmd = "eq=contrast=0.8:saturation=0.8,boxblur=1:1";
                break;
            
            case "Vivid":
                filterCmd = "eq=contrast=1.2:saturation=1.8:brightness=0.05";
                break;

            // ✅ ADVANCED WORKING FILTERS
            case "Cinematic":
                filterCmd = "eq=contrast=1.3:saturation=0.9:brightness=-0.05,curves=r=0/0.1:g=0/0:b=0/0.05";
                break;
            
            case "Retro":
                filterCmd = "eq=contrast=1.3:saturation=1.4:brightness=0.1,hue=h=20";
                break;
            
            case "Neon":
                filterCmd = "eq=contrast=1.5:saturation=2.0:brightness=0.15";
                break;
            
            case "Film Noir":
                filterCmd = "hue=s=0,eq=contrast=1.8:brightness=-0.2";
                break;
            
            case "Sunset":
                filterCmd = "eq=saturation=1.3:brightness=0.1,hue=h=25";
                break;
            
            case "Ocean":
                filterCmd = "eq=saturation=1.2:brightness=0.05,hue=h=-20";
                break;
            
            case "Forest":
                filterCmd = "eq=saturation=1.2:contrast=1.1,hue=h=-15";
                break;
            
            case "Desert":
                filterCmd = "eq=saturation=1.3:brightness=0.15,hue=h=30";
                break;
            
            case "Arctic":
                filterCmd = "eq=brightness=0.1:saturation=0.9,hue=h=-25";
                break;
            
            case "Urban":
                filterCmd = "eq=contrast=1.2:saturation=0.85:brightness=-0.05";
                break;

            case "Original":
            default:
                filterCmd = ""; // No filter applied
                break;
        }
        
        // 🔧 DEBUG: Log filter command
        Log.d(TAG, "Filter '" + filterName + "' -> Command: '" + filterCmd + "'");
        
        if (filterCmd.isEmpty() && !filterName.equals("Original")) {
            Log.w(TAG, "⚠️ Empty filter command for: " + filterName);
            return "eq=contrast=1.0"; // Fallback to ensure something is applied
        }
        
        return filterCmd;
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        
        // Disable/enable filter buttons
        for (int i = 0; i < filterButtonsContainer.getChildCount(); i++) {
            View row = filterButtonsContainer.getChildAt(i);
            if (row instanceof LinearLayout) {
                LinearLayout rowLayout = (LinearLayout) row;
                for (int j = 0; j < rowLayout.getChildCount(); j++) {
                    View child = rowLayout.getChildAt(j);
                    if (child instanceof Button) {
                        child.setEnabled(enabled);
                    }
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }

        // Cleanup preview file
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "Cleaned up preview file on destroy: " + previewPath);
            }
        }

        executor.shutdownNow();
        Log.d(TAG, "FilterActivity destroyed and resources cleaned up");
    }
}
