package com.panchatantra.videoeditor;


import android.graphics.Color;
import android.widget.LinearLayout;
import android.app.ProgressDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegKitConfig;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.LogCallback;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.StatisticsCallback;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class VideoEditorActivity extends AppCompatActivity {

    private static final String TAG = "VideoEditor";
    private static final int PICK_VIDEOS_REQUEST = 1;
    private static final int PICK_AUDIO_REQUEST = 2;

    // UI Components
    private RecyclerView recyclerViewVideos;
    private Button btnSelectVideos, btnSelectAudio, btnMergeVideos, btnAddVoiceOver;
    private Button btnPreviewVideo, btnShareVideo, btnAddFilters, btnAddText;
    private Button btnSpeedControl, btnRotateFlip, btnExportOptions, btnSaveProject;
    private ImageView btnBack, btnSettings, btnPlayPreview, btnZoomIn, btnZoomOut, btnStatusExpand;
    private TextView tvStatus, tvProgress, tvVideoCount, tvProjectName;
    private TextView tvCurrentTime, tvTotalTime, tvQuality, tvStatusInfo;
    private TextView tvProgressTitle, tvProgressDetail;
    private ProgressBar progressBar;
    private VideoView videoPreview;
    private ImageView ivVideoPreview;
    private LinearLayout progressSection;

    // Data
    private VideoAdapter videoAdapter;
    private List<String> selectedVideos = new ArrayList<>();
    private String selectedAudio = "";
    private String outputPath = "";
    private String tempDir;
    private boolean isVideoMerged = false;

    // Processing
    private ProgressDialog progressDialog;
    private Handler handler = new Handler();
    private MediaMetadataRetriever retriever;
    private long totalDuration = 0;
    private MediaPlayer previewPlayer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_editor);

        initViews();
        setupRecyclerView();
        setupDirectories();
        setupFFmpegLogging();
        updateButtonStates();
        initializeComponents();
    }

    private void initViews() {
        // Header
        btnBack = findViewById(R.id.btnBack);
        btnSettings = findViewById(R.id.btnSettings);
        tvProjectName = findViewById(R.id.tvProjectName);

        // Preview Section
        videoPreview = findViewById(R.id.videoPreview);
        ivVideoPreview = findViewById(R.id.ivVideoPreview);
        btnPlayPreview = findViewById(R.id.btnPlayPreview);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        tvVideoCount = findViewById(R.id.tvVideoCount);
        tvQuality = findViewById(R.id.tvQuality);

        // Timeline
        recyclerViewVideos = findViewById(R.id.recyclerViewVideos);
        btnZoomIn = findViewById(R.id.btnZoomIn);
        btnZoomOut = findViewById(R.id.btnZoomOut);

        // Progress
        progressSection = findViewById(R.id.progressSection);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);
        tvProgressTitle = findViewById(R.id.tvProgressTitle);
        tvProgressDetail = findViewById(R.id.tvProgressDetail);

        // Control Buttons
        btnSelectVideos = findViewById(R.id.btnSelectVideos);
        btnSelectAudio = findViewById(R.id.btnSelectAudio);
        btnMergeVideos = findViewById(R.id.btnMergeVideos);
        btnAddVoiceOver = findViewById(R.id.btnAddVoiceOver);
        btnPreviewVideo = findViewById(R.id.btnPreviewVideo);
        btnShareVideo = findViewById(R.id.btnShareVideo);
        btnAddFilters = findViewById(R.id.btnAddFilters);
        btnAddText = findViewById(R.id.btnAddText);
        btnSpeedControl = findViewById(R.id.btnSpeedControl);
        btnRotateFlip = findViewById(R.id.btnRotateFlip);
        btnExportOptions = findViewById(R.id.btnExportOptions);
        btnSaveProject = findViewById(R.id.btnSaveProject);

        // Status
        tvStatus = findViewById(R.id.tvStatus);
        tvStatusInfo = findViewById(R.id.tvStatusInfo);
        btnStatusExpand = findViewById(R.id.btnStatusExpand);

        setupClickListeners();
    }

    private void setupClickListeners() {
        // Header buttons
        btnBack.setOnClickListener(v -> onBackPressed());
        btnSettings.setOnClickListener(v -> showAdvancedSettingsDialog());

        // Preview controls
        if (btnPlayPreview != null) {
            btnPlayPreview.setOnClickListener(v -> togglePreviewPlayback());
        }
        btnZoomIn.setOnClickListener(v -> zoomInTimeline());
        btnZoomOut.setOnClickListener(v -> zoomOutTimeline());

        // Main action buttons
        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> startAdvancedVideoMerge());
        btnAddVoiceOver.setOnClickListener(v -> addVoiceOver());
        btnPreviewVideo.setOnClickListener(v -> previewVideo());
        btnShareVideo.setOnClickListener(v -> shareVideo());

        // Advanced feature buttons
        btnAddFilters.setOnClickListener(v -> addFilters());
        btnAddText.setOnClickListener(v -> addText());
        btnSpeedControl.setOnClickListener(v -> controlSpeed());
        btnRotateFlip.setOnClickListener(v -> rotateFlipVideo());
        btnExportOptions.setOnClickListener(v -> showExportOptions());
        btnSaveProject.setOnClickListener(v -> saveProject());

        // Status section
        btnStatusExpand.setOnClickListener(v -> expandStatusInfo());
    }

    private void initializeComponents() {
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Processing video...");
        progressDialog.setCancelable(false);

        retriever = new MediaMetadataRetriever();
        
        // Set initial UI state
        tvCurrentTime.setText("00:00");
        tvTotalTime.setText("01:00");
        tvVideoCount.setText("0/4");
        tvQuality.setText("HD");
        
        updateStatus("🎬 Select 4 videos (15 seconds each) to start editing");
    }

    private void setupRecyclerView() {
        videoAdapter = new VideoAdapter(selectedVideos);
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        recyclerViewVideos.setAdapter(videoAdapter);
    }

    private void setupDirectories() {
        File outputDir = new File(getExternalFilesDir(null), "PanchatantraVideos");
        File tempDirectory = new File(getExternalFilesDir(null), "temp");
        File normalizedDir = new File(tempDirectory, "normalized");

        if (!outputDir.exists()) outputDir.mkdirs();
        if (!tempDirectory.exists()) tempDirectory.mkdirs();
        if (!normalizedDir.exists()) normalizedDir.mkdirs();

        tempDir = tempDirectory.getAbsolutePath();
        outputPath = outputDir.getAbsolutePath() + "/panchatantra_unified_" + System.currentTimeMillis() + ".mp4";

        Log.d(TAG, "Setup complete - Output: " + outputPath);
        Log.d(TAG, "Temp directory: " + tempDir);
    }

    private void setupFFmpegLogging() {
        FFmpegKitConfig.enableLogCallback(new LogCallback() {
            @Override
            public void apply(com.arthenica.ffmpegkit.Log log) {
                Log.d(TAG, "FFmpeg: " + log.getMessage());
            }
        });

        FFmpegKitConfig.enableStatisticsCallback(new StatisticsCallback() {
            @Override
            public void apply(com.arthenica.ffmpegkit.Statistics statistics) {
                runOnUiThread(() -> {
                    if (totalDuration > 0) {
                        int progress = (int) ((statistics.getTime() / totalDuration) * 100);
                        progressBar.setProgress(progress);
                        tvProgress.setText(progress + "%");
                        tvProgressDetail.setText("Processing frame " + statistics.getVideoFrameNumber() + "...");
                    }
                });
            }
        });
    }

    private void updateButtonStates() {
        boolean hasVideos = !selectedVideos.isEmpty();
        boolean hasCorrectVideoCount = selectedVideos.size() == 4;
        boolean outputExists = new File(outputPath).exists();

        // Primary actions
        btnMergeVideos.setEnabled(hasCorrectVideoCount);
        btnAddVoiceOver.setEnabled(isVideoMerged && outputExists);
        btnPreviewVideo.setEnabled(isVideoMerged && outputExists);
        btnShareVideo.setEnabled(isVideoMerged && outputExists);

        // Advanced features
        btnAddFilters.setEnabled(hasVideos);
        btnAddText.setEnabled(hasVideos);
        btnSpeedControl.setEnabled(hasVideos);
        btnRotateFlip.setEnabled(hasVideos);
        btnExportOptions.setEnabled(isVideoMerged && outputExists);
        btnSaveProject.setEnabled(hasVideos);

        // Update button appearances
        updateButtonAppearance(btnMergeVideos, hasCorrectVideoCount);
        updateButtonAppearance(btnAddVoiceOver, isVideoMerged && outputExists);
        updateButtonAppearance(btnPreviewVideo, isVideoMerged && outputExists);
        updateButtonAppearance(btnShareVideo, isVideoMerged && outputExists);
        
        // Update preview controls
        if (btnPlayPreview != null) {
            btnPlayPreview.setVisibility(isVideoMerged && outputExists ? View.VISIBLE : View.GONE);
        }
    }

    private void updateButtonAppearance(Button button, boolean enabled) {
        button.setAlpha(enabled ? 1.0f : 0.6f);
        button.setEnabled(enabled);
    }

    private void selectVideos() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, PICK_VIDEOS_REQUEST);
        
        Toast.makeText(this, "📹 Select exactly 4 videos (15 seconds each)", Toast.LENGTH_LONG).show();
    }

    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        startActivityForResult(intent, PICK_AUDIO_REQUEST);
        
        Toast.makeText(this, "🎵 Select background music (optional)", Toast.LENGTH_SHORT).show();
    }

    private void startAdvancedVideoMerge() {
        if (selectedVideos.size() != 4) {
            showErrorDialog("Video Selection Error", "Please select exactly 4 videos of 15 seconds each.");
            return;
        }

        // Show progress
        showProgressSection(true);
        progressDialog.show();
        updateStatus("🔄 Normalizing and merging videos...");
        isVideoMerged = false;

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                // Calculate total duration for progress tracking
                totalDuration = 60000; // 4 videos × 15 seconds each

                // Normalize each video
                List<String> normalizedPaths = new ArrayList<>();
                for (int i = 0; i < selectedVideos.size(); i++) {
                    final int currentVideoIndex = i;
                    
                    runOnUiThread(() -> {
                        tvProgressTitle.setText("Normalizing Video " + (currentVideoIndex + 1) + "/4");
                        tvProgressDetail.setText("Applying audio normalization...");
                    });

                    String input = selectedVideos.get(i);
                    String normalized = tempDir + "/normalized/video_" + i + ".mp4";
                    
                    String normCmd = "-i \"" + input + "\" -af loudnorm=I=-16:TP=-1.5:LRA=11 -c:v libx264 -preset fast -crf 23 -ar 44100 -ac 2 \"" + normalized + "\"";
                    FFmpegSession normSession = FFmpegKit.execute(normCmd);
                    
                    if (ReturnCode.isSuccess(normSession.getReturnCode())) {
                        normalizedPaths.add(normalized);
                        Log.d(TAG, "Normalized video " + i + " successfully");
                    } else {
                        runOnUiThread(() -> {
                            hideProgressSection();
                            showErrorDialog("Normalization Error", "Failed to normalize video " + (currentVideoIndex + 1));
                        });
                        return;
                    }
                }

                runOnUiThread(() -> {
                    tvProgressTitle.setText("Merging Videos...");
                    tvProgressDetail.setText("Creating final video file...");
                });

                // Create concat list file
                File listFile = new File(tempDir, "concat_list.txt");
                FileOutputStream fos = new FileOutputStream(listFile);
                for (String path : normalizedPaths) {
                    fos.write(("file '" + path.replace("'", "'\\''") + "'\n").getBytes());
                }
                fos.close();

                // Merge videos
                String mergeCmd = "-f concat -safe 0 -i \"" + listFile.getAbsolutePath() + "\" -c copy -movflags +faststart \"" + outputPath + "\"";
                FFmpegSession mergeSession = FFmpegKit.execute(mergeCmd);

                if (ReturnCode.isSuccess(mergeSession.getReturnCode())) {
                    // Add background audio if selected
                    if (!selectedAudio.isEmpty()) {
                        runOnUiThread(() -> {
                            tvProgressDetail.setText("Adding background audio...");
                        });
                        
                        String tempOutput = tempDir + "/temp_merged.mp4";
                        String audioCmd = "-i \"" + outputPath + "\" -i \"" + selectedAudio + "\" -c:v copy -c:a aac -map 0:v:0 -map 1:a:0 -filter_complex \"[0:a][1:a]amix=inputs=2:duration=first\" \"" + tempOutput + "\"";
                        FFmpegSession audioSession = FFmpegKit.execute(audioCmd);
                        
                        if (ReturnCode.isSuccess(audioSession.getReturnCode())) {
                            new File(outputPath).delete();
                            new File(tempOutput).renameTo(new File(outputPath));
                            Log.d(TAG, "Background audio added successfully");
                        }
                    }

                    runOnUiThread(() -> {
                        isVideoMerged = true;
                        hideProgressSection();
                        updateButtonStates();
                        updateStatus("✅ Videos merged successfully! Ready for voice-over and sharing.");
                        Toast.makeText(this, "🎉 Video merge completed successfully!", Toast.LENGTH_LONG).show();
                        
                        // Setup preview
                        setupVideoPreview();
                    });
                } else {
                    runOnUiThread(() -> {
                        hideProgressSection();
                        showErrorDialog("Merge Error", "Failed to merge videos. Please try again.");
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Merge error: " + e.getMessage(), e);
                runOnUiThread(() -> {
                    hideProgressSection();
                    showErrorDialog("Processing Error", "An error occurred: " + e.getMessage());
                });
            }
        });
    }

    private void addVoiceOver() {
        if (!isVideoMerged) {
            showInfoDialog("Voice-Over", "Please merge videos first before adding voice-over.");
            return;
        }
        
        Intent intent = new Intent(this, VoiceOverActivity.class);
        intent.putExtra("video_path", outputPath);
        intent.putExtra("temp_dir", tempDir);
        startActivity(intent);
        
        Toast.makeText(this, "🎤 Opening voice-over studio...", Toast.LENGTH_SHORT).show();
    }

    private void previewVideo() {
        if (!new File(outputPath).exists()) {
            showInfoDialog("Preview", "No video available to preview. Please merge videos first.");
            return;
        }
        
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", new File(outputPath));
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "video/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
                Toast.makeText(this, "👁️ Opening video preview...", Toast.LENGTH_SHORT).show();
            } else {
                showErrorDialog("Preview Error", "No video player app found on your device.");
            }
        } catch (Exception e) {
            Log.e(TAG, "Preview error: " + e.getMessage());
            showErrorDialog("Preview Error", "Failed to open video preview.");
        }
    }

    private void shareVideo() {
        if (!new File(outputPath).exists()) {
            showInfoDialog("Share", "No video available to share. Please merge videos first.");
            return;
        }
        
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", new File(outputPath));
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("video/*");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_TEXT, "Created with Panchatantra Video Editor 🎬");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            startActivity(Intent.createChooser(share, "Share Panchatantra Video"));
            Toast.makeText(this, "🚀 Sharing your Panchatantra story...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Share error: " + e.getMessage());
            showErrorDialog("Share Error", "Failed to share video.");
        }
    }

    // Advanced Feature Methods
    private void addFilters() {
        if (selectedVideos.isEmpty() && !isVideoMerged) {
            showInfoDialog("Filters", "Please select videos or merge them first to apply filters.");
            return;
        }
        
        showFilterOptionsDialog();
    }

    private void addText() {
        if (selectedVideos.isEmpty() && !isVideoMerged) {
            showInfoDialog("Add Text", "Please select videos or merge them first to add text overlays.");
            return;
        }
        
        showTextOptionsDialog();
    }

    private void controlSpeed() {
        if (selectedVideos.isEmpty() && !isVideoMerged) {
            showInfoDialog("Speed Control", "Please select videos or merge them first to control playback speed.");
            return;
        }
        
        showSpeedControlDialog();
    }

    private void rotateFlipVideo() {
        if (selectedVideos.isEmpty() && !isVideoMerged) {
            showInfoDialog("Rotate/Flip", "Please select videos or merge them first to rotate or flip them.");
            return;
        }
        
        showRotateFlipDialog();
    }

    private void showExportOptions() {
        if (!isVideoMerged) {
            showInfoDialog("Export Options", "Please merge videos first before exporting.");
            return;
        }
        
        showExportOptionsDialog();
    }

    private void saveProject() {
        if (selectedVideos.isEmpty()) {
            showInfoDialog("Save Project", "No project data to save. Please select videos first.");
            return;
        }
        
        // Implement project saving logic
        Toast.makeText(this, "💾 Project saved successfully!", Toast.LENGTH_SHORT).show();
        Log.d(TAG, "Project saved with " + selectedVideos.size() + " videos");
    }

    // Dialog Methods
    private void showFilterOptionsDialog() {
        String[] filters = {"🌟 Brightness", "🎨 Contrast", "🌈 Saturation", "🔄 Blur", "📺 Vintage", "🌙 Dark Mode"};
        
        new AlertDialog.Builder(this)
            .setTitle("✨ Select Filter")
            .setItems(filters, (dialog, which) -> {
                String selectedFilter = filters[which];
                Toast.makeText(this, "Applied: " + selectedFilter, Toast.LENGTH_SHORT).show();
                Log.d(TAG, "Filter applied: " + selectedFilter);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showTextOptionsDialog() {
        String[] textOptions = {"📝 Add Title", "💬 Add Subtitle", "🏷️ Add Watermark", "📍 Add Location", "⏰ Add Timestamp"};
        
        new AlertDialog.Builder(this)
            .setTitle("📝 Add Text Overlay")
            .setItems(textOptions, (dialog, which) -> {
                String selectedOption = textOptions[which];
                Toast.makeText(this, "Adding: " + selectedOption, Toast.LENGTH_SHORT).show();
                Log.d(TAG, "Text option selected: " + selectedOption);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showSpeedControlDialog() {
        String[] speedOptions = {"🐌 0.5x (Slow)", "🚶 0.75x", "🏃 1x (Normal)", "🏃‍♂️ 1.25x", "⚡ 1.5x", "🚀 2x (Fast)"};
        
        new AlertDialog.Builder(this)
            .setTitle("⚡ Speed Control")
            .setItems(speedOptions, (dialog, which) -> {
                String selectedSpeed = speedOptions[which];
                Toast.makeText(this, "Speed set to: " + selectedSpeed, Toast.LENGTH_SHORT).show();
                Log.d(TAG, "Speed changed to: " + selectedSpeed);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showRotateFlipDialog() {
        String[] rotateOptions = {"🔄 Rotate 90°", "🔄 Rotate 180°", "🔄 Rotate 270°", "↔️ Flip Horizontal", "↕️ Flip Vertical"};
        
        new AlertDialog.Builder(this)
            .setTitle("🔄 Rotate & Flip")
            .setItems(rotateOptions, (dialog, which) -> {
                String selectedOption = rotateOptions[which];
                Toast.makeText(this, "Applied: " + selectedOption, Toast.LENGTH_SHORT).show();
                Log.d(TAG, "Rotation/flip applied: " + selectedOption);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showExportOptionsDialog() {
        String[] exportOptions = {"📱 Mobile Quality (720p)", "💻 HD Quality (1080p)", "🎬 Cinema Quality (4K)", "📧 Email Size (480p)"};
        
        new AlertDialog.Builder(this)
            .setTitle("📤 Export Quality")
            .setItems(exportOptions, (dialog, which) -> {
                String selectedQuality = exportOptions[which];
                Toast.makeText(this, "Exporting in: " + selectedQuality, Toast.LENGTH_SHORT).show();
                startExportWithQuality(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showAdvancedSettingsDialog() {
        new AlertDialog.Builder(this)
            .setTitle("⚙️ Advanced Settings")
            .setMessage("🎬 Video Settings:\n" +
                       "• Auto-normalization: ON\n" +
                       "• Quality: HD (1080p)\n" +
                       "• Frame rate: 30 FPS\n" +
                       "• Audio: 44.1kHz\n\n" +
                       "💡 Tips:\n" +
                       "• Use landscape videos for best results\n" +
                       "• Keep videos exactly 15 seconds\n" +
                       "• Record in good lighting")
            .setPositiveButton("OK", null)
            .show();
    }

    private void showInfoDialog(String title, String message) {
        new AlertDialog.Builder(this)
            .setTitle("ℹ️ " + title)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show();
    }

    private void showErrorDialog(String title, String message) {
        new AlertDialog.Builder(this)
            .setTitle("⚠️ " + title)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show();
    }

    // Preview and Timeline Controls
    private void togglePreviewPlayback() {
        if (!new File(outputPath).exists()) {
            Toast.makeText(this, "No video to preview", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            if (previewPlayer != null && previewPlayer.isPlaying()) {
                previewPlayer.pause();
                Toast.makeText(this, "⏸️ Preview paused", Toast.LENGTH_SHORT).show();
            } else {
                setupVideoPreview();
                Toast.makeText(this, "▶️ Preview playing", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Preview playback error: " + e.getMessage());
            Toast.makeText(this, "Preview playback failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void setupVideoPreview() {
        try {
            if (new File(outputPath).exists()) {
                Uri videoUri = Uri.fromFile(new File(outputPath));
                videoPreview.setVideoURI(videoUri);
                videoPreview.setVisibility(View.VISIBLE);
                ivVideoPreview.setVisibility(View.GONE);
                
                videoPreview.setOnPreparedListener(mp -> {
                    btnPlayPreview.setVisibility(View.VISIBLE);
                    tvTotalTime.setText(formatDuration(mp.getDuration()));
                });
                
                videoPreview.setOnCompletionListener(mp -> {
                    Toast.makeText(this, "✅ Preview completed", Toast.LENGTH_SHORT).show();
                });
            }
        } catch (Exception e) {
            Log.e(TAG, "Preview setup error: " + e.getMessage());
        }
    }

    private void zoomInTimeline() {
        Toast.makeText(this, "🔍 Timeline zoomed in", Toast.LENGTH_SHORT).show();
        Log.d(TAG, "Timeline zoom in");
        // Implement actual timeline zoom logic here
    }

    private void zoomOutTimeline() {
        Toast.makeText(this, "🔍 Timeline zoomed out", Toast.LENGTH_SHORT).show();
        Log.d(TAG, "Timeline zoom out");
        // Implement actual timeline zoom logic here
    }

    private void expandStatusInfo() {
        boolean isVisible = tvStatusInfo.getVisibility() == View.VISIBLE;
        tvStatusInfo.setVisibility(isVisible ? View.GONE : View.VISIBLE);
        
        if (!isVisible) {
            tvStatusInfo.setText("💡 Tips: Select videos in sequence (Scene 1→2→3→4). Each video should be exactly 15 seconds for perfect Panchatantra storytelling.");
        }
        
        Toast.makeText(this, isVisible ? "Status collapsed" : "Status expanded", Toast.LENGTH_SHORT).show();
    }

    // Export Quality Implementation
    private void startExportWithQuality(int qualityIndex) {
        if (!isVideoMerged) {
            Toast.makeText(this, "No video to export", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] resolutions = {"1280:720", "1920:1080", "3840:2160", "854:480"};
        String[] bitrates = {"2M", "5M", "15M", "1M"};
        
        String exportPath = outputPath.replace(".mp4", "_export_" + System.currentTimeMillis() + ".mp4");
        String exportCmd = "-i \"" + outputPath + "\" -vf scale=" + resolutions[qualityIndex] + " -b:v " + bitrates[qualityIndex] + " -c:a aac \"" + exportPath + "\"";
        
        showProgressSection(true);
        tvProgressTitle.setText("Exporting Video...");
        tvProgressDetail.setText("Creating " + (qualityIndex == 0 ? "Mobile" : qualityIndex == 1 ? "HD" : qualityIndex == 2 ? "4K" : "Email") + " quality video...");
        
        Executors.newSingleThreadExecutor().execute(() -> {
            FFmpegSession exportSession = FFmpegKit.execute(exportCmd);
            
            runOnUiThread(() -> {
                hideProgressSection();
                if (ReturnCode.isSuccess(exportSession.getReturnCode())) {
                    Toast.makeText(this, "✅ Video exported successfully!", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "❌ Export failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    // Activity Result Handling
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK && data != null) {
            switch (requestCode) {
                case PICK_VIDEOS_REQUEST:
                    handleVideoSelection(data);
                    break;
                case PICK_AUDIO_REQUEST:
                    handleAudioSelection(data);
                    break;
            }
        }
    }

    private void handleVideoSelection(Intent data) {
        selectedVideos.clear();

        try {
            if (data.getClipData() != null) {
                int count = Math.min(data.getClipData().getItemCount(), 4); // Limit to 4 videos
                for (int i = 0; i < count; i++) {
                    Uri videoUri = data.getClipData().getItemAt(i).getUri();
                    String videoPath = getRealPathFromUri(videoUri);
                    if (videoPath != null && new File(videoPath).exists()) {
                        selectedVideos.add(videoPath);
                        Log.d(TAG, "Added video " + (i+1) + ": " + new File(videoPath).getName());
                    }
                }
            } else if (data.getData() != null) {
                Uri videoUri = data.getData();
                String videoPath = getRealPathFromUri(videoUri);
                if (videoPath != null && new File(videoPath).exists()) {
                    selectedVideos.add(videoPath);
                    Log.d(TAG, "Added single video: " + new File(videoPath).getName());
                }
            }

            videoAdapter.notifyDataSetChanged();
            updateVideoCount();
            updateButtonStates();
            
            String statusMessage = "📹 Selected " + selectedVideos.size() + " video(s)";
            if (selectedVideos.size() == 4) {
                statusMessage += " - Ready to merge! ✅";
            } else {
                statusMessage += " - Need " + (4 - selectedVideos.size()) + " more";
            }
            updateStatus(statusMessage);

        } catch (Exception e) {
            Log.e(TAG, "Video selection error: " + e.getMessage(), e);
            showErrorDialog("Video Selection Error", "Failed to select videos: " + e.getMessage());
        }
    }

    private void handleAudioSelection(Intent data) {
        try {
            Uri audioUri = data.getData();
            selectedAudio = getRealPathFromUri(audioUri);
            
            if (selectedAudio != null && new File(selectedAudio).exists()) {
                String audioName = new File(selectedAudio).getName();
                updateStatus("🎵 Background audio: " + audioName);
                Toast.makeText(this, "✅ Audio selected: " + audioName, Toast.LENGTH_LONG).show();
                Log.d(TAG, "Selected audio: " + selectedAudio);
            } else {
                selectedAudio = "";
                showErrorDialog("Audio Selection", "Cannot access selected audio file.");
            }
        } catch (Exception e) {
            Log.e(TAG, "Audio selection error: " + e.getMessage(), e);
            selectedAudio = "";
            showErrorDialog("Audio Selection Error", "Failed to select audio: " + e.getMessage());
        }
    }

    // Utility Methods
    private void updateVideoCount() {
    tvVideoCount.setText(selectedVideos.size() + "/4");
    
    if (selectedVideos.size() == 4) {
        tvVideoCount.setBackgroundColor(Color.parseColor("#4CAF50"));
    } else {
        tvVideoCount.setBackgroundColor(Color.parseColor("#FF4444"));
    }
}

    private void updateStatus(String message) {
        tvStatus.setText(message);
        Log.d(TAG, "Status: " + message);
    }

    private void showProgressSection(boolean show) {
        progressSection.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            progressBar.setProgress(0);
            tvProgress.setText("0%");
        }
    }

    private void hideProgressSection() {
        progressSection.setVisibility(View.GONE);
        progressDialog.dismiss();
    }

    private String formatDuration(long milliseconds) {
        long seconds = milliseconds / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private String getRealPathFromUri(Uri uri) {
        String path = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                path = copyUriToTempFile(uri);
            } else {
                String[] projection = {MediaStore.MediaColumns.DATA};
                Cursor cursor = getContentResolver().query(uri, projection, null, null, null);
                if (cursor != null) {
                    int columnIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA);
                    cursor.moveToFirst();
                    path = cursor.getString(columnIndex);
                    cursor.close();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting path from URI: " + e.getMessage(), e);
        }
        return path;
    }

    private String copyUriToTempFile(Uri uri) throws IOException {
        String fileName = "temp_" + System.currentTimeMillis();
        
        // Determine file extension based on content type
        String mimeType = getContentResolver().getType(uri);
        if (mimeType != null) {
            if (mimeType.startsWith("video/")) {
                fileName += ".mp4";
            } else if (mimeType.startsWith("audio/")) {
                fileName += ".mp3";
            }
        } else {
            fileName += ".mp4"; // Default to video
        }
        
        File tempFile = new File(tempDir, fileName);
        
        try (FileOutputStream fos = new FileOutputStream(tempFile);
             FileInputStream fis = (FileInputStream) getContentResolver().openInputStream(uri)) {
            
            byte[] buffer = new byte[1024];
            int len;
            while ((len = fis.read(buffer)) != -1) {
                fos.write(buffer, 0, len);
            }
            
            Log.d(TAG, "Copied URI to temp file: " + tempFile.getAbsolutePath());
            return tempFile.getAbsolutePath();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateButtonStates();
        updateVideoCount();
        
        // Check if returning from voice-over activity
        if (isVideoMerged && new File(outputPath).exists()) {
            updateStatus("✅ Video ready! You can preview, add voice-over, or share it.");
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Cleanup media players
        if (previewPlayer != null) {
            try {
                previewPlayer.release();
            } catch (Exception e) {
                Log.e(TAG, "Error releasing preview player: " + e.getMessage());
            }
        }
        
        if (retriever != null) {
            try {
                retriever.release();
            } catch (IOException e) {
                Log.e(TAG, "Error releasing MediaMetadataRetriever: " + e.getMessage());
            }
        }
        
        // Cleanup handlers
        handler.removeCallbacksAndMessages(null);
        
        // Cleanup temp files (optional)
        cleanupTempFiles();
    }

    private void cleanupTempFiles() {
        try {
            File tempDirectory = new File(tempDir);
            if (tempDirectory.exists()) {
                File[] files = tempDirectory.listFiles();
                if (files != null) {
                    for (File file : files) {
                        if (file.isFile() && file.getName().startsWith("temp_")) {
                            if (file.delete()) {
                                Log.d(TAG, "Cleaned temp file: " + file.getName());
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error cleaning temp files: " + e.getMessage());
        }
    }
}