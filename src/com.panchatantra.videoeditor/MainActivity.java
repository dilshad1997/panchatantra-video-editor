package com.panchatantra.videoeditor;



import android.widget.VideoView;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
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
import android.media.MediaPlayer;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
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
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.channels.FileChannel;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    public static final int REQUEST_EDIT_VIDEO = 100;
    public static final String EXTRA_VIDEO_PATH = "video_path";
    private static final int VIDEO_PICK_REQUEST = 101;
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_PERMISSION_SETTING = 101;
    private static final String TAG = "MainActivity";
    
    private VideoView videoView;
    private ImageView playIcon;
    private TextView tvTimeStamp, tvVideoInfo, tvEditingStatus;
    private LinearLayout thumbnailContainer;
    private ProgressBar progressBar;
    private Button btnTrim, btnMusic, btnFilter, btnEffect;
    private Button btnText, btnSticker, btnSpeed, btnEnhance;
    private Button btnRecord, btnRotate, btnFlip, btnCrop;
    private ImageButton btnBack, btnRewind, btnPlayPause, btnFastForward;
    private Button btnSave, btnPickVideo;
    private ImageButton btnHome, btnExport, btnShare;
    
    private String currentVideoPath;
    private String originalVideoPath;
    private boolean isPlaying = false;
    private boolean isVideoLoaded = false;
    private boolean permissionRequested = false;
    private int editingCount = 0;
    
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
        
        handleIncomingVideo();
    }

    // 🔧 IMPROVED: Better video handling in MainActivity.java
private void handleIncomingVideo() {
    String videoPath = getIntent().getStringExtra(EXTRA_VIDEO_PATH);
    
    if (videoPath != null && !videoPath.isEmpty()) {
        Log.d(TAG, "✅ Received video path from intent: " + videoPath);
        
        // Show loading message immediately
        Toast.makeText(this, "Loading video...", Toast.LENGTH_SHORT).show();
        progressBar.setVisibility(View.VISIBLE);
        
        // Validate and load video in background thread to avoid ANR
        new Thread(() -> {
            boolean isValid = false;
            
            try {
                // Validate the video path
                if (videoPath.startsWith("content://")) {
                    Uri uri = Uri.parse(videoPath);
                    try (java.io.InputStream stream = getContentResolver().openInputStream(uri)) {
                        if (stream != null) {
                            // Try to read some bytes to ensure it's accessible
                            byte[] buffer = new byte[1024];
                            int bytesRead = stream.read(buffer);
                            isValid = bytesRead > 0;
                            Log.d(TAG, "✅ Content URI validation successful, bytes read: " + bytesRead);
                        }
                    }
                } else {
                    java.io.File file = new java.io.File(videoPath);
                    isValid = file.exists() && file.canRead() && file.length() > 0;
                    Log.d(TAG, "✅ File path validation: exists=" + file.exists() + 
                              ", readable=" + file.canRead() + ", size=" + file.length());
                }
            } catch (Exception e) {
                Log.e(TAG, "❌ Video validation failed: " + e.getMessage(), e);
                isValid = false;
            }
            
            final boolean finalIsValid = isValid;
            
            // Update UI on main thread
            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                
                if (finalIsValid) {
                    Log.d(TAG, "✅ Video validation successful, proceeding to load");
                    setCurrentVideoPath(videoPath);
                    if (originalVideoPath == null) {
                        originalVideoPath = videoPath;
                    }
                    
                    // Add small delay to ensure UI is ready
                    uiHandler.postDelayed(() -> {
                        loadVideo(videoPath);
                    }, 200);
                } else {
                    Log.e(TAG, "❌ Video validation failed, showing selection prompt");
                    Toast.makeText(this, "Invalid video file. Please select another video.", Toast.LENGTH_LONG).show();
                    
                    // Delay showing selection prompt to avoid immediate UI conflicts
                    uiHandler.postDelayed(() -> {
                        showVideoSelectionPrompt();
                    }, 1000);
                }
            });
        }).start();
        
    } else {
        Log.d(TAG, "No video path in intent, showing selection prompt");
        showVideoSelectionPrompt();
    }
}

// 🔧 IMPROVED: Better video selection prompt
private void showVideoSelectionPrompt() {
    Log.d(TAG, "Showing video selection prompt");
    
    try {
        isVideoLoaded = false;
        setCurrentVideoPath(null);
        editingCount = 0;
        
        // Stop any existing video playback
        if (videoView != null) {
            try {
                videoView.stopPlayback();
            } catch (Exception e) {
                Log.w(TAG, "Error stopping video: " + e.getMessage());
            }
        }
        
        // Reset UI state
        progressBar.setVisibility(View.GONE);
        playIcon.setVisibility(View.VISIBLE);
        tvTimeStamp.setText("[ Select Video ]");
        tvVideoInfo.setText("No video selected");
        tvEditingStatus.setText("Ready to edit");
        
        // Clear thumbnails
        if (thumbnailContainer != null) {
            thumbnailContainer.removeAllViews();
        }
        
        // Show message to user
        Toast.makeText(this, "Tap 'Select Video' to choose a video to edit", Toast.LENGTH_LONG).show();
        
    } catch (Exception e) {
        Log.e(TAG, "Error in showVideoSelectionPrompt: " + e.getMessage(), e);
    }
}

// 🔧 IMPROVED: Better video loading with timeout protection
private void loadVideo(String videoPath) {
    if (videoPath == null || videoPath.isEmpty()) {
        Log.w(TAG, "Cannot load video - path is null or empty");
        showVideoSelectionPrompt();
        return;
    }
    
    Log.d(TAG, "🎬 Starting to load video: " + videoPath);
    
    // Update current video path
    setCurrentVideoPath(videoPath);
    
    // Show loading state
    progressBar.setVisibility(View.VISIBLE);
    playIcon.setVisibility(View.GONE);
    isVideoLoaded = false;
    
    // Stop any existing playback
    try {
        if (videoView != null) {
            videoView.stopPlayback();
        }
    } catch (Exception e) {
        Log.w(TAG, "Error stopping previous playback: " + e.getMessage());
    }
    
    try {
        Uri videoUri;
        if (videoPath.startsWith("content://")) {
            videoUri = Uri.parse(videoPath);
            Log.d(TAG, "Using content URI: " + videoUri);
        } else {
            java.io.File videoFile = new java.io.File(videoPath);
            if (!videoFile.exists()) {
                throw new Exception("Video file does not exist: " + videoPath);
            }
            videoUri = Uri.fromFile(videoFile);
            Log.d(TAG, "Using file URI: " + videoUri);
        }
        
        // Set timeout handler to avoid infinite loading
        Runnable timeoutRunnable = () -> {
            Log.e(TAG, "⏰ Video loading timeout after 10 seconds");
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, "Video loading timed out. Please try another video.", Toast.LENGTH_LONG).show();
            showVideoSelectionPrompt();
        };
        uiHandler.postDelayed(timeoutRunnable, 10000); // 10 second timeout
        
        videoView.setVideoURI(videoUri);
        
        videoView.setOnPreparedListener(mp -> {
            try {
                // Cancel timeout
                uiHandler.removeCallbacks(timeoutRunnable);
                
                progressBar.setVisibility(View.GONE);
                playIcon.setVisibility(View.VISIBLE);
                isVideoLoaded = true;
                
                mp.setLooping(true);
                
                // Update UI
                updateVideoInfo();
                generateThumbnails();
                updateEditingStatus();
                
                Log.d(TAG, "✅ Video prepared successfully");
                Toast.makeText(this, "Video loaded successfully!", Toast.LENGTH_SHORT).show();
                
                // Auto-start video after a short delay
                uiHandler.postDelayed(() -> {
                    try {
                        if (videoView != null && isVideoLoaded && currentVideoPath != null && 
                            currentVideoPath.equals(videoPath)) { // Check if path hasn't changed
                            videoView.start();
                            isPlaying = true;
                            updatePlayPauseButton();
                            startTimeUpdates();
                            Log.d(TAG, "✅ Video started successfully");
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error starting video: " + e.getMessage(), e);
                    }
                }, 300);
                
            } catch (Exception e) {
                Log.e(TAG, "Error in onPreparedListener: " + e.getMessage(), e);
                progressBar.setVisibility(View.GONE);
                Toast.makeText(this, "Error preparing video", Toast.LENGTH_LONG).show();
                showVideoSelectionPrompt();
            }
        });
        
        videoView.setOnCompletionListener(mp -> {
            try {
                isPlaying = false;
                updatePlayPauseButton();
                stopTimeUpdates();
            } catch (Exception e) {
                Log.e(TAG, "Error in onCompletionListener: " + e.getMessage());
            }
        });
        
        videoView.setOnErrorListener((mp, what, extra) -> {
            try {
                // Cancel timeout
                uiHandler.removeCallbacks(timeoutRunnable);
                
                progressBar.setVisibility(View.GONE);
                String errorMessage = getVideoErrorMessage(what);
                Log.e(TAG, "❌ VideoView error: " + errorMessage + " (what: " + what + ", extra: " + extra + ")");
                Log.e(TAG, "Failed video path: " + videoPath);
                
                Toast.makeText(this, "Cannot play this video: " + errorMessage, Toast.LENGTH_LONG).show();
                
                // Try to recover with original video if this isn't the original
                if (!videoPath.equals(originalVideoPath) && originalVideoPath != null) {
                    Log.d(TAG, "🔄 Attempting to recover with original video");
                    uiHandler.postDelayed(() -> {
                        setCurrentVideoPath(originalVideoPath);
                        loadVideo(originalVideoPath);
                    }, 1500);
                } else {
                    uiHandler.postDelayed(() -> {
                        showVideoSelectionPrompt();
                    }, 2000);
                }
                return true;
                
            } catch (Exception e) {
                Log.e(TAG, "Error in onErrorListener: " + e.getMessage(), e);
                showVideoSelectionPrompt();
                return true;
            }
        });
        
    } catch (Exception e) {
        progressBar.setVisibility(View.GONE);
        Log.e(TAG, "❌ Exception loading video: " + e.getMessage(), e);
        Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
        
        // Try to recover with original video
        if (!videoPath.equals(originalVideoPath) && originalVideoPath != null) {
            Log.d(TAG, "🔄 Attempting to recover with original video");
            uiHandler.postDelayed(() -> {
                setCurrentVideoPath(originalVideoPath);
                loadVideo(originalVideoPath);
            }, 1500);
        } else {
            uiHandler.postDelayed(() -> {
                showVideoSelectionPrompt();
            }, 2000);
        }
    }
}

    private void setCurrentVideoPath(String path) {
        currentVideoPath = path;
        Log.d(TAG, "Current video path updated to: " + currentVideoPath);
    }

    private void initViews() {
        videoView = findViewById(R.id.videoView);
        playIcon = findViewById(R.id.playIcon);
        tvTimeStamp = findViewById(R.id.tvTimeStamp);
        tvVideoInfo = findViewById(R.id.tvVideoInfo);
        tvEditingStatus = findViewById(R.id.tvEditingStatus);
        thumbnailContainer = findViewById(R.id.thumbnailContainer);
        progressBar = findViewById(R.id.progressBar);
        btnBack = findViewById(R.id.btnBack);
        btnSave = findViewById(R.id.btnSave);
        btnRewind = findViewById(R.id.btnRewind);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnFastForward = findViewById(R.id.btnFastForward);
        btnPickVideo = findViewById(R.id.btnPickVideo);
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
        btnHome = findViewById(R.id.btnHome);
        btnExport = findViewById(R.id.btnExport);
        btnShare = findViewById(R.id.btnShare);

        if (videoView == null || playIcon == null || tvTimeStamp == null || tvVideoInfo == null ||
                tvEditingStatus == null || thumbnailContainer == null || progressBar == null ||
                btnBack == null || btnSave == null || btnRewind == null || btnPlayPause == null ||
                btnFastForward == null || btnPickVideo == null || btnTrim == null || btnMusic == null ||
                btnFilter == null || btnEffect == null || btnText == null || btnSticker == null ||
                btnSpeed == null || btnEnhance == null || btnRecord == null || btnRotate == null ||
                btnFlip == null || btnCrop == null || btnHome == null || btnExport == null || btnShare == null) {
            Log.e(TAG, "Required views not found in layout");
            Toast.makeText(this, "Error: Invalid layout configuration", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> goToVideoSelection());
        btnSave.setOnClickListener(v -> saveVideo());
        btnPickVideo.setOnClickListener(v -> checkStoragePermission());
        playIcon.setOnClickListener(v -> togglePlayPause());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnRewind.setOnClickListener(v -> rewindVideo());
        btnFastForward.setOnClickListener(v -> fastForwardVideo());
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
                    uiHandler.postDelayed(this, 1000);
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
                new AlertDialog.Builder(this)
                        .setMessage("Storage permission is required to select videos.")
                        .setPositiveButton("Grant", (dialog, which) -> {
                            ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_STORAGE_PERMISSION);
                        })
                        .setNegativeButton("Cancel", (dialog, which) -> showVideoSelectionPrompt())
                        .show();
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
        
        if (requestCode == REQUEST_EDIT_VIDEO) {
            Log.d(TAG, "Edit activity result - ResultCode: " + resultCode);
            
            if (resultCode == RESULT_OK && data != null) {
                String editedVideoPath = data.getStringExtra(EXTRA_VIDEO_PATH);
                Log.d(TAG, "Received edited video path: " + editedVideoPath);
                
                if (editedVideoPath != null && validateVideoPath(editedVideoPath)) {
                    String previousPath = currentVideoPath;
                    setCurrentVideoPath(editedVideoPath);
                    editingCount++;
                    
                    Log.d(TAG, "Loading edited video: " + editedVideoPath);
                    loadVideo(editedVideoPath);
                    showEditSuccessMessage();
                    
                    cleanupTempFile(previousPath);
                } else {
                    Log.w(TAG, "Invalid edited video path received, keeping current video");
                    if (currentVideoPath != null) {
                        loadVideo(currentVideoPath);
                    }
                    Toast.makeText(this, "Edit may not have been applied properly", Toast.LENGTH_SHORT).show();
                }
            } else if (resultCode == RESULT_CANCELED) {
                Log.d(TAG, "Editing cancelled, reloading current video");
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

    private void cleanupTempFile(String filePath) {
        if (filePath != null && !filePath.equals(originalVideoPath) && 
            !filePath.startsWith("content://") && filePath.contains("temp_")) {
            try {
                File tempFile = new File(filePath);
                if (tempFile.exists() && tempFile.delete()) {
                    Log.d(TAG, "Cleaned up temp file: " + filePath);
                }
            } catch (Exception e) {
                Log.w(TAG, "Could not clean up temp file: " + filePath, e);
            }
        }
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void handleSelectedVideo(Uri videoUri) {
        try {
            getContentResolver().takePersistableUriPermission(videoUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String videoPath = videoUri.toString();
            setCurrentVideoPath(videoPath);
            originalVideoPath = videoPath;
            editingCount = 0;
            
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

    private void openEditingActivity(Class<?> activityClass, String toolName) {
        if (currentVideoPath == null || currentVideoPath.isEmpty()) {
            Toast.makeText(this, "Please select a video first", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (!validateVideoPath(currentVideoPath)) {
            Log.e(TAG, "Current video path is invalid: " + currentVideoPath);
            Toast.makeText(this, "Current video is no longer available. Please select a new video.", Toast.LENGTH_LONG).show();
            showVideoSelectionPrompt();
            return;
        }
        
        Log.d(TAG, "Opening " + toolName + " with video: " + currentVideoPath);
        
        Intent intent = new Intent(this, activityClass);
        intent.putExtra(EXTRA_VIDEO_PATH, currentVideoPath);
        intent.putExtra("tool_name", toolName);
        intent.putExtra("editing_count", editingCount);
        
        pauseCurrentVideo();
        startActivityForResult(intent, REQUEST_EDIT_VIDEO);
    }

    private boolean validateVideoPath(String videoPath) {
    if (videoPath == null || videoPath.isEmpty()) {
        Log.w(TAG, "Video path is null or empty");
        return false;
    }

    try {
        if (videoPath.startsWith("content://")) {
            Uri uri = Uri.parse(videoPath);
            try (java.io.InputStream stream = getContentResolver().openInputStream(uri)) {
                if (stream != null) {
                    Log.d(TAG, "Content URI validated successfully: " + videoPath);
                    return true;
                }
            }
            // 👇 Agar stream null ho gaya toh yahan return false karna hoga
            return false;
        } else {
            File file = new File(videoPath);
            boolean exists = file.exists() && file.canRead() && file.length() > 0;
            Log.d(TAG, "File path validation - exists: " + exists + ", readable: " 
                    + file.canRead() + ", size: " + file.length() + ", path: " + videoPath);
            return exists;
        }
    } catch (Exception e) {
        Log.e(TAG, "Error validating video path: " + e.getMessage(), e);
        return false;
    }
}

    // Fixed loadVideo method in MainActivity.java
private void loadVideo(String videoPath) {
    if (videoPath == null || videoPath.isEmpty()) {
        Log.w(TAG, "Cannot load video - path is null or empty");
        showVideoSelectionPrompt();
        return;
    }
    
    // First validate the video path
    if (!validateVideoPath(videoPath)) {
        Log.e(TAG, "Video path validation failed for: " + videoPath);
        Toast.makeText(this, "Video file is no longer available", Toast.LENGTH_LONG).show();
        showVideoSelectionPrompt();
        return;
    }
    
    Log.d(TAG, "Loading video: " + videoPath);
    
    // Update current video path only after validation
    setCurrentVideoPath(videoPath);
    
    // Show loading state
    progressBar.setVisibility(View.VISIBLE);
    playIcon.setVisibility(View.GONE);
    isVideoLoaded = false;
    
    // Stop any existing playback
    try {
        if (videoView != null) {
            videoView.stopPlayback();
        }
    } catch (Exception e) {
        Log.w(TAG, "Error stopping previous playback: " + e.getMessage());
    }
    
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
            try {
                progressBar.setVisibility(View.GONE);
                playIcon.setVisibility(View.VISIBLE);
                isVideoLoaded = true;
                
                mp.setLooping(true);
                
                // Update UI
                updateVideoInfo();
                generateThumbnails();
                updateEditingStatus();
                
                // Auto-start video after a short delay
                uiHandler.postDelayed(() -> {
                    try {
                        if (videoView != null && isVideoLoaded && currentVideoPath != null && 
                            currentVideoPath.equals(videoPath)) { // Check if path hasn't changed
                            videoView.start();
                            isPlaying = true;
                            updatePlayPauseButton();
                            startTimeUpdates();
                            Log.d(TAG, "Video started successfully: " + videoPath);
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error starting video: " + e.getMessage(), e);
                    }
                }, 300);
                
                Log.d(TAG, "Video prepared and ready: " + videoPath);
                
            } catch (Exception e) {
                Log.e(TAG, "Error in onPreparedListener: " + e.getMessage(), e);
                progressBar.setVisibility(View.GONE);
                showVideoSelectionPrompt();
            }
        });
        
        videoView.setOnCompletionListener(mp -> {
            try {
                isPlaying = false;
                updatePlayPauseButton();
                stopTimeUpdates();
            } catch (Exception e) {
                Log.e(TAG, "Error in onCompletionListener: " + e.getMessage());
            }
        });
        
        videoView.setOnErrorListener((mp, what, extra) -> {
            try {
                progressBar.setVisibility(View.GONE);
                String errorMessage = getVideoErrorMessage(what);
                Log.e(TAG, "VideoView error: " + errorMessage + " (what: " + what + ", extra: " + extra + ")");
                Log.e(TAG, "Failed video path: " + videoPath);
                
                Toast.makeText(this, "Error loading video: " + errorMessage, Toast.LENGTH_LONG).show();
                
                // Try to recover with original video if this isn't the original
                if (!videoPath.equals(originalVideoPath) && originalVideoPath != null && 
                    validateVideoPath(originalVideoPath)) {
                    Log.d(TAG, "Attempting to recover with original video: " + originalVideoPath);
                    uiHandler.postDelayed(() -> {
                        setCurrentVideoPath(originalVideoPath);
                        loadVideo(originalVideoPath);
                    }, 1000);
                } else {
                    showVideoSelectionPrompt();
                }
                return true;
                
            } catch (Exception e) {
                Log.e(TAG, "Error in onErrorListener: " + e.getMessage(), e);
                showVideoSelectionPrompt();
                return true;
            }
        });
        
    } catch (Exception e) {
        progressBar.setVisibility(View.GONE);
        Log.e(TAG, "Exception loading video: " + e.getMessage(), e);
        Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
        
        // Try to recover with original video
        if (!videoPath.equals(originalVideoPath) && originalVideoPath != null && 
            validateVideoPath(originalVideoPath)) {
            Log.d(TAG, "Attempting to recover with original video: " + originalVideoPath);
            uiHandler.postDelayed(() -> {
                setCurrentVideoPath(originalVideoPath);
                loadVideo(originalVideoPath);
            }, 1000);
        } else {
            showVideoSelectionPrompt();
        }
    }
}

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
        setCurrentVideoPath(null);
        editingCount = 0;
        playIcon.setVisibility(View.VISIBLE);
        tvTimeStamp.setText("[ Select Video ]");
        tvVideoInfo.setText("No video selected");
        tvEditingStatus.setText("Ready to edit");
        thumbnailContainer.removeAllViews();
        
        Toast.makeText(this, "Tap 'Select Video' to choose a video to edit", Toast.LENGTH_LONG).show();
    }

    private void showEditSuccessMessage() {
        String message = editingCount == 1 ? 
            "First edit applied successfully!" : 
            "Edit #" + editingCount + " applied successfully!";
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        Log.d(TAG, message + " Current video: " + currentVideoPath);
    }

    private void pauseCurrentVideo() {
        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
            isPlaying = false;
            updatePlayPauseButton();
            stopTimeUpdates();
            Log.d(TAG, "Video paused");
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
        if (currentVideoPath == null) return;

        try {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            if (currentVideoPath.startsWith("content://")) {
                retriever.setDataSource(this, Uri.parse(currentVideoPath));
            } else {
                retriever.setDataSource(currentVideoPath);
            }

            String durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long durationMs = durationStr != null ? Long.parseLong(durationStr) : 0;
            long interval = durationMs / 10;

            for (int i = 0; i < 10; i++) {
                Bitmap thumbnail = retriever.getFrameAtTime(i * interval * 1000, MediaMetadataRetriever.OPTION_CLOSEST);
                if (thumbnail != null) {
                    ImageView imageView = new ImageView(this);
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(80, 60);
                    params.setMargins(5, 0, 5, 0);
                    imageView.setLayoutParams(params);
                    imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    imageView.setImageBitmap(thumbnail);
                    thumbnailContainer.addView(imageView);
                }
            }
            retriever.release();
        } catch (Exception e) {
            Log.e(TAG, "Error generating thumbnails: " + e.getMessage(), e);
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
    }

    private String formatTime(long milliseconds) {
        int seconds = (int) (milliseconds / 1000);
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void saveVideo() {
        if (currentVideoPath == null || editingCount == 0) {
            showToast(currentVideoPath == null ? "No video loaded" : "No edits to save");
            return;
        }

        String outputPath = getExternalFilesDir(null) + "/saved_video_" + System.currentTimeMillis() + ".mp4";
        progressBar.setVisibility(View.VISIBLE);
        Toast.makeText(this, "Saving edited video...", Toast.LENGTH_SHORT).show();
        Log.d(TAG, "Saving video from: " + currentVideoPath + " to: " + outputPath);

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                File inputFile = new File(currentVideoPath);
                File outputFile = new File(outputPath);
                if (!outputFile.getParentFile().exists()) {
                    outputFile.getParentFile().mkdirs();
                }
                copyFile(inputFile, outputFile);
                uiHandler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Video saved successfully!", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                uiHandler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Failed to save video: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void exportVideo() {
        if (currentVideoPath == null) {
            showToast("No video to export");
            return;
        }

        String outputPath = getExternalFilesDir(null) + "/exported_video_" + System.currentTimeMillis() + ".mp4";
        progressBar.setVisibility(View.VISIBLE);
        Toast.makeText(this, "Exporting video in high quality...", Toast.LENGTH_SHORT).show();
        Log.d(TAG, "Exporting video: " + currentVideoPath);

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                File inputFile = new File(currentVideoPath);
                File outputFile = new File(outputPath);
                if (!outputFile.getParentFile().exists()) {
                    outputFile.getParentFile().mkdirs();
                }
                copyFile(inputFile, outputFile);
                uiHandler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Video exported successfully!", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                uiHandler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Failed to export video: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void copyFile(File source, File dest) throws Exception {
        try (FileInputStream inStream = new FileInputStream(source);
             FileOutputStream outStream = new FileOutputStream(dest)) {
            FileChannel inChannel = inStream.getChannel();
            FileChannel outChannel = outStream.getChannel();
            inChannel.transferTo(0, inChannel.size(), outChannel);
        }
    }

    private void shareVideo() {
        if (currentVideoPath != null && validateVideoPath(currentVideoPath)) {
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
            Toast.makeText(this, "No valid video to share", Toast.LENGTH_SHORT).show();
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


    // 🔧 COMPLETE: Better lifecycle management in MainActivity.java

@Override
protected void onPause() {
    Log.d(TAG, "MainActivity onPause() - currentVideoPath: " + currentVideoPath);
    super.onPause();
    
    try {
        // Pause video and stop updates
        pauseCurrentVideo();
        
        // Stop background tasks
        stopTimeUpdates();
        
        // Remove any pending UI updates
        if (uiHandler != null) {
            uiHandler.removeCallbacks(timeUpdateRunnable);
        }
        
    } catch (Exception e) {
        Log.e(TAG, "Error in onPause: " + e.getMessage(), e);
    }
}

@Override
protected void onResume() {
    Log.d(TAG, "MainActivity onResume() - currentVideoPath: " + currentVideoPath + ", isVideoLoaded: " + isVideoLoaded);
    super.onResume();
    
    try {
        // Only resume if we have a valid video and it was loaded
        if (videoView != null && isVideoLoaded && currentVideoPath != null) {
            // Re-validate the video path before resuming
            if (validateVideoPath(currentVideoPath)) {
                Log.d(TAG, "Resuming video - seeking to current position");
                
                // Get current position before seeking
                int currentPosition = videoView.getCurrentPosition();
                Log.d(TAG, "Current video position: " + currentPosition);
                
                // Seek to current position to refresh the video
                videoView.seekTo(currentPosition);
                
                // Update UI state
                updatePlayPauseButton();
                updateTimeStamp();
                
                Log.d(TAG, "Video resumed successfully");
            } else {
                Log.w(TAG, "Video path no longer valid on resume: " + currentVideoPath);
                showVideoSelectionPrompt();
            }
        } else {
            Log.d(TAG, "No valid video to resume - videoView: " + (videoView != null) + 
                      ", isVideoLoaded: " + isVideoLoaded + ", path: " + currentVideoPath);
            
            // If we don't have a video loaded, show selection prompt
            if (currentVideoPath == null || currentVideoPath.isEmpty()) {
                showVideoSelectionPrompt();
            }
        }
    } catch (Exception e) {
        Log.e(TAG, "Error in onResume: " + e.getMessage(), e);
        showVideoSelectionPrompt();
    }
}

@Override
protected void onStop() {
    Log.d(TAG, "MainActivity onStop()");
    super.onStop();
    
    try {
        // Stop video playback completely when activity is not visible
        if (videoView != null && isPlaying) {
            pauseCurrentVideo();
        }
        
        // Stop any running background tasks
        stopTimeUpdates();
        
    } catch (Exception e) {
        Log.e(TAG, "Error in onStop: " + e.getMessage(), e);
    }
}

@Override
protected void onStart() {
    Log.d(TAG, "MainActivity onStart()");
    super.onStart();
    
    try {
        // Re-validate current video when activity becomes visible
        if (currentVideoPath != null && !validateVideoPath(currentVideoPath)) {
            Log.w(TAG, "Current video no longer valid on start: " + currentVideoPath);
            showVideoSelectionPrompt();
        }
    } catch (Exception e) {
        Log.e(TAG, "Error in onStart: " + e.getMessage(), e);
    }
}

@Override
protected void onDestroy() {
    Log.d(TAG, "MainActivity onDestroy() - cleaning up resources");
    
    try {
        // Stop all background tasks first
        stopTimeUpdates();
        
        // Clean up handlers and remove all callbacks
        if (uiHandler != null) {
            uiHandler.removeCallbacksAndMessages(null);
            uiHandler = null;
        }
        
        // Stop video playback completely
        if (videoView != null) {
            try {
                if (isPlaying) {
                    videoView.pause();
                }
                videoView.stopPlayback();
                videoView.setVideoURI(null);
                Log.d(TAG, "Video playback stopped and cleared");
            } catch (Exception e) {
                Log.w(TAG, "Error stopping video in onDestroy: " + e.getMessage());
            }
        }
        
        // Clean up temporary files
        cleanupTempFiles();
        
        // Reset state variables
        isVideoLoaded = false;
        isPlaying = false;
        currentVideoPath = null;
        
        Log.d(TAG, "MainActivity cleanup completed");
        
    } catch (Exception e) {
        Log.e(TAG, "Error in onDestroy: " + e.getMessage(), e);
    } finally {
        super.onDestroy();
        Log.d(TAG, "MainActivity destroyed completely");
    }
}

@Override
protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    Log.d(TAG, "New intent received in MainActivity");
    
    try {
        // Stop current video before handling new intent
        if (videoView != null && isPlaying) {
            pauseCurrentVideo();
        }
        
        // Handle new video if provided
        handleIncomingVideo();
        
    } catch (Exception e) {
        Log.e(TAG, "Error handling new intent: " + e.getMessage(), e);
        showVideoSelectionPrompt();
    }
}

// 🔧 NEW: Cleanup temporary files
private void cleanupTempFiles() {
    try {
        java.io.File externalDir = getExternalFilesDir(null);
        if (externalDir != null && externalDir.exists()) {
            java.io.File[] files = externalDir.listFiles();
            if (files != null) {
                int cleanedCount = 0;
                for (java.io.File file : files) {
                    if (file.getName().startsWith("temp_") || 
                        file.getName().startsWith("preview_") ||
                        file.getName().contains("_preview_") ||
                        file.getName().startsWith("edited_")) {
                        try {
                            if (file.delete()) {
                                cleanedCount++;
                                Log.d(TAG, "Cleaned up temp file: " + file.getName());
                            }
                        } catch (Exception e) {
                            Log.w(TAG, "Could not delete temp file: " + file.getName());
                        }
                    }
                }
                if (cleanedCount > 0) {
                    Log.d(TAG, "Cleaned up " + cleanedCount + " temporary files");
                }
            }
        }
    } catch (Exception e) {
        Log.w(TAG, "Error during cleanup: " + e.getMessage());
    }
}

// 🔧 IMPROVED: Better pause method
private void pauseCurrentVideo() {
    try {
        if (videoView != null && isPlaying) {
            videoView.pause();
            isPlaying = false;
            updatePlayPauseButton();
            stopTimeUpdates();
            Log.d(TAG, "Video paused at position: " + videoView.getCurrentPosition());
        }
    } catch (Exception e) {
        Log.e(TAG, "Error pausing video: " + e.getMessage(), e);
        isPlaying = false;
        updatePlayPauseButton();
    }
}

// 🔧 IMPROVED: Better activity result handling
@Override
protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    
    Log.d(TAG, "onActivityResult - requestCode: " + requestCode + ", resultCode: " + resultCode);
    
    try {
        if (requestCode == REQUEST_EDIT_VIDEO) {
            handleEditActivityResult(resultCode, data);
        } else if (requestCode == VIDEO_PICK_REQUEST) {
            handleVideoPickResult(resultCode, data);
        } else if (requestCode == REQUEST_PERMISSION_SETTING) {
            handlePermissionSettingResult();
        }
    } catch (Exception e) {
        Log.e(TAG, "Error in onActivityResult: " + e.getMessage(), e);
        if (currentVideoPath != null) {
            loadVideo(currentVideoPath);
        } else {
            showVideoSelectionPrompt();
        }
    }
}

private void handleEditActivityResult(int resultCode, Intent data) {
    if (resultCode == RESULT_OK && data != null) {
        String editedVideoPath = data.getStringExtra(EXTRA_VIDEO_PATH);
        Log.d(TAG, "Received edited video path: " + editedVideoPath);
        
        if (editedVideoPath != null && validateVideoPath(editedVideoPath)) {
            // Clean up previous temp file
            String previousPath = currentVideoPath;
            
            // Update current path and load new video
            setCurrentVideoPath(editedVideoPath);
            editingCount++;
            
            Log.d(TAG, "Loading edited video: " + editedVideoPath);
            loadVideo(editedVideoPath);
            showEditSuccessMessage();
            
            // Clean up old temp file
            cleanupTempFile(previousPath);
        } else {
            Log.w(TAG, "Invalid edited video path received, keeping current video");
            if (currentVideoPath != null && validateVideoPath(currentVideoPath)) {
                loadVideo(currentVideoPath);
            } else {
                showVideoSelectionPrompt();
            }
            Toast.makeText(this, "Edit may not have been applied properly", Toast.LENGTH_SHORT).show();
        }
    } else if (resultCode == RESULT_CANCELED) {
        Log.d(TAG, "Editing cancelled, reloading current video");
        if (currentVideoPath != null && validateVideoPath(currentVideoPath)) {
            loadVideo(currentVideoPath);
        } else {
            showVideoSelectionPrompt();
        }
    } else {
        Log.w(TAG, "Unexpected edit result - resultCode: " + resultCode);
        if (currentVideoPath != null && validateVideoPath(currentVideoPath)) {
            loadVideo(currentVideoPath);
        } else {
            showVideoSelectionPrompt();
        }
    }
}

private void handleVideoPickResult(int resultCode, Intent data) {
    if (resultCode == RESULT_OK && data != null) {
        Uri videoUri = data.getData();
        if (videoUri != null) {
            handleSelectedVideo(videoUri);
        } else {
            Log.w(TAG, "Video pick result OK but no URI received");
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
        }
    } else {
        Log.d(TAG, "Video pick cancelled or failed");
        if (currentVideoPath == null) {
            showVideoSelectionPrompt();
        }
    }
}

private void handlePermissionSettingResult() {
    permissionRequested = false;
    // Re-check permissions after user returns from settings
    checkStoragePermission();
}

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        Log.d(TAG, "New intent received");
        handleIncomingVideo();
    }
}