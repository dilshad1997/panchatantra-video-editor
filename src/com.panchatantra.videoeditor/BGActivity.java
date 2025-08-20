package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BGActivity extends BaseEditActivity {

    private static final String TAG = "BGActivity";
    
    // UI Components
    private LinearLayout bgSelectContainer;
    private TextView tvSimilarity, tvBlend, tvChromaStatus;
    private SeekBar seekBarSimilarity, seekBarBlend;
    private Button btnApply, btnReset, btnPreview;
    
    // Chroma Key Properties
    private float similarity = 0.1f;  // Green detection sensitivity
    private float blend = 0.0f;       // Edge softness
    private boolean isProcessing = false;
    private String previewPath;
    
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ProgressDialog progressDialog;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_bg;
    }

    @Override
    protected void initSpecificViews() {
        bgSelectContainer = findViewById(R.id.bgSelectContainer);
        tvSimilarity = findViewById(R.id.tvSimilarity);
        tvBlend = findViewById(R.id.tvBlend);
        tvChromaStatus = findViewById(R.id.tvChromaStatus);
        seekBarSimilarity = findViewById(R.id.seekBarSimilarity);
        seekBarBlend = findViewById(R.id.seekBarBlend);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        
        // Validate required views
        if (seekBarSimilarity == null || seekBarBlend == null || btnApply == null ||
            btnReset == null || tvSimilarity == null || tvBlend == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }
        
        setupSeekBars();
        updateChromaStatus();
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
                resetChromaKey();
            }
        });
        
        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                applyRealTimePreview();
            }
        });
    }

    private void setupSeekBars() {
        // Similarity SeekBar (0-100%)
        seekBarSimilarity.setMax(100);
        seekBarSimilarity.setProgress((int)(similarity * 100));
        
        seekBarSimilarity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    similarity = progress / 100.0f;
                    updateChromaStatus();
                    // Debounced preview update
                    uiHandler.removeCallbacksAndMessages(null);
                    uiHandler.postDelayed(() -> applyRealTimePreview(), 300);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        // Blend SeekBar (0-100%)
        seekBarBlend.setMax(100);
        seekBarBlend.setProgress((int)(blend * 100));
        
        seekBarBlend.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    blend = progress / 100.0f;
                    updateChromaStatus();
                    // Debounced preview update
                    uiHandler.removeCallbacksAndMessages(null);
                    uiHandler.postDelayed(() -> applyRealTimePreview(), 300);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void updateChromaStatus() {
        if (tvSimilarity != null) {
            tvSimilarity.setText("Sensitivity: " + (int)(similarity * 100) + "%");
        }
        if (tvBlend != null) {
            tvBlend.setText("Edge Softness: " + (int)(blend * 100) + "%");
        }
        if (tvChromaStatus != null) {
            String status = similarity == 0.0f && blend == 0.0f ? 
                "No chroma key applied" : 
                "Green screen removal active";
            tvChromaStatus.setText("Status: " + status);
        }
        
        Log.d(TAG, "Chroma updated: similarity=" + similarity + ", blend=" + blend);
    }

    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }
        
        if (similarity == 0.0f && blend == 0.0f) {
            // Reset to original video
            videoView.stopPlayback();
            videoView.setVideoPath(videoPath);
            videoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            showToast("Preview: No chroma key applied");
            return;
        }

        // Generate preview with chroma key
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
        final String finalPreviewPath = previewPath;
        
        String chromaFilter = getChromaKeyFilter(similarity, blend);
        String ffmpegCmd = String.format("-y -i %s -vf %s -t 5 -c:a copy %s",
            finalInputPath, chromaFilter, finalPreviewPath);
        
        Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating chroma key preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                
                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    File previewFile = new File(finalPreviewPath);
                    if (previewFile.exists() && previewFile.length() > 0) {
                        Log.d(TAG, "✅ Chroma key preview generated successfully");
                        videoView.stopPlayback();
                        videoView.setVideoPath(finalPreviewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast("Preview: Green screen removed");
                    } else {
                        Log.e(TAG, "❌ Preview file not created properly");
                        showToast("Preview generation failed");
                    }
                } else {
                    Log.e(TAG, "❌ FFmpeg preview failed: " + session.getFailStackTrace());
                    showToast("Chroma key preview failed");
                }
                
                // Cleanup temp input file
                if (!finalInputPath.equals(videoPath)) {
                    new File(finalInputPath).delete();
                }
            });
        });
    }

    private void resetChromaKey() {
        similarity = 0.1f;
        blend = 0.0f;
        seekBarSimilarity.setProgress((int)(similarity * 100));
        seekBarBlend.setProgress((int)(blend * 100));
        updateChromaStatus();
        
        // Reset video to original
        if (isVideoReady) {
            videoView.stopPlayback();
            videoView.setVideoPath(videoPath);
            videoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
        
        showToast("Chroma key settings reset");
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }
        
        if (similarity == 0.0f && blend == 0.0f) {
            Log.d(TAG, "No chroma key applied, returning original video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying chroma key effect...");
        progressDialog.setCancelable(false);
        progressDialog.show();
        
        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("chromakey");
                String tempInputPath = videoPath;
                
                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) {
                        throw new Exception("Failed to prepare video");
                    }
                }

                final String finalTempInputPath = tempInputPath;
                final String finalOutputPath = outputPath;
                
                String chromaFilter = getChromaKeyFilter(similarity, blend);
                String ffmpegCmd = String.format("-y -i %s -vf %s -c:v libx264 -preset fast -c:a copy %s",
                    finalTempInputPath, chromaFilter, finalOutputPath);
                
                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        
                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Chroma key applied successfully");
                                showToast("Green screen removal applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Chroma key processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply chroma key");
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

    private String getChromaKeyFilter(float similarity, float blend) {
        // Advanced chroma key filter with multiple parameters for better results
        return String.format(
            "chromakey=color=0x00FF00:similarity=%.3f:blend=%.3f:yuv=1",
            similarity, blend
        );
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        seekBarSimilarity.setEnabled(enabled);
        seekBarBlend.setEnabled(enabled);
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
        Log.d(TAG, "BGActivity destroyed successfully");
    }
}
