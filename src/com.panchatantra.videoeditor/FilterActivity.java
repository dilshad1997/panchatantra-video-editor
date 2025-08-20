package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.util.Log;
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

    private Button btnApply, btnReset, btnPreview;
    private LinearLayout filterContainer;
    private TextView tvSelectedFilter, tvFilterDescription, tvFilterStatus;
    
    private String selectedFilter = "Original";
    
    private boolean isProcessing = false;
    private static final String TAG = "FilterActivity";
    private ProgressDialog progressDialog;
    private String previewPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // 🔧 ENHANCED: 19 Premium Filters
    private String[] filters = {
            "Original", "Vintage", "Black & White", "Sepia",
            "Cold", "Warm", "Dramatic", "Soft", "Vivid",
            "Cinematic", "Retro", "Neon", "Film Noir", "Sunset",
            "Ocean", "Forest", "Desert", "Arctic", "Urban"
    };

    private String[] filterDescriptions = {
            "No filter applied",
            "Classic vintage film look",
            "Timeless monochrome style", 
            "Warm brown tones",
            "Cool blue undertones",
            "Enhanced warm colors",
            "High contrast and saturation",
            "Gentle and dreamy",
            "Bright and colorful",
            "Professional movie look",
            "80s nostalgic vibes",
            "Electric cyberpunk style",
            "Classic detective movie",
            "Golden hour warmth",
            "Deep blue water tones",
            "Natural green ambiance",
            "Sandy warm atmosphere",
            "Cool winter palette",
            "Modern city aesthetic"
    };

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_filter;
    }

    @Override
    protected void initSpecificViews() {
        filterContainer = findViewById(R.id.filterContainer);
        tvSelectedFilter = findViewById(R.id.tvSelectedFilter);
        tvFilterDescription = findViewById(R.id.tvFilterDescription);
        tvFilterStatus = findViewById(R.id.tvFilterStatus);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);

        if (filterContainer == null || btnApply == null || btnReset == null || 
            tvSelectedFilter == null || tvFilterStatus == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        setupFilterGrid();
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

        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                applyRealTimePreview();
            }
        });
    }

    private void setupFilterGrid() {
        filterContainer.removeAllViews();

        LinearLayout currentRow = null;
        for (int i = 0; i < filters.length; i++) {
            // Create new row every 3 buttons
            if (i % 3 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                filterContainer.addView(currentRow);
            }

            Button filterButton = createFilterButton(filters[i], filterDescriptions[i], i);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, 100, 1.0f
            );
            params.setMargins(3, 3, 3, 3);
            filterButton.setLayoutParams(params);
            currentRow.addView(filterButton);
        }
    }

    private Button createFilterButton(String filterName, String description, int index) {
        Button button = new Button(this);
        button.setText(filterName);
        button.setTextSize(10);
        button.setTextColor(0xFFFFFFFF);

        // Different colors for filter categories
        if (filterName.equals("Original")) {
            button.setBackgroundColor(0xFF4CAF50); // Green
        } else if (index >= 9) {
            button.setBackgroundColor(0xFF9C27B0); // Purple for new filters
        } else {
            button.setBackgroundColor(0xFF666666); // Gray for classic
        }

        button.setOnClickListener(v -> {
            if (!isProcessing) {
                selectedFilter = filterName;
                updateSelectedFilter();
                updateFilterDescription(description);
                updateFilterStatus();

                // Visual feedback animation
                button.animate()
                        .scaleX(1.2f)
                        .scaleY(1.2f)
                        .setDuration(100)
                        .withEndAction(() -> {
                            button.animate()
                                    .scaleX(1.0f)
                                    .scaleY(1.0f)
                                    .setDuration(100);
                        });
                
                showToast("Filter: " + filterName + " selected");
            }
        });

        return button;
    }

    private void updateSelectedFilter() {
        tvSelectedFilter.setText("Selected: " + selectedFilter);
    }

    private void updateFilterDescription(String description) {
        tvFilterDescription.setText(description);
    }

    private void updateFilterStatus() {
        tvFilterStatus.setText("Filter: " + selectedFilter + " ready to apply");
    }

    private void resetFilter() {
        selectedFilter = "Original";
        updateSelectedFilter();
        updateFilterDescription(filterDescriptions[0]);
        updateFilterStatus();
        showToast("Filter reset to original");
    }

    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }

        if (selectedFilter.equals("Original")) {
            videoView.stopPlayback();
            videoView.setVideoPath(videoPath);
            videoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            showToast("Preview: Original video");
            return;
        }

        // 🔧 FIXED: Proper file path handling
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
        final String finalPreviewPath = previewPath;
        final String filterCommand = getFilterFFmpegCommand(selectedFilter);

        // 🔧 OFFICIAL FFMPEG-KIT COMMAND FORMAT (No quotes around paths)
        String ffmpegCmd = String.format("-y -i %s -vf %s -t 5 -c:a copy %s",
                finalInputPath, filterCommand, finalPreviewPath);

        Log.d(TAG, "FFmpeg preview command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating filter preview...");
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
                        Log.d(TAG, "✅ Filter preview generated successfully");
                        videoView.stopPlayback();
                        videoView.setVideoPath(finalPreviewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast("Preview: " + selectedFilter + " filter applied");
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

        if (selectedFilter.equals("Original")) {
            Log.d(TAG, "No filter changes selected, returning current video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying filter transformations...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("filtered");
                String tempInputPath = videoPath;

                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) throw new Exception("Failed to prepare video");
                }

                final String finalTempInputPath = tempInputPath;
                final String finalOutputPath = outputPath;
                final String filterCommand = getFilterFFmpegCommand(selectedFilter);

                // 🔧 OFFICIAL COMMAND FORMAT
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

    // 🔧 ENHANCED: Professional FFmpeg filter commands for all 19 filters
    private String getFilterFFmpegCommand(String filterName) {
        switch (filterName) {
            // Original 9 filters
            case "Vintage": 
                return "curves=vintage,eq=contrast=1.1:saturation=0.9";
            case "Black & White": 
                return "hue=s=0";
            case "Sepia": 
                return "colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131";
            case "Cold": 
                return "eq=brightness=-0.05:saturation=0.8,colortemperature=temperature=9000";
            case "Warm": 
                return "eq=brightness=0.05:saturation=1.2,colortemperature=temperature=3200";
            case "Dramatic": 
                return "eq=contrast=1.5:saturation=1.3,unsharp=5:5:1.0";
            case "Soft": 
                return "eq=contrast=0.8:saturation=0.8,gblur=sigma=0.5";
            case "Vivid": 
                return "eq=contrast=1.2:saturation=1.8:brightness=0.05";

            // 10 NEW PREMIUM FILTERS
            case "Cinematic": 
                return "curves=r='0/0.11 0.42/0.51 1/0.95':g='0/0 0.5/0.48 1/1':b='0/0.05 0.5/0.5 1/0.89',eq=contrast=1.2";
            case "Retro": 
                return "eq=contrast=1.3:saturation=1.4,colorchannelmixer=rr=1.1:gg=0.9:bb=0.7,vignette=angle=PI/3";
            case "Neon": 
                return "eq=contrast=1.5:saturation=2.0:brightness=0.1,colorbalance=ms=0.3:bs=-0.2";
            case "Film Noir": 
                return "hue=s=0,eq=contrast=1.8:brightness=-0.2,vignette=angle=PI/4";
            case "Sunset": 
                return "colortemperature=temperature=2700,eq=saturation=1.3:brightness=0.1,colorbalance=rs=0.3";
            case "Ocean": 
                return "colorbalance=cs=0.4:bs=0.3,eq=saturation=1.2,colortemperature=temperature=6500";
            case "Forest": 
                return "colorbalance=gs=0.4:cs=-0.1,eq=saturation=1.1:contrast=1.1";
            case "Desert": 
                return "colortemperature=temperature=3000,colorbalance=ys=0.3:rs=0.2,eq=saturation=1.2";
            case "Arctic": 
                return "colortemperature=temperature=8000,colorbalance=cs=0.2:bs=0.1,eq=brightness=0.1";
            case "Urban": 
                return "eq=contrast=1.3:saturation=0.9:brightness=-0.05,colorbalance=ms=-0.1:bs=0.1";

            default: 
                return "null"; // Original - no filter
        }
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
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
        Log.d(TAG, "FilterActivity destroyed and resources cleaned up");
    }
}
