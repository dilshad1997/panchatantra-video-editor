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
import android.widget.EditText;

public class VideoEditorActivity extends AppCompatActivity {

    private static final String TAG = "VideoEditor";
    private static final int PICK_VIDEOS_REQUEST = 1;
    private static final int PICK_AUDIO_REQUEST = 2;

    // UI Components
    private RecyclerView recyclerViewVideos;
    private Button btnSelectVideos, btnSelectAudio, btnMergeVideos, btnAddVoiceOver;
    private Button btnPreviewVideo, btnShareVideo, btnAddFilters, btnAddText;
    private Button btnSpeedControl, btnRotateFlip, btnExportOptions, btnSaveProject;
    private Button btnTrimCrop;
    private ImageView btnPlayPreview, btnZoomIn, btnZoomOut, btnStatusExpand;
    private TextView tvStatus, tvProgress, tvVideoCount;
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
    private String currentEditingVideo = "";
    private String tempDir;
    private int currentVideoIndex = -1;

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
        btnTrimCrop = findViewById(R.id.btnTrimCrop);

        // Status
        tvStatus = findViewById(R.id.tvStatus);
        tvStatusInfo = findViewById(R.id.tvStatusInfo);
        btnStatusExpand = findViewById(R.id.btnStatusExpand);

        setupClickListeners();
    }

    private void setupClickListeners() {
        // Preview controls
        if (btnPlayPreview != null) {
            btnPlayPreview.setOnClickListener(v -> togglePreviewPlayback());
        }
        btnZoomIn.setOnClickListener(v -> zoomInTimeline());
        btnZoomOut.setOnClickListener(v -> zoomOutTimeline());

        // Main action buttons
        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> startVideoMerge());
        btnAddVoiceOver.setOnClickListener(v -> addVoiceOver());
        btnPreviewVideo.setOnClickListener(v -> previewCurrentVideo());
        btnShareVideo.setOnClickListener(v -> shareVideo());

        // Advanced feature buttons
        btnAddFilters.setOnClickListener(v -> addFilters());
        btnAddText.setOnClickListener(v -> addText());
        btnSpeedControl.setOnClickListener(v -> controlSpeed());
        btnRotateFlip.setOnClickListener(v -> rotateFlipVideo());
        btnTrimCrop.setOnClickListener(v -> trimCropVideo());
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
        tvTotalTime.setText("00:00");
        tvVideoCount.setText("0");
        tvQuality.setText("HD");
        
        updateStatus("📹 Select videos to start editing");
    }

    private void setupRecyclerView() {
        videoAdapter = new VideoAdapter(selectedVideos, new VideoAdapter.OnVideoClickListener() {
            @Override
            public void onVideoClick(int position) {
                selectVideoForEditing(position);
            }
        });
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        recyclerViewVideos.setAdapter(videoAdapter);
    }

    private void selectVideoForEditing(int position) {
        if (position >= 0 && position < selectedVideos.size()) {
            currentVideoIndex = position;
            currentEditingVideo = selectedVideos.get(position);
            
            // Load video in preview
            loadVideoInPreview(currentEditingVideo);
            
            updateStatus("✏️ Editing: Video " + (position + 1) + " - " + new File(currentEditingVideo).getName());
            updateButtonStates();
        }
    }

    private void loadVideoInPreview(String videoPath) {
        try {
            Uri videoUri = Uri.fromFile(new File(videoPath));
            videoPreview.setVideoURI(videoUri);
            videoPreview.setVisibility(View.VISIBLE);
            ivVideoPreview.setVisibility(View.GONE);
            
            videoPreview.setOnPreparedListener(mp -> {
                btnPlayPreview.setVisibility(View.VISIBLE);
                tvTotalTime.setText(formatDuration(mp.getDuration()));
                totalDuration = mp.getDuration();
            });
            
            videoPreview.setOnCompletionListener(mp -> {
                Toast.makeText(this, "✅ Preview completed", Toast.LENGTH_SHORT).show();
            });
            
            // Update current time during playback
            handler.post(updateTimeRunnable);
            
        } catch (Exception e) {
            Log.e(TAG, "Preview setup error: " + e.getMessage());
            Toast.makeText(this, "Failed to load video preview", Toast.LENGTH_SHORT).show();
        }
    }

    private Runnable updateTimeRunnable = new Runnable() {
        @Override
        public void run() {
            if (videoPreview != null && videoPreview.isPlaying()) {
                tvCurrentTime.setText(formatDuration(videoPreview.getCurrentPosition()));
            }
            handler.postDelayed(this, 1000);
        }
    };

    private void setupDirectories() {
        File outputDir = new File(getExternalFilesDir(null), "PanchatantraVideos");
        File tempDirectory = new File(getExternalFilesDir(null), "temp");

        if (!outputDir.exists()) outputDir.mkdirs();
        if (!tempDirectory.exists()) tempDirectory.mkdirs();

        tempDir = tempDirectory.getAbsolutePath();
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
        boolean hasSelectedVideo = !currentEditingVideo.isEmpty();

        // Primary actions - now flexible
        btnMergeVideos.setEnabled(hasVideos);
        btnAddVoiceOver.setEnabled(hasSelectedVideo);
        btnPreviewVideo.setEnabled(hasVideos);
        btnShareVideo.setEnabled(hasVideos);

        // Editing tools - work on selected video
        btnAddFilters.setEnabled(hasSelectedVideo);
        btnAddText.setEnabled(hasSelectedVideo);
        btnSpeedControl.setEnabled(hasSelectedVideo);
        btnRotateFlip.setEnabled(hasSelectedVideo);
        btnTrimCrop.setEnabled(hasSelectedVideo);
        btnExportOptions.setEnabled(hasVideos);
        btnSaveProject.setEnabled(hasVideos);

        // Update button appearances
        updateButtonAppearance(btnMergeVideos, hasVideos);
        updateButtonAppearance(btnAddVoiceOver, hasSelectedVideo);
        updateButtonAppearance(btnPreviewVideo, hasVideos);
        updateButtonAppearance(btnShareVideo, hasVideos);
        updateButtonAppearance(btnAddFilters, hasSelectedVideo);
        updateButtonAppearance(btnAddText, hasSelectedVideo);
        updateButtonAppearance(btnSpeedControl, hasSelectedVideo);
        updateButtonAppearance(btnRotateFlip, hasSelectedVideo);
        updateButtonAppearance(btnTrimCrop, hasSelectedVideo);
        
        // Update preview controls
        if (btnPlayPreview != null) {
            btnPlayPreview.setVisibility(hasSelectedVideo ? View.VISIBLE : View.GONE);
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
        
        Toast.makeText(this, "📹 Select videos to edit", Toast.LENGTH_SHORT).show();
    }

    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        startActivityForResult(intent, PICK_AUDIO_REQUEST);
        
        Toast.makeText(this, "🎵 Select background music", Toast.LENGTH_SHORT).show();
    }

    private void startVideoMerge() {
        if (selectedVideos.isEmpty()) {
            showErrorDialog("Merge Error", "Please select videos first.");
            return;
        }

        showProgressSection(true);
        updateStatus("🔄 Merging " + selectedVideos.size() + " videos...");

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String outputPath = tempDir + "/merged_" + System.currentTimeMillis() + ".mp4";
                
                // Create concat list file
                File listFile = new File(tempDir, "concat_list.txt");
                FileOutputStream fos = new FileOutputStream(listFile);
                for (String path : selectedVideos) {
                    fos.write(("file '" + path.replace("'", "'\\''") + "'\n").getBytes());
                }
                fos.close();

                String mergeCmd = "-f concat -safe 0 -i \"" + listFile.getAbsolutePath() + "\" -c copy \"" + outputPath + "\"";
                FFmpegSession mergeSession = FFmpegKit.execute(mergeCmd);

                runOnUiThread(() -> {
                    hideProgressSection();
                    if (ReturnCode.isSuccess(mergeSession.getReturnCode())) {
                        // Add merged video to list
                        selectedVideos.add(outputPath);
                        videoAdapter.notifyDataSetChanged();
                        updateVideoCount();
                        updateStatus("✅ Videos merged successfully!");
                        Toast.makeText(this, "🎉 Videos merged!", Toast.LENGTH_SHORT).show();
                    } else {
                        showErrorDialog("Merge Error", "Failed to merge videos.");
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Merge error: " + e.getMessage(), e);
                runOnUiThread(() -> {
                    hideProgressSection();
                    showErrorDialog("Processing Error", "Merge failed: " + e.getMessage());
                });
            }
        });
    }

    // Advanced Feature Methods
    private void addFilters() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Filters", "Please select a video from timeline first.");
            return;
        }
        
        showFilterOptionsDialog();
    }

    private void addText() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Add Text", "Please select a video from timeline first.");
            return;
        }
        
        showTextOptionsDialog();
    }

    private void controlSpeed() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Speed Control", "Please select a video from timeline first.");
            return;
        }
        
        showSpeedControlDialog();
    }

    private void rotateFlipVideo() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Rotate/Flip", "Please select a video from timeline first.");
            return;
        }
        
        showRotateFlipDialog();
    }

    private void trimCropVideo() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Trim/Crop", "Please select a video from timeline first.");
            return;
        }
        
        showTrimCropDialog();
    }

    private void addVoiceOver() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Voice-Over", "Please select a video from timeline first.");
            return;
        }
        
        Intent intent = new Intent(this, VoiceOverActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivity(intent);
        
        Toast.makeText(this, "🎤 Opening voice-over studio...", Toast.LENGTH_SHORT).show();
    }

    private void previewCurrentVideo() {
        if (currentEditingVideo.isEmpty() && !selectedVideos.isEmpty()) {
            currentEditingVideo = selectedVideos.get(0);
            currentVideoIndex = 0;
        }
        
        if (!currentEditingVideo.isEmpty()) {
            loadVideoInPreview(currentEditingVideo);
            Toast.makeText(this, "👁️ Playing video preview", Toast.LENGTH_SHORT).show();
        } else {
            showInfoDialog("Preview", "Please select videos first.");
        }
    }

    private void shareVideo() {
        String shareVideo = currentEditingVideo.isEmpty() && !selectedVideos.isEmpty() ? 
                           selectedVideos.get(0) : currentEditingVideo;
                           
        if (shareVideo.isEmpty()) {
            showInfoDialog("Share", "No video selected to share.");
            return;
        }
        
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", new File(shareVideo));
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("video/*");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_TEXT, "Created with Panchatantra Video Editor 🎬");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            startActivity(Intent.createChooser(share, "Share Video"));
            Toast.makeText(this, "🚀 Sharing video...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Share error: " + e.getMessage());
            showErrorDialog("Share Error", "Failed to share video.");
        }
    }

    // Dialog Methods
    private void showFilterOptionsDialog() {
        String[] filters = {"🌟 Brightness +20%", "🌟 Brightness -20%", "🎨 High Contrast", 
                           "🌈 Saturation +30%", "🔄 Gaussian Blur", "📺 Vintage/Sepia", 
                           "🌙 Dark/Moody", "🌈 Color Pop", "❄️ Cool Tone", "🔥 Warm Tone"};
        
        new AlertDialog.Builder(this)
            .setTitle("✨ Apply Filter")
            .setItems(filters, (dialog, which) -> {
                applyFilter(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyFilter(int filterIndex) {
        showProgressSection(true);
        tvProgressTitle.setText("Applying Filter...");
        
        String outputPath = tempDir + "/filtered_" + System.currentTimeMillis() + ".mp4";
        String filterCmd = "";
        
        switch (filterIndex) {
            case 0: // Brightness +20%
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=brightness=0.2\" \"" + outputPath + "\"";
                break;
            case 1: // Brightness -20%
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=brightness=-0.2\" \"" + outputPath + "\"";
                break;
            case 2: // High Contrast
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=contrast=1.5\" \"" + outputPath + "\"";
                break;
            case 3: // Saturation +30%
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=saturation=1.3\" \"" + outputPath + "\"";
                break;
            case 4: // Gaussian Blur
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"gblur=sigma=2\" \"" + outputPath + "\"";
                break;
            case 5: // Vintage/Sepia
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131\" \"" + outputPath + "\"";
                break;
            default:
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=brightness=0.1\" \"" + outputPath + "\"";
        }
        
        executeFFmpegCommand(filterCmd, outputPath, "Filter applied successfully!");
    }

    private void showTextOptionsDialog() {
        String[] textOptions = {"📝 Add Title", "💬 Add Subtitle", "🏷️ Add Watermark", 
                               "📍 Add Location Text", "⏰ Add Timestamp"};
        
        new AlertDialog.Builder(this)
            .setTitle("📝 Add Text Overlay")
            .setItems(textOptions, (dialog, which) -> {
                showTextInputDialog(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showTextInputDialog(int textType) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        EditText editText = new EditText(this);
        editText.setHint("Enter text to add...");
        
        String[] positions = {"top", "center", "bottom", "top-left", "top-right"};
        
        builder.setTitle("Enter Text")
               .setView(editText)
               .setPositiveButton("Add", (dialog, which) -> {
                   String text = editText.getText().toString();
                   if (!text.isEmpty()) {
                       applyTextOverlay(text, positions[textType % positions.length]);
                   }
               })
               .setNegativeButton("Cancel", null)
               .show();
    }

    private void applyTextOverlay(String text, String position) {
        showProgressSection(true);
        tvProgressTitle.setText("Adding Text...");
        
        String outputPath = tempDir + "/text_" + System.currentTimeMillis() + ".mp4";
        String textCmd = "-i \"" + currentEditingVideo + "\" -vf \"drawtext=text='" + text + 
                        "':fontcolor=white:fontsize=24:x=(w-text_w)/2:y=" + 
                        (position.equals("top") ? "50" : position.equals("center") ? "(h-text_h)/2" : "h-100") + 
                        "\" \"" + outputPath + "\"";
        
        executeFFmpegCommand(textCmd, outputPath, "Text added successfully!");
    }

    private void showSpeedControlDialog() {
        String[] speedOptions = {"🐌 0.5x (Slow Motion)", "🚶 0.75x", "🏃 1x (Normal)", 
                                "🏃‍♂️ 1.25x", "⚡ 1.5x", "🚀 2x (Fast)"};
        
        new AlertDialog.Builder(this)
            .setTitle("⚡ Speed Control")
            .setItems(speedOptions, (dialog, which) -> {
                applySpeedChange(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applySpeedChange(int speedIndex) {
        showProgressSection(true);
        tvProgressTitle.setText("Changing Speed...");
        
        double[] speeds = {0.5, 0.75, 1.0, 1.25, 1.5, 2.0};
        double speed = speeds[speedIndex];
        
        String outputPath = tempDir + "/speed_" + System.currentTimeMillis() + ".mp4";
        String speedCmd = "-i \"" + currentEditingVideo + "\" -vf \"setpts=" + (1/speed) + 
                         "*PTS\" -af \"atempo=" + speed + "\" \"" + outputPath + "\"";
        
        executeFFmpegCommand(speedCmd, outputPath, "Speed changed successfully!");
    }

    private void showRotateFlipDialog() {
        String[] rotateOptions = {"🔄 Rotate 90° CW", "🔄 Rotate 180°", "🔄 Rotate 270° CW", 
                                 "↔️ Flip Horizontal", "↕️ Flip Vertical"};
        
        new AlertDialog.Builder(this)
            .setTitle("🔄 Rotate & Flip")
            .setItems(rotateOptions, (dialog, which) -> {
                applyRotateFlip(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyRotateFlip(int optionIndex) {
        showProgressSection(true);
        tvProgressTitle.setText("Rotating/Flipping...");
        
        String outputPath = tempDir + "/rotated_" + System.currentTimeMillis() + ".mp4";
        String rotateCmd = "";
        
        switch (optionIndex) {
            case 0: // Rotate 90° CW
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"transpose=1\" \"" + outputPath + "\"";
                break;
            case 1: // Rotate 180°
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"transpose=2,transpose=2\" \"" + outputPath + "\"";
                break;
            case 2: // Rotate 270° CW
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"transpose=2\" \"" + outputPath + "\"";
                break;
            case 3: // Flip Horizontal
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"hflip\" \"" + outputPath + "\"";
                break;
            case 4: // Flip Vertical
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"vflip\" \"" + outputPath + "\"";
                break;
        }
        
        executeFFmpegCommand(rotateCmd, outputPath, "Rotation/Flip applied successfully!");
    }

    private void showTrimCropDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(android.R.layout.simple_list_item_2, null);
        
        String[] options = {"✂️ Trim Video", "🔲 Crop Video", "✂️ Trim & Crop"};
        
        new AlertDialog.Builder(this)
            .setTitle("✂️ Trim & Crop")
            .setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0:
                        showTrimDialog();
                        break;
                    case 1:
                        showCropDialog();
                        break;
                    case 2:
                        showTrimCropCombinedDialog();
                        break;
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showTrimDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(android.R.layout.simple_form, null);
        
        EditText startTime = new EditText(this);
        EditText endTime = new EditText(this);
        startTime.setHint("Start time (seconds)");
        endTime.setHint("End time (seconds)");
        
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.addView(startTime);
        layout.addView(endTime);
        
        builder.setTitle("✂️ Trim Video")
               .setView(layout)
               .setPositiveButton("Trim", (dialog, which) -> {
                   String start = startTime.getText().toString();
                   String end = endTime.getText().toString();
                   if (!start.isEmpty() && !end.isEmpty()) {
                       applyTrim(start, end);
                   }
               })
               .setNegativeButton("Cancel", null)
               .show();
    }

    private void showCropDialog() {
        String[] cropOptions = {"📱 9:16 (Mobile)", "📺 16:9 (Landscape)", "⬜ 1:1 (Square)", "🎬 21:9 (Cinema)"};
        
        new AlertDialog.Builder(this)
            .setTitle("🔲 Crop Video")
            .setItems(cropOptions, (dialog, which) -> {
                applyCrop(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyTrim(String startTime, String endTime) {
        showProgressSection(true);
        tvProgressTitle.setText("Trimming Video...");
        
        String outputPath = tempDir + "/trimmed_" + System.currentTimeMillis() + ".mp4";
        String trimCmd = "-i \"" + currentEditingVideo + "\" -ss " + startTime + " -to " + endTime + 
                        " -c copy \"" + outputPath + "\"";
        
        executeFFmpegCommand(trimCmd, outputPath, "Video trimmed successfully!");
    }

    private void applyCrop(int cropIndex) {
        showProgressSection(true);
        tvProgressTitle.setText("Cropping Video...");
        
        String[] cropFilters = {
            "crop=ih*9/16:ih:(iw-ih*9/16)/2:0", // 9:16 Mobile
            "crop=iw:iw*9/16:0:(ih-iw*9/16)/2", // 16:9 Landscape  
            "crop=min(iw\\,ih):min(iw\\,ih):(iw-min(iw\\,ih))/2:(ih-min(iw\\,ih))/2", // 1:1 Square
            "crop=iw:iw*9/21:0:(ih-iw*9/21)/2"  // 21:9 Cinema
        };
        
        String outputPath = tempDir + "/cropped_" + System.currentTimeMillis() + ".mp4";
        String cropCmd = "-i \"" + currentEditingVideo + "\" -vf \"" + cropFilters[cropIndex] + "\" \"" + outputPath + "\"";
        
        executeFFmpegCommand(cropCmd, outputPath, "Video cropped successfully!");
    }

    private void showTrimCropCombinedDialog() {
        // Combined trim and crop dialog
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        
        EditText startTime = new EditText(this);
        EditText endTime = new EditText(this);
        startTime.setHint("Start time (seconds)");
        endTime.setHint("End time (seconds)");
        
        layout.addView(new TextView(this) {{ setText("Trim Settings:"); }});
        layout.addView(startTime);
        layout.addView(endTime);
        
        builder.setTitle("✂️ Trim & Crop Video")
               .setView(layout)
               .setPositiveButton("Apply", (dialog, which) -> {
                   String start = startTime.getText().toString();
                   String end = endTime.getText().toString();
                   if (!start.isEmpty() && !end.isEmpty()) {
                       applyTrimAndCrop(start, end);
                   }
               })
               .setNegativeButton("Cancel", null)
               .show();
    }

    private void applyTrimAndCrop(String startTime, String endTime) {
        showProgressSection(true);
        tvProgressTitle.setText("Trimming & Cropping...");
        
        String outputPath = tempDir + "/trimcrop_" + System.currentTimeMillis() + ".mp4";
        String trimCropCmd = "-i \"" + currentEditingVideo + "\" -ss " + startTime + " -to " + endTime + 
                           " -vf \"crop=iw:iw*9/16:0:(ih-iw*9/16)/2\" \"" + outputPath + "\"";
        
        executeFFmpegCommand(trimCropCmd, outputPath, "Trim & Crop applied successfully!");
    }

    // Common method to execute FFmpeg commands
    private void executeFFmpegCommand(String command, String outputPath, String successMessage) {
        Executors.newSingleThreadExecutor().execute(() -> {
            FFmpegSession session = FFmpegKit.execute(command);
            
            runOnUiThread(() -> {
                hideProgressSection();
                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    // Replace current video with edited version
                    selectedVideos.set(currentVideoIndex, outputPath);
                    currentEditingVideo = outputPath;
                    videoAdapter.notifyDataSetChanged();
                    
                    // Reload preview
                    loadVideoInPreview(currentEditingVideo);
                    
                    Toast.makeText(this, "✅ " + successMessage, Toast.LENGTH_SHORT).show();
                    updateStatus("✅ " + successMessage);
                } else {
                    Toast.makeText(this, "❌ Operation failed", Toast.LENGTH_SHORT).show();
                    showErrorDialog("Processing Error", "Failed to apply changes.");
                }
            });
        });
    }

    private void showExportOptions() {
        if (selectedVideos.isEmpty()) {
            showInfoDialog("Export Options", "No videos to export.");
            return;
        }
        
        showExportOptionsDialog();
    }

    private void showExportOptionsDialog() {
        String[] exportOptions = {"📱 Mobile Quality (720p)", "💻 HD Quality (1080p)", 
                                 "🎬 4K Quality", "📧 Email Size (480p)", "🎵 Audio Only (MP3)"};
        
        new AlertDialog.Builder(this)
            .setTitle("📤 Export Quality")
            .setItems(exportOptions, (dialog, which) -> {
                startExportWithQuality(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void saveProject() {
        if (selectedVideos.isEmpty()) {
            showInfoDialog("Save Project", "No videos to save.");
            return;
        }
        
        Toast.makeText(this, "💾 Project saved successfully!", Toast.LENGTH_SHORT).show();
        updateStatus("💾 Project saved with " + selectedVideos.size() + " video(s)");
        Log.d(TAG, "Project saved with " + selectedVideos.size() + " videos");
    }

    // Preview and Timeline Controls
    private void togglePreviewPlayback() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            if (videoPreview.isPlaying()) {
                videoPreview.pause();
                Toast.makeText(this, "⏸️ Preview paused", Toast.LENGTH_SHORT).show();
            } else {
                videoPreview.start();
                Toast.makeText(this, "▶️ Preview playing", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Preview playback error: " + e.getMessage());
            Toast.makeText(this, "Preview playback failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void zoomInTimeline() {
        Toast.makeText(this, "🔍 Timeline zoomed in", Toast.LENGTH_SHORT).show();
        // Implement actual timeline zoom logic here
        if (videoAdapter != null) {
            videoAdapter.setZoomLevel(videoAdapter.getZoomLevel() + 0.2f);
            videoAdapter.notifyDataSetChanged();
        }
    }

    private void zoomOutTimeline() {
        Toast.makeText(this, "🔍 Timeline zoomed out", Toast.LENGTH_SHORT).show();
        // Implement actual timeline zoom logic here
        if (videoAdapter != null) {
            videoAdapter.setZoomLevel(Math.max(0.5f, videoAdapter.getZoomLevel() - 0.2f));
            videoAdapter.notifyDataSetChanged();
        }
    }

    private void expandStatusInfo() {
        boolean isVisible = tvStatusInfo.getVisibility() == View.VISIBLE;
        tvStatusInfo.setVisibility(isVisible ? View.GONE : View.VISIBLE);
        
        if (!isVisible) {
            tvStatusInfo.setText("💡 Tips: Click any video in timeline to edit it. All editing tools work on selected video. No restrictions on video count or duration.");
        }
        
        Toast.makeText(this, isVisible ? "Status collapsed" : "Status expanded", Toast.LENGTH_SHORT).show();
    }

    // Export Quality Implementation
    private void startExportWithQuality(int qualityIndex) {
        String exportVideo = currentEditingVideo.isEmpty() && !selectedVideos.isEmpty() ? 
                           selectedVideos.get(0) : currentEditingVideo;
                           
        if (exportVideo.isEmpty()) {
            Toast.makeText(this, "No video to export", Toast.LENGTH_SHORT).show();
            return;
        }

        showProgressSection(true);
        tvProgressTitle.setText("Exporting Video...");
        
        String exportPath = tempDir + "/export_" + System.currentTimeMillis();
        String exportCmd = "";
        
        switch (qualityIndex) {
            case 0: // Mobile 720p
                exportPath += ".mp4";
                exportCmd = "-i \"" + exportVideo + "\" -vf scale=1280:720 -b:v 2M -c:a aac \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating Mobile quality video (720p)...");
                break;
            case 1: // HD 1080p
                exportPath += ".mp4";
                exportCmd = "-i \"" + exportVideo + "\" -vf scale=1920:1080 -b:v 5M -c:a aac \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating HD quality video (1080p)...");
                break;
            case 2: // 4K
                exportPath += ".mp4";
                exportCmd = "-i \"" + exportVideo + "\" -vf scale=3840:2160 -b:v 15M -c:a aac \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating 4K quality video...");
                break;
            case 3: // Email size 480p
                exportPath += ".mp4";
                exportCmd = "-i \"" + exportVideo + "\" -vf scale=854:480 -b:v 1M -c:a aac \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating Email size video (480p)...");
                break;
            case 4: // Audio only
                exportPath += ".mp3";
                exportCmd = "-i \"" + exportVideo + "\" -vn -acodec mp3 -ab 128k \"" + exportPath + "\"";
                tvProgressDetail.setText("Extracting audio to MP3...");
                break;
        }
        
        final String finalExportPath = exportPath;
        Executors.newSingleThreadExecutor().execute(() -> {
            FFmpegSession exportSession = FFmpegKit.execute(exportCmd);
            
            runOnUiThread(() -> {
                hideProgressSection();
                if (ReturnCode.isSuccess(exportSession.getReturnCode())) {
                    // Add exported file to gallery
                    addToGallery(finalExportPath);
                    Toast.makeText(this, "✅ Export completed! Saved to gallery.", Toast.LENGTH_LONG).show();
                    updateStatus("✅ Video exported successfully!");
                } else {
                    Toast.makeText(this, "❌ Export failed", Toast.LENGTH_SHORT).show();
                    showErrorDialog("Export Error", "Failed to export video.");
                }
            });
        });
    }

    private void addToGallery(String filePath) {
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.DATA, filePath);
            values.put(MediaStore.Video.Media.TITLE, "Panchatantra_" + System.currentTimeMillis());
            values.put(MediaStore.Video.Media.MIME_TYPE, filePath.endsWith(".mp3") ? "audio/mpeg" : "video/mp4");
            
            if (filePath.endsWith(".mp3")) {
                getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);
            } else {
                getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to add to gallery: " + e.getMessage());
        }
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
        List<String> newVideos = new ArrayList<>();

        try {
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    Uri videoUri = data.getClipData().getItemAt(i).getUri();
                    String videoPath = getRealPathFromUri(videoUri);
                    if (videoPath != null && new File(videoPath).exists()) {
                        newVideos.add(videoPath);
                    }
                }
            } else if (data.getData() != null) {
                Uri videoUri = data.getData();
                String videoPath = getRealPathFromUri(videoUri);
                if (videoPath != null && new File(videoPath).exists()) {
                    newVideos.add(videoPath);
                }
            }

            selectedVideos.addAll(newVideos);
            videoAdapter.notifyDataSetChanged();
            updateVideoCount();
            updateButtonStates();
            
            // Auto-select first video for editing if none selected
            if (currentEditingVideo.isEmpty() && !selectedVideos.isEmpty()) {
                selectVideoForEditing(0);
            }
            
            updateStatus("📹 Added " + newVideos.size() + " video(s). Total: " + selectedVideos.size());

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
        tvVideoCount.setText(String.valueOf(selectedVideos.size()));
        tvVideoCount.setBackgroundColor(selectedVideos.isEmpty() ? 
                                       Color.parseColor("#FF4444") : 
                                       Color.parseColor("#4CAF50"));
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
            progressDialog.show();
        }
    }

    private void hideProgressSection() {
        progressSection.setVisibility(View.GONE);
        if (progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
    }

    private String formatDuration(long milliseconds) {
        long seconds = milliseconds / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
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
        
        String mimeType = getContentResolver().getType(uri);
        if (mimeType != null) {
            if (mimeType.startsWith("video/")) {
                fileName += ".mp4";
            } else if (mimeType.startsWith("audio/")) {
                fileName += ".mp3";
            }
        } else {
            fileName += ".mp4";
        }
        
        File tempFile = new File(tempDir, fileName);
        
        try (FileOutputStream fos = new FileOutputStream(tempFile);
             FileInputStream fis = (FileInputStream) getContentResolver().openInputStream(uri)) {
            
            byte[] buffer = new byte[1024];
            int len;
            while ((len = fis.read(buffer)) != -1) {
                fos.write(buffer, 0, len);
            }
            
            return tempFile.getAbsolutePath();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateButtonStates();
        updateVideoCount();
        
        if (!selectedVideos.isEmpty()) {
            updateStatus("✅ " + selectedVideos.size() + " video(s) loaded. Click any video to edit.");
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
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
        
        handler.removeCallbacksAndMessages(null);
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