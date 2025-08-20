package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;
import android.view.View;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SpeedActivity extends BaseEditActivity {

    private static final String TAG = "SpeedActivity";

    // UI Components
    private TextView tvSpeedValue, tvOriginalDuration, tvNewDuration, tvSpeedStatus;
    private SeekBar speedSeekBar;
    private LinearLayout presetContainer;
    private Button btnApply, btnReset, btnPreview;
    private ToggleButton togglePreserveAudio, toggleSmooth;

    // Speed values
    private float speedMultiplier = 1.0f;
    private int videoDurationMs = 0;
    private boolean preserveAudioPitch = true;
    private boolean smoothTransition = true;

    // 🔧 NEW: Processing variables like FlipActivity
    private boolean isProcessing = false;
    private ProgressDialog progressDialog;
    private String previewPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // Preset speeds with labels
    private float[] presetSpeeds = {0.1f, 0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 5.0f, 10.0f, 20.0f};
    private String[] presetLabels = {"0.1x", "0.25x", "0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x", "3x", "5x", "10x", "20x"};

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_speed;
    }

    @Override
    protected void initSpecificViews() {
        Log.d(TAG, "Initializing SpeedActivity with video: " + videoPath);

        initSpeedControls();
        setupSpeedSeekBar();
        setupPresetButtons();

        // 🔧 VALIDATION: Check if all required views are found
        if (speedSeekBar == null || btnApply == null || btnReset == null || tvSpeedStatus == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        getVideoDuration();
        updateAllDisplays();
    }

    private void initSpeedControls() {
        tvSpeedValue = findViewById(R.id.tvSpeedValue);
        tvOriginalDuration = findViewById(R.id.tvOriginalDuration);
        tvNewDuration = findViewById(R.id.tvNewDuration);
        tvSpeedStatus = findViewById(R.id.tvSpeedStatus);
        speedSeekBar = findViewById(R.id.speedSeekBar);
        presetContainer = findViewById(R.id.presetContainer);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        togglePreserveAudio = findViewById(R.id.togglePreserveAudio);
        toggleSmooth = findViewById(R.id.toggleSmooth);
    }

    private void getVideoDuration() {
        uiHandler.postDelayed(() -> {
            if (videoView != null) {
                videoDurationMs = videoView.getDuration();
                if (videoDurationMs <= 0) videoDurationMs = 30000; // Default 30 seconds
                Log.d(TAG, "Video duration: " + videoDurationMs + "ms");
                updateAllDisplays();
            }
        }, 1000);
    }

    @Override
    protected void setupSpecificListeners() {
        // 🔧 FIXED: Add processing state checks like FlipActivity
        btnApply.setOnClickListener(v -> {
            if (!isProcessing && validateSpeedValues()) {
                applyChanges();
            }
        });

        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetSpeed();
            }
        });

        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                applyRealTimePreview();
            }
        });

        togglePreserveAudio.setOnCheckedChangeListener((button, isChecked) -> {
            preserveAudioPitch = isChecked;
            updateSpeedStatus();
        });

        toggleSmooth.setOnCheckedChangeListener((button, isChecked) -> {
            smoothTransition = isChecked;
            updateSpeedStatus();
        });
    }

    private void setupSpeedSeekBar() {
        speedSeekBar.setMin(10);   // 0.1x speed
        speedSeekBar.setMax(2000); // 20x speed
        speedSeekBar.setProgress(100); // 1x speed

        speedSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    speedMultiplier = progress / 100.0f;
                    updateAllDisplays();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                animateSeekBar(seekBar, true);
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                animateSeekBar(seekBar, false);
            }
        });
    }

    private void animateSeekBar(SeekBar seekBar, boolean isActive) {
        float scale = isActive ? 1.05f : 1.0f;
        seekBar.animate()
                .scaleX(scale)
                .scaleY(scale)
                .setDuration(200)
                .start();
    }

    private void setupPresetButtons() {
        presetContainer.removeAllViews();

        LinearLayout currentRow = null;

        for (int i = 0; i < presetSpeeds.length; i++) {
            if (i % 4 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                presetContainer.addView(currentRow);
            }

            Button presetButton = createPresetButton(presetSpeeds[i], presetLabels[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, 70, 1.0f
            );
            params.setMargins(3, 3, 3, 3);
            presetButton.setLayoutParams(params);

            currentRow.addView(presetButton);
        }
    }

    private Button createPresetButton(float speed, String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(0xFF000000); // Dark text
        button.setTextSize(11);
        button.setBackground(getResources().getDrawable(R.drawable.grey_button_bg));

        // Highlight special speeds
        if (speed <= 0.25f) {
            button.setBackgroundColor(0xFF4CAF50); // Green for slow motion
        } else if (speed >= 5.0f) {
            button.setBackgroundColor(0xFFFF5722); // Red for fast forward
        } else {
            button.setBackgroundColor(0xFF666666); // Grey background
        }

        button.setOnClickListener(v -> {
            if (!isProcessing) {
                speedMultiplier = speed;
                speedSeekBar.setProgress((int) (speed * 100));
                updateAllDisplays();

                // Show speed-specific tips
                if (speed <= 0.5f) {
                    showToast("Slow Motion Mode - Great for action sequences!");
                } else if (speed >= 3.0f) {
                    showToast("Time Lapse Mode - Perfect for long processes!");
                }
            }
        });

        return button;
    }

    private boolean validateSpeedValues() {
        if (speedMultiplier <= 0.05f) {
            showToast("Speed too slow! Minimum 0.1x allowed");
            return false;
        }

        if (speedMultiplier > 25.0f) {
            showToast("Speed too fast! Maximum 20x allowed");
            return false;
        }

        return true;
    }

    private void resetSpeed() {
        speedMultiplier = 1.0f;
        preserveAudioPitch = true;
        smoothTransition = true;

        speedSeekBar.setProgress(100);
        togglePreserveAudio.setChecked(true);
        toggleSmooth.setChecked(true);

        updateAllDisplays();
        showToast("Speed settings reset to normal");
    }

    private void updateAllDisplays() {
        updateSpeedDisplay();
        updateDurationDisplay();
        updateSpeedStatus();
    }

    private void updateSpeedDisplay() {
        String speedText = String.format("Speed: %.2fx", speedMultiplier);

        if (speedMultiplier < 0.5f) {
            speedText += " (Super Slow Motion)";
        } else if (speedMultiplier < 1.0f) {
            speedText += " (Slow Motion)";
        } else if (speedMultiplier > 5.0f) {
            speedText += " (Hyper Speed)";
        } else if (speedMultiplier > 1.0f) {
            speedText += " (Fast Forward)";
        } else {
            speedText += " (Normal)";
        }

        tvSpeedValue.setText(speedText);
    }

    private void updateDurationDisplay() {
        if (videoDurationMs > 0) {
            tvOriginalDuration.setText("Original: " + formatTime(videoDurationMs));

            int newDuration = (int) (videoDurationMs / speedMultiplier);
            tvNewDuration.setText("New Duration: " + formatTime(newDuration));

            // Show time difference
            int timeDiff = Math.abs(videoDurationMs - newDuration);
            String diffText = videoDurationMs > newDuration ?
                    "Shorter by " + formatTime(timeDiff) :
                    "Longer by " + formatTime(timeDiff);
            tvNewDuration.append(" (" + diffText + ")");
        }
    }

    private void updateSpeedStatus() {
        StringBuilder status = new StringBuilder();
        status.append(String.format("Speed: %.2fx", speedMultiplier));

        if (preserveAudioPitch) {
            status.append(" • Audio pitch preserved");
        } else {
            status.append(" • Audio affected");
        }

        if (smoothTransition) {
            status.append(" • Smooth transition");
        }

        tvSpeedStatus.setText(status.toString());
    }

    private String formatTime(int milliseconds) {
        if (milliseconds <= 0) return "00:00";
        int totalSeconds = milliseconds / 1000;
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    // 🔧 NEW: Real-time preview like FlipActivity
    @Override
    protected void applyRealTimePreview() {
        if (isProcessing || !isVideoReady) {
            showToast("Video not ready for preview");
            return;
        }

        // Check if any changes exist
        if (speedMultiplier == 1.0f) {
            showToast("Preview: No speed changes");
            return;
        }

        generateFFmpegPreview();
    }

    private void generateFFmpegPreview() {
        if (isProcessing) return;

        previewPath = generateOutputPath("speed_preview");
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

        // Build FFmpeg command for speed preview
        String videoFilter = String.format("setpts=%.3f*PTS", 1.0f / speedMultiplier);
        String audioFilter = preserveAudioPitch ?
                String.format("atempo=%.3f", speedMultiplier) :
                String.format("asetrate=%d", (int) (44100 * speedMultiplier));

        String ffmpegCmd = String.format("-y -i %s -vf %s -af %s -t 5 -preset ultrafast %s",
                finalInputPath, videoFilter, audioFilter, finalPreviewPath);

        Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating speed preview...");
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
                        Log.d(TAG, "✅ Preview generated successfully");
                        videoView.stopPlayback();
                        videoView.setVideoPath(finalPreviewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast(String.format("Preview: %.2fx speed applied", speedMultiplier));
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

    // 🔧 COMPLETELY REWRITTEN: Real FFmpeg processing like FlipActivity
    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        if (!validateSpeedValues()) return;

        // Check if no changes to apply
        if (speedMultiplier == 1.0f) {
            Log.d(TAG, "No speed changes selected, returning current video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying speed transformation...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("speed_adjusted");
                String tempInputPath = videoPath;

                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) throw new Exception("Failed to prepare video");
                }

                final String finalTempInputPath = tempInputPath;
                final String finalOutputPath = outputPath;

                // Build complex FFmpeg command for speed adjustment
                String videoFilter = String.format("setpts=%.3f*PTS", 1.0f / speedMultiplier);
                String audioFilter;

                if (preserveAudioPitch) {
                    // Use atempo filter to preserve pitch
                    if (speedMultiplier <= 0.5f) {
                        audioFilter = String.format("atempo=%.3f", Math.max(0.5f, speedMultiplier));
                    } else if (speedMultiplier >= 2.0f) {
                        audioFilter = String.format("atempo=%.3f", Math.min(2.0f, speedMultiplier));
                    } else {
                        audioFilter = String.format("atempo=%.3f", speedMultiplier);
                    }
                } else {
                    // Change sample rate (affects pitch)
                    audioFilter = String.format("asetrate=%d,aresample=44100", (int) (44100 * speedMultiplier));
                }

                String ffmpegCmd = String.format("-y -i %s -vf %s -af %s -preset fast %s",
                        finalTempInputPath, videoFilter, audioFilter, finalOutputPath);

                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);
                Log.d(TAG, String.format("Speed parameters: %.3fx speed, preserve audio: %b",
                        speedMultiplier, preserveAudioPitch));

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Speed applied successfully");
                                showToast("Speed applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply speed changes");
                            returnResult(videoPath);
                        }

                        // Cleanup temp files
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
                    Log.e(TAG, "Error during speed processing: " + e.getMessage(), e);
                    showToast("Error: " + e.getMessage());
                    returnResult(videoPath);
                });
            }
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
        btnBack.setEnabled(enabled);

        speedSeekBar.setEnabled(enabled);
        togglePreserveAudio.setEnabled(enabled);
        toggleSmooth.setEnabled(enabled);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }

        // Cleanup temp files
        if (previewPath != null) {
            try {
                new File(previewPath).delete();
            } catch (Exception e) {
                Log.w(TAG, "Could not delete preview file: " + previewPath);
            }
        }

        // Shutdown executor
        executor.shutdownNow();

        Log.d(TAG, "SpeedActivity destroyed and resources cleaned up");
    }
}
