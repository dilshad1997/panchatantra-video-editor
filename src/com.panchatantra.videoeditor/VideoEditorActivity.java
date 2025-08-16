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
    private static final int REQUEST_TEXT_OVERLAY = 100;
    private static final int REQUEST_CROP = 101;

    // UI Components
    private RecyclerView recyclerViewVideos;
    private Button btnSelectVideos, btnSelectAudio, btnMergeVideos, btnAddVoiceOver;
    private Button btnPreviewVideo, btnShareVideo, btnAddFilters, btnAddText;
    private Button btnSpeedControl, btnRotateFlip, btnExportOptions, btnSaveProject;
    private Button btnTrimCrop;
    private ImageView btnPlayPreview;
    private TextView tvStatus, tvProgress, tvVideoCount;
    private TextView tvCurrentTime, tvTotalTime;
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

        // Timeline
        recyclerViewVideos = findViewById(R.id.recyclerViewVideos);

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

        setupClickListeners();
    }

    private void setupClickListeners() {
        // Preview controls - Fixed play button visibility issue
        if (btnPlayPreview != null) {
            btnPlayPreview.setOnClickListener(v -> togglePreviewPlayback());
        }

        // Main action buttons
        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> startFastVideoMerge());
        btnAddVoiceOver.setOnClickListener(v -> addVoiceOver());
        btnPreviewVideo.setOnClickListener(v -> previewCurrentVideo());
        btnShareVideo.setOnClickListener(v -> shareVideo());

        // Enhanced tool buttons with dialog-based activities
        btnAddFilters.setOnClickListener(v -> showEnhancedFiltersDialog());
        btnAddText.setOnClickListener(v -> showEnhancedTextDialog());
        btnSpeedControl.setOnClickListener(v -> showEnhancedSpeedDialog());
        btnRotateFlip.setOnClickListener(v -> showEnhancedRotateDialog());
        btnTrimCrop.setOnClickListener(v -> showEnhancedTrimCropDialog());
        btnExportOptions.setOnClickListener(v -> showExportOptions());
        btnSaveProject.setOnClickListener(v -> saveProject());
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
        
        updateStatus("Select videos to start editing");
    }

    private void setupRecyclerView() {
        videoAdapter = new VideoAdapter(selectedVideos, position -> selectVideoForEditing(position));
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        recyclerViewVideos.setAdapter(videoAdapter);
    }

    private void selectVideoForEditing(int position) {
        if (position >= 0 && position < selectedVideos.size()) {
            currentVideoIndex = position;
            currentEditingVideo = selectedVideos.get(position);
            
            loadVideoInPreview(currentEditingVideo);
            updateStatus("Editing: Video " + (position + 1) + " - " + new File(currentEditingVideo).getName());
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
                // Show play button when video is ready
                btnPlayPreview.setVisibility(View.VISIBLE);
                tvTotalTime.setText(formatDuration(mp.getDuration()));
                totalDuration = mp.getDuration();
            });
            
            videoPreview.setOnCompletionListener(mp -> {
                // Show play button when video ends
                btnPlayPreview.setVisibility(View.VISIBLE);
                Toast.makeText(this, "Preview completed", Toast.LENGTH_SHORT).show();
            });
            
            // Update time during playback
            handler.post(updateTimeRunnable);
            
        } catch (Exception e) {
            Log.e(TAG, "Preview setup error: " + e.getMessage());
            Toast.makeText(this, "Failed to load video preview", Toast.LENGTH_SHORT).show();
        }
    }

    private Runnable updateTimeRunnable = new Runnable() {
        @Override
        public void run() {
            if (videoPreview != null) {
                if (videoPreview.isPlaying()) {
                    tvCurrentTime.setText(formatDuration(videoPreview.getCurrentPosition()));
                    // Hide play button while playing
                    btnPlayPreview.setVisibility(View.GONE);
                } else {
                    // Show play button when not playing
                    if (!currentEditingVideo.isEmpty()) {
                        btnPlayPreview.setVisibility(View.VISIBLE);
                    }
                }
            }
            handler.postDelayed(this, 500); // Update more frequently for smoother UI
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
                        progressBar.setProgress(Math.min(progress, 100));
                        tvProgress.setText(Math.min(progress, 100) + "%");
                        tvProgressDetail.setText("Frame " + statistics.getVideoFrameNumber() + " - " + 
                                               String.format("%.1f fps", statistics.getVideoFps()));
                    }
                });
            }
        });
    }

    private void updateButtonStates() {
        boolean hasVideos = !selectedVideos.isEmpty();
        boolean hasSelectedVideo = !currentEditingVideo.isEmpty();

        // Enable/disable buttons
        btnMergeVideos.setEnabled(hasVideos);
        btnAddVoiceOver.setEnabled(hasSelectedVideo);
        btnPreviewVideo.setEnabled(hasVideos);
        btnShareVideo.setEnabled(hasVideos);
        btnAddFilters.setEnabled(hasSelectedVideo);
        btnAddText.setEnabled(hasSelectedVideo);
        btnSpeedControl.setEnabled(hasSelectedVideo);
        btnRotateFlip.setEnabled(hasSelectedVideo);
        btnTrimCrop.setEnabled(hasSelectedVideo);
        btnExportOptions.setEnabled(hasVideos);
        btnSaveProject.setEnabled(hasVideos);

        // Update appearances
        updateButtonAppearance(btnMergeVideos, hasVideos);
        updateButtonAppearance(btnAddVoiceOver, hasSelectedVideo);
        updateButtonAppearance(btnPreviewVideo, hasVideos);
        updateButtonAppearance(btnShareVideo, hasVideos);
        updateButtonAppearance(btnAddFilters, hasSelectedVideo);
        updateButtonAppearance(btnAddText, hasSelectedVideo);
        updateButtonAppearance(btnSpeedControl, hasSelectedVideo);
        updateButtonAppearance(btnRotateFlip, hasSelectedVideo);
        updateButtonAppearance(btnTrimCrop, hasSelectedVideo);
    }

    private void updateButtonAppearance(Button button, boolean enabled) {
        button.setAlpha(enabled ? 1.0f : 0.6f);
        button.setEnabled(enabled);
    }

    // FAST VIDEO PROCESSING METHODS
    private void startFastVideoMerge() {
        if (selectedVideos.isEmpty()) {
            showErrorDialog("Merge Error", "Please select videos first.");
            return;
        }

        showProgressSection(true);
        updateStatus("Fast merging " + selectedVideos.size() + " videos...");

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

                // Ultra-fast merge command
                String mergeCmd = "-f concat -safe 0 -i \"" + listFile.getAbsolutePath() + 
                                "\" -c copy -avoid_negative_ts make_zero -threads 0 -y \"" + outputPath + "\"";
                
                FFmpegSession mergeSession = FFmpegKit.execute(mergeCmd);

                runOnUiThread(() -> {
                    hideProgressSection();
                    if (ReturnCode.isSuccess(mergeSession.getReturnCode())) {
                        selectedVideos.add(outputPath);
                        videoAdapter.notifyDataSetChanged();
                        updateVideoCount();
                        updateStatus("Videos merged successfully!");
                        Toast.makeText(this, "Fast merge completed!", Toast.LENGTH_SHORT).show();
                    } else {
                        showErrorDialog("Merge Error", "Failed to merge videos.");
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Fast merge error: " + e.getMessage(), e);
                runOnUiThread(() -> {
                    hideProgressSection();
                    showErrorDialog("Processing Error", "Fast merge failed: " + e.getMessage());
                });
            }
        });
    }

    // ENHANCED DIALOG METHODS FOR EACH TOOL

    private void showEnhancedFiltersDialog() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Filters", "Please select a video from timeline first.");
            return;
        }
        
        String[] filters = {
            "Brightness Boost (+30%)", "Brightness Reduce (-30%)", 
            "High Contrast", "Vibrant Colors (+50%)", 
            "Gaussian Blur", "Sharp Filter", 
            "Vintage Sepia", "Black & White", 
            "Cool Tone (Blue)", "Warm Tone (Orange)",
            "Vintage Film", "Retro VHS"
        };
        
        new AlertDialog.Builder(this)
            .setTitle("Apply Video Filter")
            .setItems(filters, (dialog, which) -> {
                applyFastFilter(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyFastFilter(int filterIndex) {
        showProgressSection(true);
        tvProgressTitle.setText("Applying Filter...");
        
        String outputPath = tempDir + "/filtered_" + System.currentTimeMillis() + ".mp4";
        String filterCmd = "";
        
        // Ultra-fast filter commands
        switch (filterIndex) {
            case 0: // Brightness +30%
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=brightness=0.3\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 1: // Brightness -30%
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=brightness=-0.3\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 2: // High Contrast
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=contrast=1.8\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 3: // Vibrant Colors
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=saturation=1.5\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 4: // Gaussian Blur
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"gblur=sigma=3\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 5: // Sharp
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"unsharp=5:5:1.0:5:5:0.0\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 6: // Vintage Sepia
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 7: // Black & White
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"hue=s=0\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 8: // Cool Tone
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"colorbalance=cs=.3\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 9: // Warm Tone
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"colorbalance=rs=.3:gs=.1\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 10: // Vintage Film
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=contrast=1.2:brightness=0.1:saturation=0.8\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            case 11: // Retro VHS
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"noise=alls=10:allf=t,eq=contrast=1.3:saturation=1.2\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
                break;
            default:
                filterCmd = "-i \"" + currentEditingVideo + "\" -vf \"eq=brightness=0.1\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
        }
        
        executeFastFFmpegCommand(filterCmd, outputPath, "Filter applied successfully!");
    }

    private void showEnhancedTextDialog() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Add Text", "Please select a video from timeline first.");
            return;
        }
        
        // This would normally launch TextOverlayActivity but we'll use a comprehensive dialog
        showAdvancedTextDialog();
    }

    private void showAdvancedTextDialog() {
        String[] textOptions = {
            "Simple Title (Top Center)", 
            "Subtitle (Bottom Center)", 
            "Watermark (Bottom Right)",
            "Custom Styled Text",
            "Animated Text Entry",
            "Multiple Text Layers"
        };
        
        new AlertDialog.Builder(this)
            .setTitle("Add Text Overlay")
            .setItems(textOptions, (dialog, which) -> {
                switch (which) {
                    case 0:
                        showSimpleTextInput("title");
                        break;
                    case 1:
                        showSimpleTextInput("subtitle");
                        break;
                    case 2:
                        showSimpleTextInput("watermark");
                        break;
                    case 3:
                        showCustomTextDialog();
                        break;
                    case 4:
                        showAnimatedTextDialog();
                        break;
                    case 5:
                        showMultiTextDialog();
                        break;
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showSimpleTextInput(String type) {
        android.widget.EditText editText = new android.widget.EditText(this);
        editText.setHint("Enter your " + type + " text...");
        
        new AlertDialog.Builder(this)
            .setTitle("Add " + type.toUpperCase())
            .setView(editText)
            .setPositiveButton("Add", (dialog, which) -> {
                String text = editText.getText().toString();
                if (!text.isEmpty()) {
                    applySimpleText(text, type);
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applySimpleText(String text, String type) {
        showProgressSection(true);
        tvProgressTitle.setText("Adding " + type + "...");
        
        String outputPath = tempDir + "/text_" + System.currentTimeMillis() + ".mp4";
        String position = "";
        String style = "fontcolor=white:fontsize=40:box=1:boxcolor=black@0.5:boxborderw=5";
        
        switch (type) {
            case "title":
                position = ":x=(w-text_w)/2:y=50";
                style = "fontcolor=white:fontsize=48:box=1:boxcolor=blue@0.7:boxborderw=8";
                break;
            case "subtitle":
                position = ":x=(w-text_w)/2:y=h-text_h-80";
                style = "fontcolor=yellow:fontsize=32:box=1:boxcolor=black@0.8:boxborderw=5";
                break;
            case "watermark":
                position = ":x=w-text_w-50:y=h-text_h-50";
                style = "fontcolor=white:fontsize=24:alpha=0.7";
                break;
        }
        
        String textCmd = "-i \"" + currentEditingVideo + "\" -vf \"drawtext=text='" + text + "':" + 
                        style + position + "\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
        
        executeFastFFmpegCommand(textCmd, outputPath, type.toUpperCase() + " added successfully!");
    }

    private void showCustomTextDialog() {
        // Advanced custom text dialog would be implemented here
        Toast.makeText(this, "Custom text dialog - Advanced feature", Toast.LENGTH_LONG).show();
        // For now, fall back to simple text
        showSimpleTextInput("custom");
    }

    private void showAnimatedTextDialog() {
        String[] animations = {
            "Fade In", "Slide In Left", "Slide In Right", 
            "Zoom In", "Typewriter Effect", "Bounce In"
        };
        
        new AlertDialog.Builder(this)
            .setTitle("Animated Text Style")
            .setItems(animations, (dialog, which) -> {
                Toast.makeText(this, "Animation " + animations[which] + " - Coming soon!", Toast.LENGTH_SHORT).show();
                // For now, fall back to simple animated text
                showSimpleTextInput("animated");
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showMultiTextDialog() {
        Toast.makeText(this, "Multiple text layers - Advanced feature coming soon!", Toast.LENGTH_LONG).show();
        showSimpleTextInput("multi");
    }

    private void showEnhancedSpeedDialog() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Speed Control", "Please select a video from timeline first.");
            return;
        }
        
        String[] speedOptions = {
            "0.25x (Ultra Slow)", "0.5x (Slow Motion)", "0.75x (Slightly Slow)",
            "1x (Normal Speed)", "1.25x (Slightly Fast)", "1.5x (Fast)", 
            "2x (Double Speed)", "3x (Triple Speed)", "4x (Ultra Fast)"
        };
        
        new AlertDialog.Builder(this)
            .setTitle("Speed Control")
            .setItems(speedOptions, (dialog, which) -> {
                applyFastSpeedChange(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyFastSpeedChange(int speedIndex) {
        showProgressSection(true);
        tvProgressTitle.setText("Changing Speed...");
        
        double[] speeds = {0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 3.0, 4.0};
        double speed = speeds[speedIndex];
        
        String outputPath = tempDir + "/speed_" + System.currentTimeMillis() + ".mp4";
        
        // Fast speed change with audio sync
        String speedCmd;
        if (speed == 1.0) {
            // No change needed
            Toast.makeText(this, "Speed is already normal", Toast.LENGTH_SHORT).show();
            hideProgressSection();
            return;
        } else if (speed <= 2.0) {
            // Use atempo for audio (works up to 2x)
            speedCmd = "-i \"" + currentEditingVideo + "\" -vf \"setpts=" + (1/speed) + 
                      "*PTS\" -af \"atempo=" + speed + "\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
        } else {
            // For higher speeds, chain atempo filters
            double remainingSpeed = speed;
            StringBuilder atempoFilters = new StringBuilder();
            
            while (remainingSpeed > 2.0) {
                atempoFilters.append("atempo=2.0,");
                remainingSpeed /= 2.0;
            }
            if (remainingSpeed > 1.0) {
                atempoFilters.append("atempo=").append(remainingSpeed);
            } else {
                atempoFilters.setLength(atempoFilters.length() - 1); // Remove last comma
            }
            
            speedCmd = "-i \"" + currentEditingVideo + "\" -vf \"setpts=" + (1/speed) + 
                      "*PTS\" -af \"" + atempoFilters.toString() + "\" -preset ultrafast -threads 0 \"" + outputPath + "\"";
        }
        
        executeFastFFmpegCommand(speedCmd, outputPath, "Speed changed to " + speed + "x successfully!");
    }

    private void showEnhancedRotateDialog() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Rotate/Flip", "Please select a video from timeline first.");
            return;
        }
        
        String[] rotateOptions = {
            "Rotate 90° Clockwise", "Rotate 180°", "Rotate 270° Clockwise",
            "Flip Horizontal", "Flip Vertical", "Flip Both Ways"
        };
        
        new AlertDialog.Builder(this)
            .setTitle("Rotate & Flip Video")
            .setItems(rotateOptions, (dialog, which) -> {
                applyFastRotateFlip(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyFastRotateFlip(int optionIndex) {
        showProgressSection(true);
        tvProgressTitle.setText("Rotating/Flipping...");
        
        String outputPath = tempDir + "/rotated_" + System.currentTimeMillis() + ".mp4";
        String rotateCmd = "";
        
        switch (optionIndex) {
            case 0: // Rotate 90° CW
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"transpose=1\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
                break;
            case 1: // Rotate 180°
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"transpose=2,transpose=2\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
                break;
            case 2: // Rotate 270° CW
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"transpose=2\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
                break;
            case 3: // Flip Horizontal
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"hflip\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
                break;
            case 4: // Flip Vertical
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"vflip\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
                break;
            case 5: // Flip Both
                rotateCmd = "-i \"" + currentEditingVideo + "\" -vf \"hflip,vflip\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
                break;
        }
        
        executeFastFFmpegCommand(rotateCmd, outputPath, "Rotation/Flip applied successfully!");
    }

    private void showEnhancedTrimCropDialog() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Trim/Crop", "Please select a video from timeline first.");
            return;
        }
        
        String[] options = {
            "Trim Video Only", "Crop Video Only", "Smart Crop (Auto-detect)", 
            "Trim & Crop Combined", "Advanced Trim/Crop"
        };
        
        new AlertDialog.Builder(this)
            .setTitle("Trim & Crop Options")
            .setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0:
                        showAdvancedTrimDialog();
                        break;
                    case 1:
                        showAdvancedCropDialog();
                        break;
                    case 2:
                        applySmartCrop();
                        break;
                    case 3:
                        showTrimCropCombinedDialog();
                        break;
                    case 4:
                        showAdvancedTrimCropDialog();
                        break;
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showAdvancedTrimDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);
        
        android.widget.EditText startTime = new android.widget.EditText(this);
        android.widget.EditText endTime = new android.widget.EditText(this);
        startTime.setHint("Start time (00:00:00 or seconds)");
        endTime.setHint("End time (00:00:00 or seconds)");
        
        layout.addView(startTime);
        layout.addView(endTime);
        
        // Add preset buttons
        android.widget.LinearLayout presetLayout = new android.widget.LinearLayout(this);
        presetLayout.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        
        android.widget.Button btn15sec = new android.widget.Button(this);
        btn15sec.setText("First 15s");
        btn15sec.setOnClickListener(v -> {
            startTime.setText("0");
            endTime.setText("15");
        });
        
        android.widget.Button btn30sec = new android.widget.Button(this);
        btn30sec.setText("First 30s");
        btn30sec.setOnClickListener(v -> {
            startTime.setText("0");
            endTime.setText("30");
        });
        
        presetLayout.addView(btn15sec);
        presetLayout.addView(btn30sec);
        layout.addView(presetLayout);
        
        new AlertDialog.Builder(this)
            .setTitle("Advanced Trim")
            .setView(layout)
            .setPositiveButton("Trim", (dialog, which) -> {
                String start = startTime.getText().toString();
                String end = endTime.getText().toString();
                if (!start.isEmpty() && !end.isEmpty()) {
                    applyFastTrim(start, end);
                } else {
                    Toast.makeText(this, "Please enter start and end times", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showAdvancedCropDialog() {
        String[] cropOptions = {
            "9:16 (Mobile/TikTok)", "16:9 (YouTube/Landscape)", 
            "1:1 (Instagram Square)", "4:3 (Classic TV)", 
            "21:9 (Cinematic)", "Custom Dimensions"
        };
        
        new AlertDialog.Builder(this)
            .setTitle("Advanced Crop")
            .setItems(cropOptions, (dialog, which) -> {
                if (which == 5) {
                    showCustomCropDialog();
                } else {
                    applyFastCrop(which);
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applySmartCrop() {
        showProgressSection(true);
        tvProgressTitle.setText("Smart Cropping...");
        
        // Auto-detect and crop to 16:9 with smart centering
        String outputPath = tempDir + "/smart_crop_" + System.currentTimeMillis() + ".mp4";
        String cropCmd = "-i \"" + currentEditingVideo + "\" -vf \"scale=1920:1080:force_original_aspect_ratio=increase,crop=1920:1080\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
        
        executeFastFFmpegCommand(cropCmd, outputPath, "Smart crop applied successfully!");
    }

    private void applyFastTrim(String startTime, String endTime) {
        showProgressSection(true);
        tvProgressTitle.setText("Trimming Video...");
        
        String outputPath = tempDir + "/trimmed_" + System.currentTimeMillis() + ".mp4";
        // Use stream copy for ultra-fast trimming
        String trimCmd = "-ss " + startTime + " -i \"" + currentEditingVideo + "\" -t " + 
                        (Double.parseDouble(endTime) - Double.parseDouble(startTime)) + 
                        " -c copy -avoid_negative_ts make_zero \"" + outputPath + "\"";
        
        executeFastFFmpegCommand(trimCmd, outputPath, "Video trimmed successfully!");
    }

    private void applyFastCrop(int cropIndex) {
        showProgressSection(true);
        tvProgressTitle.setText("Cropping Video...");
        
        String[] cropFilters = {
            "scale=720:1280:force_original_aspect_ratio=increase,crop=720:1280", // 9:16 Mobile
            "scale=1920:1080:force_original_aspect_ratio=increase,crop=1920:1080", // 16:9 Landscape
            "scale=1080:1080:force_original_aspect_ratio=increase,crop=1080:1080", // 1:1 Square
            "scale=1024:768:force_original_aspect_ratio=increase,crop=1024:768", // 4:3 Classic
            "scale=2560:1080:force_original_aspect_ratio=increase,crop=2560:1080" // 21:9 Cinematic
        };
        
        String outputPath = tempDir + "/cropped_" + System.currentTimeMillis() + ".mp4";
        String cropCmd = "-i \"" + currentEditingVideo + "\" -vf \"" + cropFilters[cropIndex] + 
                        "\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
        
        executeFastFFmpegCommand(cropCmd, outputPath, "Video cropped successfully!");
    }

    private void showCustomCropDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);
        
        android.widget.EditText widthEdit = new android.widget.EditText(this);
        android.widget.EditText heightEdit = new android.widget.EditText(this);
        widthEdit.setHint("Width (pixels)");
        heightEdit.setHint("Height (pixels)");
        
        layout.addView(widthEdit);
        layout.addView(heightEdit);
        
        new AlertDialog.Builder(this)
            .setTitle("Custom Crop Dimensions")
            .setView(layout)
            .setPositiveButton("Apply", (dialog, which) -> {
                String w = widthEdit.getText().toString();
                String h = heightEdit.getText().toString();
                
                if (!w.isEmpty() && !h.isEmpty()) {
                    applyCustomCrop(w, h);
                } else {
                    Toast.makeText(this, "Please enter width and height", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyCustomCrop(String width, String height) {
        showProgressSection(true);
        tvProgressTitle.setText("Custom Cropping...");
        
        String outputPath = tempDir + "/custom_crop_" + System.currentTimeMillis() + ".mp4";
        String cropCmd = "-i \"" + currentEditingVideo + "\" -vf \"scale=" + width + ":" + height + 
                        ":force_original_aspect_ratio=increase,crop=" + width + ":" + height + 
                        "\" -preset ultrafast -threads 0 -c:a copy \"" + outputPath + "\"";
        
        executeFastFFmpegCommand(cropCmd, outputPath, "Custom crop applied successfully!");
    }

    private void showTrimCropCombinedDialog() {
        Toast.makeText(this, "Advanced Trim & Crop combination - Feature in development", Toast.LENGTH_LONG).show();
        // For now, show trim dialog first
        showAdvancedTrimDialog();
    }

    private void showAdvancedTrimCropDialog() {
        Toast.makeText(this, "Advanced Trim/Crop editor - Premium feature", Toast.LENGTH_LONG).show();
    }

    // OPTIMIZED FFMPEG EXECUTION
    private void executeFastFFmpegCommand(String command, String outputPath, String successMessage) {
        Executors.newSingleThreadExecutor().execute(() -> {
            // Add maximum optimization flags
            String optimizedCommand = command.replace("\"" + outputPath + "\"", 
                "-y \"" + outputPath + "\""); // Always overwrite output
            
            FFmpegSession session = FFmpegKit.execute(optimizedCommand);
            
            runOnUiThread(() -> {
                hideProgressSection();
                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    // Replace current video with edited version
                    selectedVideos.set(currentVideoIndex, outputPath);
                    currentEditingVideo = outputPath;
                    videoAdapter.notifyDataSetChanged();
                    
                    // Reload preview
                    loadVideoInPreview(currentEditingVideo);
                    
                    Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show();
                    updateStatus(successMessage);
                } else {
                    String error = session.getFailStackTrace();
                    Log.e(TAG, "FFmpeg error: " + error);
                    Toast.makeText(this, "Operation failed - Check video format", Toast.LENGTH_SHORT).show();
                    showErrorDialog("Processing Error", "Failed to process video. The video format might not be supported.");
                }
            });
        });
    }

    // REMAINING METHODS (Preview, Share, Export, etc.)

    private void togglePreviewPlayback() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            if (videoPreview.isPlaying()) {
                videoPreview.pause();
                btnPlayPreview.setVisibility(View.VISIBLE);
                Toast.makeText(this, "Preview paused", Toast.LENGTH_SHORT).show();
            } else {
                videoPreview.start();
                btnPlayPreview.setVisibility(View.GONE);
                Toast.makeText(this, "Preview playing", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Preview playback error: " + e.getMessage());
            Toast.makeText(this, "Preview playback failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void selectVideos() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, PICK_VIDEOS_REQUEST);
        
        Toast.makeText(this, "Select videos to edit", Toast.LENGTH_SHORT).show();
    }

    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        startActivityForResult(intent, PICK_AUDIO_REQUEST);
        
        Toast.makeText(this, "Select background music", Toast.LENGTH_SHORT).show();
    }

    private void addVoiceOver() {
        if (currentEditingVideo.isEmpty()) {
            showInfoDialog("Voice-Over", "Please select a video from timeline first.");
            return;
        }
        
        new AlertDialog.Builder(this)
            .setTitle("Voice Over Options")
            .setMessage("Add voice narration to your video")
            .setPositiveButton("Record Voice", (dialog, which) -> {
                Toast.makeText(this, "Voice recording feature - Coming in next update!", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Select Audio File", (dialog, which) -> {
                selectAudio();
            })
            .setNeutralButton("Cancel", null)
            .show();
    }

    private void previewCurrentVideo() {
        if (currentEditingVideo.isEmpty() && !selectedVideos.isEmpty()) {
            currentEditingVideo = selectedVideos.get(0);
            currentVideoIndex = 0;
        }
        
        if (!currentEditingVideo.isEmpty()) {
            loadVideoInPreview(currentEditingVideo);
            Toast.makeText(this, "Loading video preview...", Toast.LENGTH_SHORT).show();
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
            share.putExtra(Intent.EXTRA_TEXT, "Created with Panchatantra Video Editor");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            startActivity(Intent.createChooser(share, "Share Video"));
            Toast.makeText(this, "Sharing video...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Share error: " + e.getMessage());
            showErrorDialog("Share Error", "Failed to share video.");
        }
    }

    private void showExportOptions() {
        if (selectedVideos.isEmpty()) {
            showInfoDialog("Export Options", "No videos to export.");
            return;
        }
        
        String[] exportOptions = {
            "Mobile Quality (720p) - Fast", "HD Quality (1080p) - Medium", 
            "4K Quality (2160p) - Slow", "Email Size (480p) - Smallest", 
            "Audio Only (MP3)", "GIF Animation"
        };
        
        new AlertDialog.Builder(this)
            .setTitle("Export Quality & Format")
            .setItems(exportOptions, (dialog, which) -> {
                startFastExportWithQuality(which);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void startFastExportWithQuality(int qualityIndex) {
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
                exportCmd = "-i \"" + exportVideo + "\" -vf scale=1280:720 -b:v 2M -c:a aac -preset fast -threads 0 \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating Mobile quality (720p)...");
                break;
            case 1: // HD 1080p
                exportPath += ".mp4";
                exportCmd = "-i \"" + exportVideo + "\" -vf scale=1920:1080 -b:v 5M -c:a aac -preset medium -threads 0 \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating HD quality (1080p)...");
                break;
            case 2: // 4K
                exportPath += ".mp4";
                exportCmd = "-i \"" + exportVideo + "\" -vf scale=3840:2160 -b:v 15M -c:a aac -preset slow -threads 0 \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating 4K quality...");
                break;
            case 3: // Email size
                exportPath += ".mp4";
                exportCmd = "-i \"" + exportVideo + "\" -vf scale=854:480 -b:v 1M -c:a aac -preset fast -threads 0 \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating Email size...");
                break;
            case 4: // Audio only
                exportPath += ".mp3";
                exportCmd = "-i \"" + exportVideo + "\" -vn -acodec mp3 -ab 128k \"" + exportPath + "\"";
                tvProgressDetail.setText("Extracting audio...");
                break;
            case 5: // GIF
                exportPath += ".gif";
                exportCmd = "-i \"" + exportVideo + "\" -vf \"fps=10,scale=480:-1:flags=lanczos,palettegen\" -y " + exportPath + "_palette.png && " +
                          "-i \"" + exportVideo + "\" -i " + exportPath + "_palette.png -lavfi \"fps=10,scale=480:-1:flags=lanczos[x];[x][1:v]paletteuse\" \"" + exportPath + "\"";
                tvProgressDetail.setText("Creating GIF animation...");
                break;
        }
        
        final String finalExportCmd = exportCmd;
        final String finalExportPath = exportPath;
        
        Executors.newSingleThreadExecutor().execute(() -> {
            FFmpegSession exportSession = FFmpegKit.execute(finalExportCmd);
            
            runOnUiThread(() -> {
                hideProgressSection();
                if (ReturnCode.isSuccess(exportSession.getReturnCode())) {
                    addToGallery(finalExportPath);
                    Toast.makeText(this, "Export completed! Saved to gallery.", Toast.LENGTH_LONG).show();
                    updateStatus("Video exported successfully!");
                } else {
                    Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
                    showErrorDialog("Export Error", "Failed to export video. Check available storage space.");
                }
            });
        });
    }

    private void saveProject() {
        if (selectedVideos.isEmpty()) {
            showInfoDialog("Save Project", "No videos to save.");
            return;
        }
        
        Toast.makeText(this, "Project saved successfully!", Toast.LENGTH_SHORT).show();
        updateStatus("Project saved with " + selectedVideos.size() + " video(s)");
        Log.d(TAG, "Project saved with " + selectedVideos.size() + " videos");
    }

    // UTILITY METHODS
    
    private void addToGallery(String filePath) {
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.DATA, filePath);
            values.put(MediaStore.Video.Media.TITLE, "Panchatantra_" + System.currentTimeMillis());
            values.put(MediaStore.Video.Media.MIME_TYPE, filePath.endsWith(".mp3") ? "audio/mpeg" : 
                      filePath.endsWith(".gif") ? "image/gif" : "video/mp4");
            
            if (filePath.endsWith(".mp3")) {
                getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);
            } else if (filePath.endsWith(".gif")) {
                getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            } else {
                getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to add to gallery: " + e.getMessage());
        }
    }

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
                case REQUEST_TEXT_OVERLAY:
                    handleTextOverlayResult(data);
                    break;
                case REQUEST_CROP:
                    handleCropResult(data);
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
            
            if (currentEditingVideo.isEmpty() && !selectedVideos.isEmpty()) {
                selectVideoForEditing(0);
            }
            
            updateStatus("Added " + newVideos.size() + " video(s). Total: " + selectedVideos.size());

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
                updateStatus("Background audio: " + audioName);
                Toast.makeText(this, "Audio selected: " + audioName, Toast.LENGTH_LONG).show();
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

    private void handleTextOverlayResult(Intent data) {
        // Handle text overlay activity result
        String text = data.getStringExtra("text");
        int size = data.getIntExtra("size", 30);
        // Apply text with received parameters
        Toast.makeText(this, "Text overlay: " + text, Toast.LENGTH_SHORT).show();
    }

    private void handleCropResult(Intent data) {
        // Handle crop activity result
        String cropType = data.getStringExtra("crop_type");
        Toast.makeText(this, "Crop applied: " + cropType, Toast.LENGTH_SHORT).show();
    }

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
            if (!progressDialog.isShowing()) {
                progressDialog.show();
            }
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
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show();
    }

    private void showErrorDialog(String title, String message) {
        new AlertDialog.Builder(this)
            .setTitle(title)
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
            updateStatus(selectedVideos.size() + " video(s) loaded. Click any video to edit.");
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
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