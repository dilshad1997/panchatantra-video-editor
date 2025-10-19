package com.panchatantra.videoeditor;

import androidx.core.content.FileProvider;
import android.widget.VideoView;
import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadataRetriever;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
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
import com.panchatantra.videoeditor.fragments.MergerActivity;
import com.panchatantra.videoeditor.fragments.BGActivity;
import com.panchatantra.videoeditor.fragments.AutoRemoveActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {
    public static final int REQUEST_EDIT_VIDEO = 100;
    public static final String EXTRA_VIDEO_PATH = "video_path";
    private static final int VIDEO_PICK_REQUEST = 101;
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_PERMISSION_SETTING = 101;
    private static final int REQUEST_WRITE_PERMISSION = 102;
    private static final String TAG = "MainActivity";

    // UI Components
    private VideoView videoView;
    private ImageView playIcon;
    private TextView tvTimeStamp, tvVideoInfo, tvEditingStatus;
    private LinearLayout thumbnailContainer;
    private ProgressBar progressBar;
    private Button btnTrim, btnMusic, btnFilter, btnEffect;
    private Button btnText, btnSticker, btnSpeed, btnEnhance;
    private Button btnRecord, btnRotate, btnFlip, btnMerge, btnBg, btnRe, btnCrop;
    private ImageButton btnBack, btnRewind, btnPlayPause, btnFastForward;
    private Button btnSave, btnPickVideo;
    private ImageButton btnHome, btnExport, btnShare;

    // State Variables
    private String currentVideoPath;
    private String originalVideoPath;
    private boolean isPlaying = false;
    private boolean isVideoLoaded = false;
    private boolean permissionRequested = false;
    private int editingCount = 0;

    // Performance optimization variables
    private Handler uiHandler;
    private Runnable timeUpdateRunnable;
    private ExecutorService backgroundExecutor;
    private ExecutorService thumbnailExecutor;
    private final Object videoLock = new Object();
    private boolean isDestroyed = false;
    private boolean isProcessingThumbnails = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        backgroundExecutor = Executors.newSingleThreadExecutor();
        thumbnailExecutor = Executors.newSingleThreadExecutor();
        uiHandler = new Handler(Looper.getMainLooper());

        initViews();
        setupClickListeners();
        setupTimeUpdateRunnable();
        handleIncomingVideo();
    }

    private void handleIncomingVideo() {
        String videoPath = getIntent().getStringExtra(EXTRA_VIDEO_PATH);
        
        if (videoPath != null && !videoPath.isEmpty()) {
            Log.d(TAG, "✅ Received video path from intent: " + videoPath);
            Toast.makeText(this, "Loading video...", Toast.LENGTH_SHORT).show();
            progressBar.setVisibility(View.VISIBLE);

            backgroundExecutor.execute(() -> {
                boolean isValid = false;
                try {
                    isValid = validateVideoPathFast(videoPath);
                } catch (Exception e) {
                    Log.e(TAG, "❌ Video validation exception: " + e.getMessage(), e);
                }

                final boolean finalIsValid = isValid;
                runOnUiThread(() -> {
                    if (!isDestroyed) {
                        progressBar.setVisibility(View.GONE);
                        if (finalIsValid) {
                            Log.d(TAG, "✅ Video validation successful, proceeding to load");
                            setCurrentVideoPath(normalizeVideoPath(videoPath));
                            if (originalVideoPath == null) {
                                originalVideoPath = currentVideoPath;
                            }
                            uiHandler.postDelayed(() -> {
                                if (!isDestroyed) {
                                    loadVideo(currentVideoPath);
                                }
                            }, 100);
                        } else {
                            Log.e(TAG, "❌ Video validation failed, showing selection prompt");
                            showErrorAndPrompt("Invalid video file. Please select another video.");
                        }
                    }
                });
            });
        } else {
            Log.d(TAG, "No video path in intent, showing selection prompt");
            showVideoSelectionPrompt();
        }
    }

    private boolean validateVideoPathFast(String videoPath) {
        if (videoPath == null || videoPath.isEmpty()) return false;

        Uri videoUri;

        if (videoPath.startsWith("content://")) {
            videoUri = Uri.parse(videoPath);
            Log.d(TAG, "Using content URI: " + videoUri);
        } else {
            File videoFile;
            if (videoPath.startsWith("file://")) {
                videoFile = new File(videoPath.substring(7));
            } else {
                videoFile = new File(videoPath);
            }

            if (!videoFile.exists()) {
                Log.e(TAG, "Video file does not exist: " + videoPath);
                return false;
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    videoUri = FileProvider.getUriForFile(
                            this,
                            getPackageName() + ".provider",
                            videoFile
                    );
                } catch (IllegalArgumentException e) {
                    e.printStackTrace();
                    return false;
                }
            } else {
                videoUri = Uri.fromFile(videoFile);
            }
            Log.d(TAG, "Using file URI: " + videoUri);
        }

        return true;
    }

    private String normalizeVideoPath(String path) {
        if (path == null || path.isEmpty()) return path;
        
        if (path.startsWith("content://") || path.startsWith("file://")) {
            return path;
        } else {
            File file = new File(path);
            if (file.exists()) {
                return Uri.fromFile(file).toString();
            }
        }
        return path;
    }

    private void showErrorAndPrompt(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        uiHandler.postDelayed(this::showVideoSelectionPrompt, 1000);
    }

    private void showVideoSelectionPrompt() {
        Log.d(TAG, "Showing video selection prompt");
        try {
            isVideoLoaded = false;
            setCurrentVideoPath(null);
            editingCount = 0;
            
            synchronized (videoLock) {
                if (videoView != null) {
                    try {
                        videoView.stopPlayback();
                    } catch (Exception e) {
                        Log.w(TAG, "Error stopping video: " + e.getMessage());
                    }
                }
            }

            progressBar.setVisibility(View.GONE);
            playIcon.setVisibility(View.VISIBLE);
            tvTimeStamp.setText("[ Select Video ]");
            tvVideoInfo.setText("No video selected");
            tvEditingStatus.setText("Ready to edit");
            
            cleanupThumbnails();

            Toast.makeText(this, "Tap 'Select Video' to choose a video to edit", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Log.e(TAG, "Error in showVideoSelectionPrompt: " + e.getMessage(), e);
        }
    }

    private void loadVideo(String videoPath) {
        if (videoPath == null || videoPath.isEmpty() || isDestroyed) {
            Log.w(TAG, "Cannot load video - path is null or empty or activity destroyed");
            showVideoSelectionPrompt();
            return;
        }

        Log.d(TAG, "🎬 Starting to load video: " + videoPath);
        setCurrentVideoPath(videoPath);
        
        progressBar.setVisibility(View.VISIBLE);
        playIcon.setVisibility(View.GONE);
        isVideoLoaded = false;

        synchronized (videoLock) {
            try {
                if (videoView != null) {
                    videoView.stopPlayback();
                }
            } catch (Exception e) {
                Log.w(TAG, "Error stopping previous playback: " + e.getMessage());
            }
        }

        try {
            Uri videoUri;
            if (videoPath.startsWith("content://")) {
                videoUri = Uri.parse(videoPath);
                Log.d(TAG, "Using content URI: " + videoUri);
            } else {
                String filePath = videoPath.startsWith("file://") ? videoPath.substring(7) : videoPath;
                File videoFile = new File(filePath);
                if (!videoFile.exists()) {
                    throw new Exception("Video file does not exist: " + videoPath);
                }
                videoUri = Uri.fromFile(videoFile);
                Log.d(TAG, "Using file URI: " + videoUri);
            }

            Runnable timeoutRunnable = () -> {
                Log.e(TAG, "⏰ Video loading timeout after 8 seconds");
                progressBar.setVisibility(View.GONE);
                showErrorAndPrompt("Video loading timed out. Please try another video.");
            };
            uiHandler.postDelayed(timeoutRunnable, 8000);

            videoView.setVideoURI(videoUri);
            
            videoView.setOnPreparedListener(mp -> {
                try {
                    uiHandler.removeCallbacks(timeoutRunnable);
                    progressBar.setVisibility(View.GONE);
                    playIcon.setVisibility(View.VISIBLE);
                    isVideoLoaded = true;
                    mp.setLooping(true);

                    updateVideoInfo();
                    generateThumbnailsOptimized();
                    updateEditingStatus();
                    
                    Log.d(TAG, "✅ Video prepared successfully");
                    Toast.makeText(this, "Video loaded successfully!", Toast.LENGTH_SHORT).show();

                    uiHandler.postDelayed(() -> {
                        if (!isDestroyed && videoView != null && isVideoLoaded && 
                            currentVideoPath != null && currentVideoPath.equals(videoPath)) {
                            try {
                                synchronized (videoLock) {
                                    videoView.start();
                                    isPlaying = true;
                                    updatePlayPauseButton();
                                    startTimeUpdates();
                                    Log.d(TAG, "✅ Video started successfully");
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error starting video: " + e.getMessage(), e);
                            }
                        }
                    }, 200);
                } catch (Exception e) {
                    Log.e(TAG, "Error in onPreparedListener: " + e.getMessage(), e);
                    progressBar.setVisibility(View.GONE);
                    showErrorAndPrompt("Error preparing video");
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
                    uiHandler.removeCallbacks(timeoutRunnable);
                    progressBar.setVisibility(View.GONE);
                    String errorMessage = getVideoErrorMessage(what);
                    Log.e(TAG, "❌ VideoView error: " + errorMessage + " (what: " + what + ", extra: " + extra + ")");

                    if (!isDestroyed) {
                        if (!videoPath.equals(originalVideoPath) && originalVideoPath != null) {
                            Log.d(TAG, "🔄 Attempting to recover with original video");
                            uiHandler.postDelayed(() -> {
                                setCurrentVideoPath(originalVideoPath);
                                loadVideo(originalVideoPath);
                            }, 1500);
                        } else {
                            showErrorAndPrompt("Cannot play this video: " + errorMessage);
                        }
                    }
                    return true;
                } catch (Exception e) {
                    Log.e(TAG, "Error in onErrorListener: " + e.getMessage(), e);
                    if (!isDestroyed) {
                        showVideoSelectionPrompt();
                    }
                    return true;
                }
            });

        } catch (Exception e) {
            progressBar.setVisibility(View.GONE);
            Log.e(TAG, "❌ Exception loading video: " + e.getMessage(), e);
            
            if (!isDestroyed) {
                if (!videoPath.equals(originalVideoPath) && originalVideoPath != null) {
                    Log.d(TAG, "🔄 Attempting to recover with original video");
                    uiHandler.postDelayed(() -> {
                        setCurrentVideoPath(originalVideoPath);
                        loadVideo(originalVideoPath);
                    }, 1500);
                } else {
                    showErrorAndPrompt("Failed to load video: " + e.getMessage());
                }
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
        btnMerge = findViewById(R.id.btnMerge);
        btnBg = findViewById(R.id.btnBg);
        btnRe = findViewById(R.id.btnRe);
        
        btnHome = findViewById(R.id.btnHome);
        btnExport = findViewById(R.id.btnExport);
        btnShare = findViewById(R.id.btnShare);

        if (videoView == null || playIcon == null || tvTimeStamp == null || tvVideoInfo == null ||
            tvEditingStatus == null || thumbnailContainer == null || progressBar == null ||
            btnBack == null || btnSave == null || btnRewind == null || btnPlayPause == null ||
            btnFastForward == null || btnPickVideo == null || btnTrim == null || btnMusic == null ||
            btnFilter == null || btnEffect == null || btnText == null || btnSticker == null ||
            btnSpeed == null || btnEnhance == null || btnRecord == null || btnRotate == null ||
            btnFlip == null || btnCrop == null || btnMerge == null || btnBg == null || btnRe == null || 
            btnHome == null || btnExport == null || btnShare == null) {
            
            Log.e(TAG, "Required views not found in layout");
            Toast.makeText(this, "Error: Invalid layout configuration", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> goToVideoSelection());
        btnSave.setOnClickListener(v -> checkWritePermissionAndSave());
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
        btnMerge.setOnClickListener(v -> openEditingActivity(MergerActivity.class, "MERGE"));
        btnBg.setOnClickListener(v -> openEditingActivity(BGActivity.class, "BGREMO"));
        btnRe.setOnClickListener(v -> openEditingActivity(AutoRemoveActivity.class, "VIRESI"));

        btnHome.setOnClickListener(v -> goToVideoSelection());
        btnExport.setOnClickListener(v -> checkWritePermissionAndExport());
        btnShare.setOnClickListener(v -> shareVideo());
    }

    private void setupTimeUpdateRunnable() {
        timeUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isDestroyed && videoView != null && isVideoLoaded && isPlaying) {
                    updateTimeStamp();
                    uiHandler.postDelayed(this, 1000);
                }
            }
        };
    }

    private void openEditingActivity(Class<?> activityClass, String toolName) {
        if (currentVideoPath == null || currentVideoPath.isEmpty()) {
            Toast.makeText(this, "Please select a video first", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        
        backgroundExecutor.execute(() -> {
            final boolean isValid = validateVideoPathFast(currentVideoPath);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                
                if (!isDestroyed && isValid) {
                    Log.d(TAG, "Opening " + toolName + " with video: " + currentVideoPath);
                    Intent intent = new Intent(this, activityClass);
                    
                    intent.putExtra(EXTRA_VIDEO_PATH, currentVideoPath);
                    intent.putExtra("tool_name", toolName);
                    intent.putExtra("editing_count", editingCount);
                    
                    pauseCurrentVideo();
                    startActivityForResult(intent, REQUEST_EDIT_VIDEO);
                } else if (!isDestroyed) {
                    Log.e(TAG, "Current video path is invalid: " + currentVideoPath);
                    showErrorAndPrompt("Current video is no longer available. Please select a new video.");
                }
            });
        });
    }

    // 🔧 FIXED: Check write permission before saving
    private void checkWritePermissionAndSave() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ uses MediaStore - no permission needed
            saveVideoToGallery();
        } else {
            // Android 9 and below needs WRITE permission
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) 
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, 
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 
                    REQUEST_WRITE_PERMISSION);
            } else {
                saveVideoToGallery();
            }
        }
    }

    // 🔧 FIXED: Check write permission before exporting
    private void checkWritePermissionAndExport() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportVideoToGallery();
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) 
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, 
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 
                    REQUEST_WRITE_PERMISSION);
            } else {
                exportVideoToGallery();
            }
        }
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
        } else if (requestCode == REQUEST_WRITE_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Permission granted. Please try save/export again.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Write permission required to save video to gallery", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == REQUEST_EDIT_VIDEO) {
            handleEditActivityResult(resultCode, data);
        } else if (requestCode == VIDEO_PICK_REQUEST) {
            handleVideoPickResult(resultCode, data);
        } else if (requestCode == REQUEST_PERMISSION_SETTING) {
            handlePermissionSettingResult();
        }
    }

    private void handleEditActivityResult(int resultCode, Intent data) {
        Log.d(TAG, "Edit activity result - ResultCode: " + resultCode);
        
        if (resultCode == RESULT_OK && data != null) {
            String editedVideoPath = data.getStringExtra(EXTRA_VIDEO_PATH);
            Log.d(TAG, "Received edited video path: " + editedVideoPath);
            
            if (editedVideoPath != null) {
                File videoFile = new File(editedVideoPath);
                if (videoFile.exists() && videoFile.length() > 0) {
                    String previousPath = currentVideoPath;
                    setCurrentVideoPath(editedVideoPath);
                    editingCount++;
                    
                    Log.d(TAG, "Loading edited video: " + editedVideoPath);
                    loadVideo(editedVideoPath);
                    showEditSuccessMessage();
                    cleanupTempFile(previousPath);
                    
                    runOnUiThread(() -> {
                        if (!isDestroyed) {
                            tvEditingStatus.setText("Edit applied successfully!");
                            updateVideoInfo();
                        }
                    });
                } else {
                    Log.w(TAG, "Edited video file does not exist: " + editedVideoPath);
                    Toast.makeText(this, "Edited video file not found", Toast.LENGTH_LONG).show();
                    if (currentVideoPath != null) {
                        loadVideo(currentVideoPath);
                    } else {
                        showVideoSelectionPrompt();
                    }
                }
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
        checkStoragePermission();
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

    private void showEditSuccessMessage() {
        String message = editingCount == 1 ?
            "First edit applied successfully!" :
            "Edit #" + editingCount + " applied successfully!";
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        Log.d(TAG, message + " Current video: " + currentVideoPath);
    }

    private void pauseCurrentVideo() {
        synchronized (videoLock) {
            if (videoView != null && videoView.isPlaying()) {
                try {
                    videoView.pause();
                    isPlaying = false;
                    updatePlayPauseButton();
                    stopTimeUpdates();
                    Log.d(TAG, "Video paused");
                } catch (Exception e) {
                    Log.e(TAG, "Error pausing video: " + e.getMessage(), e);
                }
            }
        }
    }

    private void togglePlayPause() {
        if (!isVideoLoaded || currentVideoPath == null) {
            Toast.makeText(this, "Please select a video first", Toast.LENGTH_SHORT).show();
            return;
        }

        synchronized (videoLock) {
            try {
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
            } catch (Exception e) {
                Log.e(TAG, "Error in togglePlayPause: " + e.getMessage(), e);
            }
        }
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
        if (!isDestroyed) {
            uiHandler.post(timeUpdateRunnable);
        }
    }

    private void stopTimeUpdates() {
        if (uiHandler != null) {
            uiHandler.removeCallbacks(timeUpdateRunnable);
        }
    }

    private void rewindVideo() {
        if (videoView != null && isVideoLoaded && !isDestroyed) {
            synchronized (videoLock) {
                try {
                    int currentPos = videoView.getCurrentPosition();
                    videoView.seekTo(Math.max(0, currentPos - 10000));
                    updateTimeStamp();
                } catch (Exception e) {
                    Log.e(TAG, "Error rewinding video: " + e.getMessage(), e);
                }
            }
        }
    }

    private void fastForwardVideo() {
        if (videoView != null && isVideoLoaded && !isDestroyed) {
            synchronized (videoLock) {
                try {
                    int currentPos = videoView.getCurrentPosition();
                    int duration = videoView.getDuration();
                    videoView.seekTo(Math.min(duration, currentPos + 10000));
                    updateTimeStamp();
                } catch (Exception e) {
                    Log.e(TAG, "Error fast forwarding video: " + e.getMessage(), e);
                }
            }
        }
    }

    private void updateTimeStamp() {
        if (videoView != null && isVideoLoaded && !isDestroyed) {
            try {
                int currentPos = videoView.getCurrentPosition();
                int duration = videoView.getDuration();
                String currentTime = formatTime(currentPos);
                String totalTime = formatTime(duration);
                tvTimeStamp.setText("[ " + currentTime + " / " + totalTime + " ]");
            } catch (Exception e) {
                Log.e(TAG, "Error updating timestamp: " + e.getMessage(), e);
            }
        }
    }

    private void updateVideoInfo() {
        if (currentVideoPath != null && !isDestroyed) {
            backgroundExecutor.execute(() -> {
                try {
                    MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                    try {
                        if (currentVideoPath.startsWith("content://")) {
                            retriever.setDataSource(this, Uri.parse(currentVideoPath));
                        } else {
                            String filePath = currentVideoPath.startsWith("file://") ? 
                                currentVideoPath.substring(7) : currentVideoPath;
                            retriever.setDataSource(filePath);
                        }

                        String duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                        String width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                        String height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                        
                        if (duration != null && width != null && height != null) {
                            long durationMs = Long.parseLong(duration);
                            String videoInfo = width + "x" + height + " • " + formatTime(durationMs);
                            
                            runOnUiThread(() -> {
                                if (!isDestroyed) {
                                    tvVideoInfo.setText(videoInfo);
                                    Log.d(TAG, "Video info updated: " + videoInfo);
                                }
                            });
                        }
                    } finally {
                        retriever.release();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error getting video info: " + e.getMessage(), e);
                    runOnUiThread(() -> {
                        if (!isDestroyed) {
                            tvVideoInfo.setText("Video loaded");
                        }
                    });
                }
            });
        }
    }

    private void updateEditingStatus() {
        if (!isDestroyed) {
            if (editingCount == 0) {
                tvEditingStatus.setText("Original video • Ready to edit");
            } else {
                tvEditingStatus.setText("Edited " + editingCount + " time" + 
                    (editingCount > 1 ? "s" : "") + " • Ready for more");
            }
            Log.d(TAG, "Editing status updated - count: " + editingCount);
        }
    }

    private void generateThumbnailsOptimized() {
        if (currentVideoPath == null || isDestroyed || isProcessingThumbnails) return;
        
        cleanupThumbnails();
        isProcessingThumbnails = true;

        thumbnailExecutor.execute(() -> {
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                try {
                    if (currentVideoPath.startsWith("content://")) {
                        retriever.setDataSource(this, Uri.parse(currentVideoPath));
                    } else {
                        String filePath = currentVideoPath.startsWith("file://") ? 
                            currentVideoPath.substring(7) : currentVideoPath;
                        retriever.setDataSource(filePath);
                    }

                    String durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                    long durationMs = durationStr != null ? Long.parseLong(durationStr) : 0;
                    
                    if (durationMs > 0) {
                        long interval = durationMs / 10;

                        for (int i = 0; i < 10; i++) {
                            if (isDestroyed) break;
                            
                            final int index = i;
                            try {
                                Bitmap thumbnail = retriever.getFrameAtTime(
                                    index * interval * 1000, 
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                                );
                                
                                if (thumbnail != null && !isDestroyed) {
                                    Bitmap scaledThumbnail = Bitmap.createScaledBitmap(thumbnail, 80, 60, true);
                                    if (scaledThumbnail != thumbnail) {
                                        thumbnail.recycle();
                                    }

                                    runOnUiThread(() -> {
                                        if (!isDestroyed) {
                                            ImageView imageView = new ImageView(this);
                                            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(80, 60);
                                            params.setMargins(5, 0, 5, 0);
                                            imageView.setLayoutParams(params);
                                            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                                            imageView.setImageBitmap(scaledThumbnail);
                                            thumbnailContainer.addView(imageView);
                                        } else if (!scaledThumbnail.isRecycled()) {
                                            scaledThumbnail.recycle();
                                        }
                                    });
                                    
                                    Thread.sleep(50);
                                }
                            } catch (Exception e) {
                                Log.w(TAG, "Error generating thumbnail " + index + ": " + e.getMessage());
                            }
                        }
                    }
                } finally {
                    retriever.release();
                }
                
                runOnUiThread(() -> {
                    if (!isDestroyed) {
                        Log.d(TAG, "Thumbnails generated successfully");
                    }
                });
                
            } catch (Exception e) {
                Log.e(TAG, "Error generating thumbnails: " + e.getMessage(), e);
                
                runOnUiThread(() -> {
                    if (!isDestroyed) {
                        createPlaceholderThumbnails();
                    }
                });
            } finally {
                isProcessingThumbnails = false;
            }
        });
    }

    private void createPlaceholderThumbnails() {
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

    private void cleanupThumbnails() {
        try {
            for (int i = 0; i < thumbnailContainer.getChildCount(); i++) {
                View view = thumbnailContainer.getChildAt(i);
                if (view instanceof ImageView) {
                    ImageView imageView = (ImageView) view;
                    Drawable drawable = imageView.getDrawable();
                    if (drawable instanceof BitmapDrawable) {
                        Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
                        if (bitmap != null && !bitmap.isRecycled()) {
                            bitmap.recycle();
                        }
                    }
                    imageView.setImageDrawable(null);
                }
            }
            thumbnailContainer.removeAllViews();
            Log.d(TAG, "Thumbnails cleanup completed");
        } catch (Exception e) {
            Log.e(TAG, "Error cleaning up thumbnails: " + e.getMessage(), e);
        }
    }

    private String formatTime(long milliseconds) {
        if (milliseconds <= 0) return "00:00";
        
        int totalSeconds = (int) (milliseconds / 1000);
        int hours = totalSeconds / 3600;
        int minutes = (totalSeconds % 3600) / 60;
        int seconds = totalSeconds % 60;
        
        if (hours > 0) {
            return String.format("%02d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format("%02d:%02d", minutes, seconds);
        }
    }

    // 🔧 NEW: Save video to gallery using MediaStore (Works on all Android versions)
    private void saveVideoToGallery() {
        if (currentVideoPath == null) {
            Toast.makeText(this, "No video loaded", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (editingCount == 0) {
            Toast.makeText(this, "No edits to save. Please edit the video first.", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        Toast.makeText(this, "Saving video to gallery...", Toast.LENGTH_SHORT).show();

        backgroundExecutor.execute(() -> {
            try {
                String savedPath = saveVideoToMediaStore(currentVideoPath, "VideoEditor_Saved");
                
                runOnUiThread(() -> {
                    if (!isDestroyed) {
                        progressBar.setVisibility(View.GONE);
                        if (savedPath != null) {
                            Toast.makeText(this, "✅ Video saved to gallery successfully!", 
                                Toast.LENGTH_LONG).show();
                            Log.d(TAG, "✅ Video saved to gallery: " + savedPath);
                        } else {
                            Toast.makeText(this, "❌ Failed to save video to gallery", 
                                Toast.LENGTH_LONG).show();
                            Log.e(TAG, "❌ Failed to save video to gallery");
                        }
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error saving video: " + e.getMessage(), e);
                runOnUiThread(() -> {
                    if (!isDestroyed) {
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(this, "Failed to save: " + e.getMessage(), 
                            Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    // 🔧 NEW: Export video to gallery
    private void exportVideoToGallery() {
        if (currentVideoPath == null) {
            Toast.makeText(this, "No video to export", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        Toast.makeText(this, "Exporting video to gallery...", Toast.LENGTH_SHORT).show();

        backgroundExecutor.execute(() -> {
            try {
                String exportedPath = saveVideoToMediaStore(currentVideoPath, "VideoEditor_Export");
                
                runOnUiThread(() -> {
                    if (!isDestroyed) {
                        progressBar.setVisibility(View.GONE);
                        if (exportedPath != null) {
                            Toast.makeText(this, "✅ Video exported to gallery successfully!", 
                                Toast.LENGTH_LONG).show();
                            Log.d(TAG, "✅ Video exported to gallery: " + exportedPath);
                        } else {
                            Toast.makeText(this, "❌ Failed to export video", 
                                Toast.LENGTH_LONG).show();
                            Log.e(TAG, "❌ Failed to export video");
                        }
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error exporting video: " + e.getMessage(), e);
                runOnUiThread(() -> {
                    if (!isDestroyed) {
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(this, "Failed to export: " + e.getMessage(), 
                            Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    // 🔧 CRITICAL: Save video using MediaStore API (Gallery visible on all Android versions)
    private String saveVideoToMediaStore(String sourcePath, String prefix) {
        if (sourcePath == null || isDestroyed) return null;
        
        InputStream inputStream = null;
        OutputStream outputStream = null;
        
        try {
            // Open input stream
            if (sourcePath.startsWith("content://")) {
                Uri sourceUri = Uri.parse(sourcePath);
                inputStream = getContentResolver().openInputStream(sourceUri);
            } else {
                String filePath = sourcePath.startsWith("file://") ? 
                    sourcePath.substring(7) : sourcePath;
                File sourceFile = new File(filePath);
                if (!sourceFile.exists()) {
                    Log.e(TAG, "Source file does not exist: " + filePath);
                    return null;
                }
                inputStream = new FileInputStream(sourceFile);
            }

            if (inputStream == null) {
                Log.e(TAG, "Cannot open input stream");
                return null;
            }

            // Prepare content values
            String displayName = prefix + "_" + System.currentTimeMillis() + ".mp4";
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.DISPLAY_NAME, displayName);
            values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            values.put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000);
            values.put(MediaStore.Video.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000);

            Uri collection;
            String outputPath = null;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10+ - Use MediaStore with scoped storage
                values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/VideoEditor");
                values.put(MediaStore.Video.Media.IS_PENDING, 1);
                collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                
                Uri videoUri = getContentResolver().insert(collection, values);
                if (videoUri == null) {
                    Log.e(TAG, "Failed to create MediaStore entry");
                    return null;
                }

                outputStream = getContentResolver().openOutputStream(videoUri);
                if (outputStream == null) {
                    Log.e(TAG, "Failed to open output stream");
                    return null;
                }

                // Copy file
                byte[] buffer = new byte[8192];
                int bytesRead;
                long totalCopied = 0;
                
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                    totalCopied += bytesRead;
                    
                    if (isDestroyed) {
                        Log.w(TAG, "Save cancelled - activity destroyed");
                        return null;
                    }
                }
                
                outputStream.flush();
                
                // Mark as completed
                values.clear();
                values.put(MediaStore.Video.Media.IS_PENDING, 0);
                getContentResolver().update(videoUri, values, null, null);
                
                Log.d(TAG, "✅ Saved " + totalCopied + " bytes to MediaStore (Android 10+)");
                outputPath = videoUri.toString();
                
            } else {
                // Android 9 and below - Use traditional file system
                File moviesDir = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_MOVIES), "VideoEditor");
                if (!moviesDir.exists()) {
                    moviesDir.mkdirs();
                }
                
                File outputFile = new File(moviesDir, displayName);
                outputStream = new FileOutputStream(outputFile);
                
                // Copy file
                byte[] buffer = new byte[8192];
                int bytesRead;
                long totalCopied = 0;
                
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                    totalCopied += bytesRead;
                    
                    if (isDestroyed) {
                        Log.w(TAG, "Save cancelled - activity destroyed");
                        return null;
                    }
                }
                
                outputStream.flush();
                
                // Add to MediaStore
                values.put(MediaStore.Video.Media.DATA, outputFile.getAbsolutePath());
                Uri videoUri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
                
                // Trigger media scan
                MediaScannerConnection.scanFile(
                    this,
                    new String[]{outputFile.getAbsolutePath()},
                    new String[]{"video/mp4"},
                    (path, uri) -> Log.d(TAG, "Media scan completed: " + path)
                );
                
                Log.d(TAG, "✅ Saved " + totalCopied + " bytes to: " + outputFile.getAbsolutePath());
                outputPath = outputFile.getAbsolutePath();
            }
            
            return outputPath;
            
        } catch (Exception e) {
            Log.e(TAG, "Error saving to MediaStore: " + e.getMessage(), e);
            return null;
        } finally {
            try {
                if (inputStream != null) inputStream.close();
                if (outputStream != null) outputStream.close();
            } catch (Exception e) {
                Log.e(TAG, "Error closing streams: " + e.getMessage());
            }
        }
    }

    // 🔧 FIXED: Share video with proper FileProvider support
    private void shareVideo() {
        if (currentVideoPath == null) {
            Toast.makeText(this, "No video to share", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!validateVideoPathFast(currentVideoPath)) {
            Toast.makeText(this, "Video file is no longer valid", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            Uri shareUri = null;
            
            if (currentVideoPath.startsWith("content://")) {
                shareUri = Uri.parse(currentVideoPath);
            } else {
                String filePath = currentVideoPath.startsWith("file://") ? 
                    currentVideoPath.substring(7) : currentVideoPath;
                File videoFile = new File(filePath);
                
                if (!videoFile.exists()) {
                    Toast.makeText(this, "Video file not found", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                // Use FileProvider for Android 7.0+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    try {
                        shareUri = FileProvider.getUriForFile(
                            this,
                            getPackageName() + ".provider",
                            videoFile
                        );
                    } catch (IllegalArgumentException e) {
                        Log.e(TAG, "FileProvider error: " + e.getMessage(), e);
                        Toast.makeText(this, "Cannot share this video file", Toast.LENGTH_SHORT).show();
                        return;
                    }
                } else {
                    shareUri = Uri.fromFile(videoFile);
                }
            }

            if (shareUri != null) {
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("video/*");
                shareIntent.putExtra(Intent.EXTRA_STREAM, shareUri);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Shared Video");
                shareIntent.putExtra(Intent.EXTRA_TEXT, "Check out this edited video!");
                
                startActivity(Intent.createChooser(shareIntent, "Share Video via"));
                Log.d(TAG, "✅ Sharing video: " + currentVideoPath);
            } else {
                Toast.makeText(this, "Cannot create share URI", Toast.LENGTH_SHORT).show();
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Error sharing video: " + e.getMessage(), e);
            Toast.makeText(this, "Error sharing video: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void goToVideoSelection() {
        try {
            Intent intent = new Intent(this, VideoSelectionActivity.class);
            startActivity(intent);
            finish();
        } catch (Exception e) {
            Log.e(TAG, "Error going to video selection: " + e.getMessage(), e);
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        goToVideoSelection();
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        Log.d(TAG, "MainActivity onPause() - currentVideoPath: " + currentVideoPath);
        super.onPause();
        try {
            pauseCurrentVideo();
            stopTimeUpdates();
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
            if (videoView != null && isVideoLoaded && currentVideoPath != null && !isDestroyed) {
                backgroundExecutor.execute(() -> {
                    boolean isValid = validateVideoPathFast(currentVideoPath);
                    runOnUiThread(() -> {
                        if (!isDestroyed && isValid) {
                            synchronized (videoLock) {
                                try {
                                    int currentPosition = videoView.getCurrentPosition();
                                    videoView.seekTo(currentPosition);
                                    updatePlayPauseButton();
                                    updateTimeStamp();
                                    Log.d(TAG, "Video resumed successfully");
                                } catch (Exception e) {
                                    Log.e(TAG, "Error seeking on resume: " + e.getMessage(), e);
                                }
                            }
                        } else if (!isDestroyed) {
                            Log.w(TAG, "Video path no longer valid on resume: " + currentVideoPath);
                            showVideoSelectionPrompt();
                        }
                    });
                });
            } else if (currentVideoPath == null || currentVideoPath.isEmpty()) {
                showVideoSelectionPrompt();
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
            if (videoView != null && isPlaying) {
                pauseCurrentVideo();
            }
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
            if (currentVideoPath != null && !validateVideoPathFast(currentVideoPath)) {
                Log.w(TAG, "Current video no longer valid on start: " + currentVideoPath);
                showVideoSelectionPrompt();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onStart: " + e.getMessage(), e);
        }
    }

    @Override
    protected void onDestroy() {
        isDestroyed = true;
        Log.d(TAG, "MainActivity onDestroy() - starting cleanup");
        
        try {
            stopTimeUpdates();
            cleanupThumbnails();
            
            if (uiHandler != null) {
                uiHandler.removeCallbacksAndMessages(null);
                uiHandler = null;
            }

            synchronized (videoLock) {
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
            }

            shutdownExecutor(backgroundExecutor, "background", 3);
            shutdownExecutor(thumbnailExecutor, "thumbnail", 3);

            cleanupTempFiles();
            
            isVideoLoaded = false;
            isPlaying = false;
            currentVideoPath = null;
            isProcessingThumbnails = false;
            
            Log.d(TAG, "MainActivity cleanup completed successfully");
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
            if (videoView != null && isPlaying) {
                pauseCurrentVideo();
            }
            handleIncomingVideo();
        } catch (Exception e) {
            Log.e(TAG, "Error handling new intent: " + e.getMessage(), e);
            showVideoSelectionPrompt();
        }
    }

    private void shutdownExecutor(ExecutorService executor, String name, int timeoutSeconds) {
        if (executor != null && !executor.isShutdown()) {
            try {
                executor.shutdown();
                if (!executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
                    Log.w(TAG, name + " executor didn't terminate gracefully, forcing shutdown");
                    executor.shutdownNow();
                    if (!executor.awaitTermination(1, TimeUnit.SECONDS)) {
                        Log.e(TAG, name + " executor didn't terminate after forced shutdown");
                    }
                }
                Log.d(TAG, name + " executor shut down successfully");
            } catch (InterruptedException e) {
                Log.w(TAG, "Interrupted during " + name + " executor shutdown");
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    private void cleanupTempFiles() {
        try {
            File externalDir = getExternalFilesDir(null);
            if (externalDir != null && externalDir.exists()) {
                File[] files = externalDir.listFiles();
                if (files != null) {
                    int cleanedCount = 0;
                    for (File file : files) {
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
}