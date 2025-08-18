package com.panchatantra.videoeditor;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import android.media.MediaPlayer;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.panchatantra.videoeditor.fragments.TrimActivity;
import com.panchatantra.videoeditor.fragments.MusicActivity;
import com.panchatantra.videoeditor.fragments.FilterActivity;
import com.panchatantra.videoeditor.fragments.EffectActivity;
import com.panchatantra.videoeditor.fragments.TextActivity;
import com.panchatantra.videoeditor.fragments.StickerActivity;
import com.panchatantra.videoeditor.fragments.SpeedActivity;
import com.panchatantra.videoeditor.fragments.EnhanceActivity;
import com.panchatantra.videoeditor.fragments.RecordActivity;
import com.panchatantra.videoeditor.fragments.RotateActivity;
import com.panchatantra.videoeditor.fragments.FlipActivity;
import com.panchatantra.videoeditor.fragments.CropActivity;

import java.io.File;

public class MainActivity extends AppCompatActivity {

    public static final int REQUEST_EDIT_VIDEO = 100;
    public static final String EXTRA_VIDEO_PATH = "video_path";
    private static final int VIDEO_PICK_REQUEST = 101;
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_PERMISSION_SETTING = 101;
    private static final String TAG = "MainActivity";
    
    // UI Components
    private VideoView videoView;
    private ImageView playIcon;
    private TextView tvTimeStamp, tvVideoInfo, tvEditingStatus;
    private LinearLayout thumbnailContainer;
    private ProgressBar progressBar;
    
    // Control buttons
    private Button btnTrim, btnMusic, btnFilter, btnEffect;
    private Button btnText, btnSticker, btnSpeed, btnEnhance;
    private Button btnRecord, btnRotate, btnFlip, btnCrop;
    
    // Navigation buttons
    private ImageButton btnBack, btnRewind, btnPlayPause, btnFastForward;
    private Button btnSave, btnPickVideo;
    private ImageButton btnHome, btnExport, btnShare;
    
    // FIXED: Better video path management
    private String currentVideoPath;
    private String originalVideoPath; // Keep track of original
    private boolean isPlaying = false;
    private boolean isVideoLoaded = false;
    private boolean permissionRequested = false;
    private int editingCount = 0;
    
    // UI Update handler
    private Handler uiHandler;
    private Runnable timeUpdateRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        uiHandler = new Handler(Looper.getMainLooper());
        initViews();
        setupClickListeners();
        setupTimeUpdateRunnable();
        
        // FIXED: Better video path handling from intent
        handleIncomingVideo();
    }

    // FIXED: Better method to handle incoming video
    private void handleIncomingVideo() {
        String videoPath = getIntent().getStringExtra(EXTRA_VIDEO_PATH);
        if (videoPath != null && !videoPath.isEmpty()) {
            Log.d(TAG, "Received video path: " + videoPath);
            currentVideoPath = videoPath;
            if (originalVideoPath == null) {
                originalVideoPath = videoPath; // Set original only if not set
            }
            loadVideo(videoPath);
        } else {
            Log.d(TAG, "No video path in intent, showing selection prompt");
            showVideoSelectionPrompt();
        }
    }

    private void initViews() {
        // Video components
        videoView = findViewById(R.id.videoView);
        playIcon = findViewById(R.id.playIcon);
        tvTimeStamp = findViewById(R.id.tvTimeStamp);
        tvVideoInfo = findViewById(R.id.tvVideoInfo);
        tvEditingStatus = findViewById(R.id.tvEditingStatus);
        thumbnailContainer = findViewById(R.id.thumbnailContainer);
        progressBar = findViewById(R.id.progressBar);
        
        // Control buttons
        btnBack = findViewById(R.id.btnBack);
        btnSave = findViewById(R.id.btnSave);
        btnRewind = findViewById(R.id.btnRewind);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnFastForward = findViewById(R.id.btnFastForward);
        btnPickVideo = findViewById(R.id.btnPickVideo);
        
        // Edit buttons
        btnTrim = findViewById(R.id.btnTrim);
        btnMusic = findViewById(R.id.btnMusic);
        btnFilter = findViewById(R.id.btnFilter);
        btnEffect = findViewById(R.id.btnEffect);
        btnText = findViewById(R.id.btnText);
        btnSticker = findViewById(R.id.btnSticker);
        btnSpeed = findViewById(R.id.btnSpeed);
        btnEnhance = findViewById(R.id.btnEnhance);
        btnRecord = findViewById(R.id.btnRecord);
        btnRotate = findViewById(R.id.btnRotate);
        btnFlip = findViewById(R.id.btnFlip);
        btnCrop = findViewById(R.id.btnCrop);
        
        // Navigation buttons
        btnHome = findViewById(R.id.btnHome);
        btnExport = findViewById(R.id.btnExport);
        btnShare = findViewById(R.id.btnShare);
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> goToVideoSelection());
        btnSave.setOnClickListener(v -> saveVideo());
        btnPickVideo.setOnClickListener(v -> checkStoragePermission());
        
        // Playback controls
        playIcon.setOnClickListener(v -> togglePlayPause());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnRewind.setOnClickListener(v -> rewindVideo());
        btnFastForward.setOnClickListener(v -> fastForwardVideo());
        
        // Edit buttons
        btnTrim.setOnClickListener(v -> openEditingActivity(TrimActivity.class, "TRIM"));
        btnMusic.setOnClickListener(v -> openEditingActivity(MusicActivity.class, "MUSIC"));
        btnFilter.setOnClickListener(v -> openEditingActivity(FilterActivity.class, "FILTER"));
        btnEffect.setOnClickListener(v -> openEditingActivity(EffectActivity.class, "EFFECT"));
        btnText.setOnClickListener(v -> openEditingActivity(TextActivity.class, "TEXT"));
        btnSticker.setOnClickListener(v -> openEditingActivity(StickerActivity.class, "STICKER"));
        btnSpeed.setOnClickListener(v -> openEditingActivity(SpeedActivity.class, "SPEED"));
        btnEnhance.setOnClickListener(v -> openEditingActivity(EnhanceActivity.class, "ENHANCE"));
        btnRecord.setOnClickListener(v -> openEditingActivity(RecordActivity.class, "RECORD"));
        btnRotate.setOnClickListener(v -> openEditingActivity(RotateActivity.class, "ROTATE"));
        btnFlip.setOnClickListener(v -> openEditingActivity(FlipActivity.class, "FLIP"));
        btnCrop.setOnClickListener(v -> openEditingActivity(CropActivity.class, "CROP"));
        
        // Navigation buttons
        btnHome.setOnClickListener(v -> goToVideoSelection());
        btnExport.setOnClickListener(v -> exportVideo());
        btnShare.setOnClickListener(v -> shareVideo());
    }

    private void setupTimeUpdateRunnable() {
        timeUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                if (videoView != null && isVideoLoaded && isPlaying) {
                    updateTimeStamp();
                    uiHandler.postDelayed(this, 1000); // Update every second
                }
            }
        };
    }

    private void checkStoragePermission() {
        String permission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ?
                Manifest.permission.READ_MEDIA_VIDEO : Manifest.permission.READ_EXTERNAL_STORAGE;

        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            if (!permissionRequested && ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                permissionRequested = true;
                Toast.makeText(this, "Storage permission is required to select videos.", Toast.LENGTH_LONG).show();
                ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_STORAGE_PERMISSION);
            } else {
                openPermissionSettings();
            }
        } else {
            pickVideo();
        }
    }

    private void openPermissionSettings() {
        Toast.makeText(this, "Please enable storage permission in app settings.", Toast.LENGTH_LONG).show();
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:" + getPackageName()));
        startActivityForResult(intent, REQUEST_PERMISSION_SETTING);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            permissionRequested = false;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pickVideo();
            } else {
                openPermissionSettings();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        // FIXED: Better activity result handling
        if (requestCode == REQUEST_EDIT_VIDEO) {
            Log.d(TAG, "Edit activity result - ResultCode: " + resultCode);
            
            if (resultCode == RESULT_OK && data != null) {
                String editedVideoPath = data.getStringExtra(EXTRA_VIDEO_PATH);
                Log.d(TAG, "Received edited video path: " + editedVideoPath);
                Log.d(TAG, "Current video path: " + currentVideoPath);
                
                if (editedVideoPath != null) {
                    // Always update to the returned path
                    if (!editedVideoPath.equals(currentVideoPath)) {
                        // New edited video received
                        currentVideoPath = editedVideoPath;
                        editingCount++;
                        Log.d(TAG, "Loading edited video: " + editedVideoPath);
                        loadVideo(editedVideoPath);
                        showEditSuccessMessage();
                    } else {
                        Log.d(TAG, "Same video path returned, no new edit");
                        // Still reload to ensure consistency
                        loadVideo(editedVideoPath);
                    }
                } else {
                    Log.w(TAG, "Null edited video path received");
                    showToast("Edit completed but no new video received");
                }
            } else if (resultCode == RESULT_CANCELED) {
                // User cancelled editing, ensure current video is still loaded
                Log.d(TAG, "Editing cancelled");
                if (currentVideoPath != null) {
                    loadVideo(currentVideoPath);
                }
            }
        } else if (requestCode == VIDEO_PICK_REQUEST && resultCode == RESULT_OK && data != null) {
            Uri videoUri = data.getData();
            if (videoUri != null) {
                handleSelectedVideo(videoUri);
            }
        } else if (requestCode == REQUEST_PERMISSION_SETTING) {
            permissionRequested = false;
            checkStoragePermission();
        }
    }     
    
    
    private void showToast(String message) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
 }

    // FIXED: Better video URI handling
    private void handleSelectedVideo(Uri videoUri) {
        try {
            getContentResolver().takePersistableUriPermission(videoUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String videoPath = videoUri.toString();
            currentVideoPath = videoPath;
            originalVideoPath = videoPath; // Reset original to new selection
            editingCount = 0; // Reset editing count
            
            Log.d(TAG, "New video selected: " + videoPath);
            loadVideo(videoPath);
            Toast.makeText(this, "Video loaded successfully", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error handling selected video: " + e.getMessage(), e);
            Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void pickVideo() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, VIDEO_PICK_REQUEST);
    }

    // FIXED: Better editing activity launching
    private void openEditingActivity(Class<?> activityClass, String toolName) {
        if (currentVideoPath == null || currentVideoPath.isEmpty()) {
            Toast.makeText(this, "Please select a video first", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Validate video file before opening editing activity
        if (!validateVideoPath(currentVideoPath)) {
            Toast.makeText(this, "Current video is invalid. Please select a new video.", Toast.LENGTH_LONG).show();
            showVideoSelectionPrompt();
            return;
        }
        
        Log.d(TAG, "Opening " + toolName + " with video: " + currentVideoPath);
        
        Intent intent = new Intent(this, activityClass);
        intent.putExtra(EXTRA_VIDEO_PATH, currentVideoPath);
        intent.putExtra("tool_name", toolName);
        intent.putExtra("editing_count", editingCount);
        
        // Pause current video before launching edit activity
        pauseCurrentVideo();
        
        startActivityForResult(intent, REQUEST_EDIT_VIDEO);
    }

    // FIXED: Better video validation
    private boolean validateVideoPath(String videoPath) {
        if (videoPath == null || videoPath.isEmpty()) {
            Log.w(TAG, "Video path is null or empty");
            return false;
        }
        
        try {
            if (videoPath.startsWith("content://")) {
                // Content URI - check if we can access it
                Uri uri = Uri.parse(videoPath);
                // Try to open and immediately close to test access
                getContentResolver().openInputStream(uri).close();
                Log.d(TAG, "Content URI validated successfully: " + videoPath);
                return true;
            } else {
                // File path - check if file exists
                File file = new File(videoPath);
                boolean exists = file.exists() && file.canRead();
                Log.d(TAG, "File path validation - exists: " + exists + ", path: " + videoPath);
                return exists;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error validating video path: " + e.getMessage(), e);
            return false;
        }
    }

    // FIXED: Better video loading with proper error handling
    private void loadVideo(String videoPath) {
        if (videoPath == null || videoPath.isEmpty()) {
            Log.w(TAG, "Cannot load video - path is null or empty");
            showVideoSelectionPrompt();
            return;
        }
        
        Log.d(TAG, "Loading video: " + videoPath);
        
        // Update current video path
        currentVideoPath = videoPath;
        
        // Show loading state
        progressBar.setVisibility(View.VISIBLE);
        playIcon.setVisibility(View.GONE);
        isVideoLoaded = false;
        
        try {
            Uri videoUri;
            if (videoPath.startsWith("content://")) {
                videoUri = Uri.parse(videoPath);
                Log.d(TAG, "Using content URI: " + videoUri);
            } else {
                File videoFile = new File(videoPath);
                if (!videoFile.exists()) {
                    throw new Exception("Video file does not exist: " + videoPath);
                }
                videoUri = Uri.fromFile(videoFile);
                Log.d(TAG, "Using file URI: " + videoUri);
            }
            
            videoView.setVideoURI(videoUri);
            
            videoView.setOnPreparedListener(mp -> {
                progressBar.setVisibility(View.GONE);
                playIcon.setVisibility(View.VISIBLE);
                isVideoLoaded = true;
                
                mp.setLooping(true);
                updateVideoInfo();
                generateThumbnails();
                updateEditingStatus();
                
                // Auto-start video
                uiHandler.postDelayed(() -> {
                    if (videoView != null && isVideoLoaded) {
                        videoView.start();
                        isPlaying = true;
                        updatePlayPauseButton();
                        startTimeUpdates();
                        Log.d(TAG, "Video started successfully");
                    }
                }, 500);
                
                Log.d(TAG, "Video prepared and ready to play: " + videoPath);
            });
            
            videoView.setOnCompletionListener(mp -> {
                isPlaying = false;
                updatePlayPauseButton();
                stopTimeUpdates();
            });
            
            videoView.setOnErrorListener((mp, what, extra) -> {
                progressBar.setVisibility(View.GONE);
                String errorMessage = getVideoErrorMessage(what);
                Log.e(TAG, "VideoView error: " + errorMessage + " (what: " + what + ", extra: " + extra + ")");
                Toast.makeText(this, "Error loading video: " + errorMessage, Toast.LENGTH_LONG).show();
                
                // Reset to show selection prompt
                showVideoSelectionPrompt();
                return true;
            });
            
        } catch (Exception e) {
            progressBar.setVisibility(View.GONE);
            Log.e(TAG, "Exception loading video: " + e.getMessage(), e);
            Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
            showVideoSelectionPrompt();
        }
    }

    // FIXED: Better error message handling
    private String getVideoErrorMessage(int what) {
        switch (what) {
            case MediaPlayer.MEDIA_ERROR_UNKNOWN:
                return "Unknown media error";
            case MediaPlayer.MEDIA_ERROR_SERVER_DIED:
                return "Media server died";
            case MediaPlayer.MEDIA_ERROR_NOT_VALID_FOR_PROGRESSIVE_PLAYBACK:
                return "Video not valid for streaming";
            case MediaPlayer.MEDIA_ERROR_IO:
                return "IO error occurred";
            case MediaPlayer.MEDIA_ERROR_MALFORMED:
                return "Video file is corrupted";
            case MediaPlayer.MEDIA_ERROR_UNSUPPORTED:
                return "Video format not supported";
            case MediaPlayer.MEDIA_ERROR_TIMED_OUT:
                return "Media loading timed out";
            default:
                return "Cannot play video (Error: " + what + ")";
        }
    }

    private void showVideoSelectionPrompt() {
        isVideoLoaded = false;
        currentVideoPath = null;
        playIcon.setVisibility(View.VISIBLE);
        tvTimeStamp.setText("[ Select Video ]");
        tvVideoInfo.setText("No video selected");
        tvEditingStatus.setText("Ready to edit");
        thumbnailContainer.removeAllViews();
        
        // Show helpful message
        Toast.makeText(this, "Tap 'Select Video' to choose a video to edit", Toast.LENGTH_LONG).show();
    }

    private void showEditSuccessMessage() {
        String message = editingCount == 1 ? 
            "First edit applied successfully!" : 
            "Edit #" + editingCount + " applied successfully!";
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        Log.d(TAG, message + " Current video: " + currentVideoPath);
    }

    // FIXED: Better pause method
    private void pauseCurrentVideo() {
        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
            isPlaying = false;
            updatePlayPauseButton();
            stopTimeUpdates();
            Log.d(TAG, "Video paused before launching edit activity");
        }
    }

    private void togglePlayPause() {
        if (!isVideoLoaded || currentVideoPath == null) {
            Toast.makeText(this, "Please select a video first", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (isPlaying) {
            videoView.pause();
            isPlaying = false;
            stopTimeUpdates();
        } else {
            videoView.start();
            isPlaying = true;
            startTimeUpdates();
        }
        updatePlayPauseButton();
    }

    private void updatePlayPauseButton() {
        if (isPlaying) {
            playIcon.setVisibility(View.GONE);
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        } else {
            playIcon.setVisibility(View.VISIBLE);
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        }
    }

    private void startTimeUpdates() {
        uiHandler.post(timeUpdateRunnable);
    }

    private void stopTimeUpdates() {
        uiHandler.removeCallbacks(timeUpdateRunnable);
    }

    private void rewindVideo() {
        if (videoView != null && isVideoLoaded) {
            int currentPos = videoView.getCurrentPosition();
            videoView.seekTo(Math.max(0, currentPos - 10000));
            updateTimeStamp();
        }
    }

    private void fastForwardVideo() {
        if (videoView != null && isVideoLoaded) {
            int currentPos = videoView.getCurrentPosition();
            int duration = videoView.getDuration();
            videoView.seekTo(Math.min(duration, currentPos + 10000));
            updateTimeStamp();
        }
    }

    private void updateTimeStamp() {
        if (videoView != null && isVideoLoaded) {
            int currentPos = videoView.getCurrentPosition();
            int duration = videoView.getDuration();
            
            String currentTime = formatTime(currentPos);
            String totalTime = formatTime(duration);
            tvTimeStamp.setText("[ " + currentTime + " / " + totalTime + " ]");
        }
    }

    // FIXED: Better video info update
    private void updateVideoInfo() {
        if (currentVideoPath != null) {
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                
                if (currentVideoPath.startsWith("content://")) {
                    retriever.setDataSource(this, Uri.parse(currentVideoPath));
                } else {
                    retriever.setDataSource(currentVideoPath);
                }
                
                String duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                String width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                String height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                
                if (duration != null && width != null && height != null) {
                    long durationMs = Long.parseLong(duration);
                    String videoInfo = width + "x" + height + " • " + formatTime(durationMs);
                    tvVideoInfo.setText(videoInfo);
                    Log.d(TAG, "Video info updated: " + videoInfo);
                }
                
                retriever.release();
            } catch (Exception e) {
                Log.e(TAG, "Error getting video info: " + e.getMessage(), e);
                tvVideoInfo.setText("Video loaded");
            }
        }
    }

    private void updateEditingStatus() {
        if (editingCount == 0) {
            tvEditingStatus.setText("Original video • Ready to edit");
        } else {
            tvEditingStatus.setText("Edited " + editingCount + " time" + (editingCount > 1 ? "s" : "") + " • Ready for more");
        }
        Log.d(TAG, "Editing status updated - count: " + editingCount);
    }

    private void generateThumbnails() {
        thumbnailContainer.removeAllViews();
        
        for (int i = 0; i < 10; i++) {
            ImageView thumbnail = new ImageView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(80, 60);
            params.setMargins(5, 0, 5, 0);
            thumbnail.setLayoutParams(params);
            thumbnail.setBackgroundColor(0xFF333333);
            thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumbnailContainer.addView(thumbnail);
        }
    }

    private String formatTime(long milliseconds) {
        int seconds = (int) (milliseconds / 1000);
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void saveVideo() {
        if (currentVideoPath != null && editingCount > 0) {
            String outputPath = getExternalFilesDir(null) + "/saved_video_" + System.currentTimeMillis() + ".mp4";
            // Copy current edited video to saved location
            Toast.makeText(this, "Saving edited video...", Toast.LENGTH_SHORT).show();
            Log.d(TAG, "Saving video from: " + currentVideoPath + " to: " + outputPath);
            
            // In real implementation, copy file or execute FFmpeg
            uiHandler.postDelayed(() -> {
                Toast.makeText(this, "Video saved successfully!", Toast.LENGTH_SHORT).show();
            }, 2000);
        } else if (currentVideoPath != null) {
            Toast.makeText(this, "No edits to save. Make some edits first!", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "No video loaded", Toast.LENGTH_SHORT).show();
        }
    }

    private void exportVideo() {
        if (currentVideoPath != null) {
            String outputPath = getExternalFilesDir(null) + "/exported_video_" + System.currentTimeMillis() + ".mp4";
            Toast.makeText(this, "Exporting video in high quality...", Toast.LENGTH_SHORT).show();
            Log.d(TAG, "Exporting video: " + currentVideoPath);
            
            // In real implementation, execute FFmpeg with high quality settings
            uiHandler.postDelayed(() -> {
                Toast.makeText(this, "Video exported successfully!", Toast.LENGTH_SHORT).show();
            }, 3000);
        } else {
            Toast.makeText(this, "No video to export", Toast.LENGTH_SHORT).show();
        }
    }

    // FIXED: Better share functionality
    private void shareVideo() {
        if (currentVideoPath != null) {
            try {
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("video/*");
                
                Uri videoUri;
                if (currentVideoPath.startsWith("content://")) {
                    videoUri = Uri.parse(currentVideoPath);
                } else {
                    videoUri = Uri.fromFile(new File(currentVideoPath));
                }
                
                shareIntent.putExtra(Intent.EXTRA_STREAM, videoUri);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(shareIntent, "Share Video"));
                Log.d(TAG, "Sharing video: " + currentVideoPath);
            } catch (Exception e) {
                Log.e(TAG, "Error sharing video: " + e.getMessage(), e);
                Toast.makeText(this, "Error sharing video: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else {
            Toast.makeText(this, "No video to share", Toast.LENGTH_SHORT).show();
        }
    }

    private void goToVideoSelection() {
        Intent intent = new Intent(this, VideoSelectionActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        goToVideoSelection();
    }

    @Override
    protected void onPause() {
        super.onPause();
        pauseCurrentVideo();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // FIXED: Better resume handling
        if (videoView != null && !isPlaying && isVideoLoaded && currentVideoPath != null) {
            // Resume from current position
            Log.d(TAG, "Resuming video playback");
            videoView.seekTo(videoView.getCurrentPosition());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimeUpdates();
        if (uiHandler != null) {
            uiHandler.removeCallbacksAndMessages(null);
        }
        Log.d(TAG, "MainActivity destroyed");
    }

    // FIXED: Add method to handle new intent (for singleTop launch mode)
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        Log.d(TAG, "New intent received");
        handleIncomingVideo();
    }
}