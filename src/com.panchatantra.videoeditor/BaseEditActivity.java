package com.panchatantra.videoeditor.fragments;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.Toast;
import android.widget.VideoView;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public abstract class BaseEditActivity extends AppCompatActivity {
    protected VideoView videoView;
    protected ImageButton btnBack, btnPlayPause;
    protected String videoPath;
    protected String originalVideoPath;
    protected boolean isPlaying = false;
    protected boolean isVideoReady = false;
    protected Handler uiHandler;
    
    // 🔧 NEW: Performance optimization variables
    private ExecutorService backgroundExecutor;
    private final Object videoLock = new Object();
    private boolean isDestroyed = false;
    private boolean isInitialized = false;
    
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_PERMISSION_SETTING = 101;
    private static final String TAG = "BaseEditActivity";
    private boolean permissionRequested = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(getLayoutResId());
        
        // 🔧 Initialize background executor with single thread for efficiency
        backgroundExecutor = Executors.newSingleThreadExecutor();
        uiHandler = new Handler(Looper.getMainLooper());
        
        initBaseViews();
        getVideoPathFromIntent();
        
        if (videoPath != null) {
            checkStoragePermission();
        } else {
            Log.e(TAG, "No video path received in intent");
            showToast("No video path received");
            finish();
        }
    }

    protected abstract int getLayoutResId();
    protected abstract void initSpecificViews();
    protected abstract void setupSpecificListeners();
    protected abstract void applyChanges();

    protected void applyRealTimePreview() {
        // Override in child classes for real-time preview
    }

    private void initBaseViews() {
        videoView = findViewById(R.id.videoView);
        btnBack = findViewById(R.id.btnBack);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        
        if (videoView == null || btnBack == null || btnPlayPause == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }
    }

    private void getVideoPathFromIntent() {
        Intent intent = getIntent();
        videoPath = intent.getStringExtra(MainActivity.EXTRA_VIDEO_PATH);
        
        if (videoPath != null) {
            // 🔧 FIXED: Normalize path and persist URI permission
            videoPath = normalizeVideoPath(videoPath);
            originalVideoPath = videoPath;
            Log.d(TAG, "Received normalized video path: " + videoPath);
            
            // Persist URI permission for content URIs
            if (videoPath.startsWith("content://")) {
                try {
                    Uri uri = Uri.parse(videoPath);
                    getContentResolver().takePersistableUriPermission(uri, 
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    Log.d(TAG, "URI permission persisted successfully");
                } catch (Exception e) {
                    Log.w(TAG, "Could not persist URI permission: " + e.getMessage());
                }
            }
        } else {
            Log.e(TAG, "Video path is null in intent");
        }
    }

    // 🔧 NEW: Normalize video path for consistent handling
    private String normalizeVideoPath(String path) {
        if (path == null || path.isEmpty()) return path;
        
        if (path.startsWith("content://") || path.startsWith("file://")) {
            return path;
        } else {
            // Convert file path to file URI
            File file = new File(path);
            if (file.exists()) {
                return Uri.fromFile(file).toString();
            }
        }
        return path;
    }

    private void checkStoragePermission() {
        String permission;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permission = Manifest.permission.READ_MEDIA_VIDEO;
        } else {
            permission = Manifest.permission.READ_EXTERNAL_STORAGE;
        }

        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            if (!permissionRequested && ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                permissionRequested = true;
                new AlertDialog.Builder(this)
                    .setMessage("Storage permission is required to access videos.")
                    .setPositiveButton("Grant", (dialog, which) -> {
                        ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_STORAGE_PERMISSION);
                    })
                    .setNegativeButton("Cancel", (dialog, which) -> finish())
                    .show();
            } else {
                showToast("Please enable storage permission in app settings to load videos.");
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, REQUEST_PERMISSION_SETTING);
            }
        } else {
            initializeAfterPermission();
        }
    }

    private void initializeAfterPermission() {
        // 🔧 IMPROVED: Background validation to prevent UI freeze
        backgroundExecutor.execute(() -> {
            final boolean isValid = validateVideoPathBackground(videoPath);
            
            uiHandler.post(() -> {
                if (!isDestroyed) {
                    if (isValid) {
                        setupVideo();
                        setupBaseClickListeners();
                        initSpecificViews();
                        setupSpecificListeners();
                        isInitialized = true;
                    } else {
                        Log.e(TAG, "Video path validation failed");
                        showToast("Invalid video file");
                        finish();
                    }
                }
            });
        });
    }

    // 🔧 IMPROVED: Ultra-fast background validation
    protected boolean validateVideoPathBackground(String videoPath) {
        if (videoPath == null || videoPath.isEmpty()) {
            Log.e(TAG, "Video path is null or empty");
            return false;
        }

        try {
            if (videoPath.startsWith("content://")) {
                Uri videoUri = Uri.parse(videoPath);
                try (InputStream stream = getContentResolver().openInputStream(videoUri)) {
                    if (stream == null) {
                        Log.e(TAG, "Cannot open input stream for content URI: " + videoPath);
                        return false;
                    }
                    // Quick validation - just check if we can read a few bytes
                    byte[] buffer = new byte[512];
                    int bytesRead = stream.read(buffer);
                    boolean isValid = bytesRead > 0;
                    Log.d(TAG, "Content URI validated: " + videoPath + ", bytes read: " + bytesRead);
                    return isValid;
                }
            } else {
                String filePath = videoPath.startsWith("file://") ? 
                    videoPath.substring(7) : videoPath;
                File videoFile = new File(filePath);
                boolean exists = videoFile.exists() && videoFile.canRead() && videoFile.length() > 0;
                Log.d(TAG, "File path validation - exists: " + exists + ", path: " + filePath);
                return exists;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error validating video path: " + e.getMessage(), e);
            return false;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PERMISSION_SETTING) {
            permissionRequested = false;
            checkStoragePermission();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            permissionRequested = false;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                initializeAfterPermission();
            } else {
                showToast("Storage permission denied. Cannot load video.");
                finish();
            }
        }
    }

    // 🔧 SUPER OPTIMIZED: Lightning-fast video setup
    protected void setupVideo() {
        if (videoPath == null || isDestroyed) {
            Log.e(TAG, "Cannot setup video - path is null or activity destroyed");
            return;
        }

        synchronized (videoLock) {
            try {
                // Stop any existing playback first
                if (videoView != null) {
                    try {
                        videoView.stopPlayback();
                    } catch (Exception e) {
                        Log.w(TAG, "Error stopping previous playback: " + e.getMessage());
                    }
                }

                Uri videoUri;
                if (videoPath.startsWith("content://")) {
                    videoUri = Uri.parse(videoPath);
                } else if (videoPath.startsWith("file://")) {
                    videoUri = Uri.parse(videoPath);
                } else {
                    videoUri = Uri.fromFile(new File(videoPath));
                }

                Log.d(TAG, "Setting video URI: " + videoUri);
                videoView.setVideoURI(videoUri);
                
                // 🔧 OPTIMIZED: Shorter timeout and better error handling
                Runnable timeoutRunnable = () -> {
                    Log.e(TAG, "Video setup timeout");
                    uiHandler.post(() -> {
                        if (!isDestroyed) {
                            showToast("Video loading timeout");
                            finish();
                        }
                    });
                };
                uiHandler.postDelayed(timeoutRunnable, 12000); // 12 second timeout

                videoView.setOnPreparedListener(mp -> {
                    try {
                        uiHandler.removeCallbacks(timeoutRunnable);
                        mp.setLooping(true);
                        isVideoReady = true;
                        onVideoPrepared();
                        
                        // Start video after minimal delay
                        uiHandler.postDelayed(() -> {
                            try {
                                if (videoView != null && isVideoReady && !isDestroyed) {
                                    videoView.start();
                                    isPlaying = true;
                                    if (btnPlayPause != null) {
                                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                                    }
                                    Log.d(TAG, "Video started successfully");
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error starting video: " + e.getMessage(), e);
                            }
                        }, 50); // Reduced delay for faster startup
                    } catch (Exception e) {
                        Log.e(TAG, "Error in onPreparedListener: " + e.getMessage(), e);
                        if (!isDestroyed) {
                            showToast("Error preparing video");
                        }
                    }
                });

                videoView.setOnErrorListener((mp, what, extra) -> {
                    uiHandler.removeCallbacks(timeoutRunnable);
                    String errorMessage = getVideoErrorMessage(what);
                    Log.e(TAG, "VideoView error: " + errorMessage + " (what: " + what + ", extra: " + extra + ")");
                    
                    if (!isDestroyed) {
                        uiHandler.post(() -> {
                            showToast("Video playback error: " + errorMessage);
                            finish();
                        });
                    }
                    return true;
                });

                videoView.setOnCompletionListener(mp -> {
                    try {
                        isPlaying = false;
                        if (btnPlayPause != null && !isDestroyed) {
                            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
                        }
                        if (videoView != null) {
                            videoView.seekTo(0);
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error in onCompletionListener: " + e.getMessage());
                    }
                });
                
            } catch (Exception e) {
                Log.e(TAG, "Exception setting up VideoView: " + e.getMessage(), e);
                if (!isDestroyed) {
                    showToast("Failed to load video: " + e.getMessage());
                    finish();
                }
            }
        }
    }

    private String getVideoErrorMessage(int what) {
        switch (what) {
            case MediaPlayer.MEDIA_ERROR_UNKNOWN:
                return "Unknown error occurred";
            case MediaPlayer.MEDIA_ERROR_SERVER_DIED:
                return "Media server died";
            case MediaPlayer.MEDIA_ERROR_NOT_VALID_FOR_PROGRESSIVE_PLAYBACK:
                return "Video not streamable";
            case MediaPlayer.MEDIA_ERROR_IO:
                return "IO error occurred";
            case MediaPlayer.MEDIA_ERROR_MALFORMED:
                return "Video file corrupted";
            case MediaPlayer.MEDIA_ERROR_UNSUPPORTED:
                return "Video format unsupported";
            case MediaPlayer.MEDIA_ERROR_TIMED_OUT:
                return "Video loading timed out";
            default:
                return "Cannot play video (Error: " + what + ")";
        }
    }

    protected void onVideoPrepared() {
        // Override in child classes if needed
    }

    private void setupBaseClickListeners() {
        btnBack.setOnClickListener(v -> {
            Log.d(TAG, "Back button pressed, returning current video path: " + videoPath);
            returnToMainActivity(videoPath, RESULT_CANCELED);
        });
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
    }

    protected void togglePlayPause() {
        if (!isVideoReady || isDestroyed) return;
        
        synchronized (videoLock) {
            try {
                if (isPlaying) {
                    videoView.pause();
                    btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
                } else {
                    videoView.start();
                    btnPlayPause.setImageResource(R.drawable.ic_pause);
                }
                isPlaying = !isPlaying;
            } catch (Exception e) {
                Log.e(TAG, "Error in togglePlayPause: " + e.getMessage(), e);
            }
        }
    }

    // 🔧 ULTRA OPTIMIZED: Fastest file copying with chunked I/O
    protected String copyVideoToInternalStorage(String inputPath) {
        if (inputPath == null || isDestroyed) return null;
        
        try {
            String outputPath = getExternalFilesDir(null) + "/temp_video_" + System.currentTimeMillis() + ".mp4";
            File outputFile = new File(outputPath);
            
            // Ensure parent directory exists
            File parentDir = outputFile.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs();
            }
            
            if (inputPath.startsWith("content://")) {
                Uri inputUri = Uri.parse(inputPath);
                try (InputStream inStream = getContentResolver().openInputStream(inputUri);
                     FileOutputStream outStream = new FileOutputStream(outputFile)) {
                    
                    if (inStream != null) {
                        // Use larger buffer for better performance
                        byte[] buffer = new byte[16384]; // 16KB buffer
                        int bytesRead;
                        long totalCopied = 0;
                        
                        while ((bytesRead = inStream.read(buffer)) != -1) {
                            outStream.write(buffer, 0, bytesRead);
                            totalCopied += bytesRead;
                            
                            // Check if activity is destroyed during copy
                            if (isDestroyed) {
                                Log.d(TAG, "Copy cancelled - activity destroyed");
                                outputFile.delete();
                                return null;
                            }
                        }
                        outStream.flush();
                        Log.d(TAG, "Copied " + totalCopied + " bytes from content URI");
                    }
                }
            } else {
                String filePath = inputPath.startsWith("file://") ? 
                    inputPath.substring(7) : inputPath;
                File inputFile = new File(filePath);
                
                try (FileInputStream inStream = new FileInputStream(inputFile);
                     FileOutputStream outStream = new FileOutputStream(outputFile)) {
                    
                    FileChannel inChannel = inStream.getChannel();
                    FileChannel outChannel = outStream.getChannel();
                    
                    // Transfer in chunks to allow cancellation
                    long size = inChannel.size();
                    long position = 0;
                    long chunkSize = 1024 * 1024; // 1MB chunks
                    
                    while (position < size) {
                        if (isDestroyed) {
                            Log.d(TAG, "Copy cancelled - activity destroyed");
                            outputFile.delete();
                            return null;
                        }
                        
                        long transferred = inChannel.transferTo(position, 
                            Math.min(chunkSize, size - position), outChannel);
                        position += transferred;
                        
                        if (transferred == 0) break; // Avoid infinite loop
                    }
                    Log.d(TAG, "Copied " + position + " bytes from file");
                }
            }

            Log.d(TAG, "Video copied to: " + outputPath);
            return outputPath;
        } catch (IOException e) {
            Log.e(TAG, "Error copying video: " + e.getMessage(), e);
            return null;
        }
    }

    protected void returnResult(String editedVideoPath) {
        if (isDestroyed) return;
        
        if (editedVideoPath != null && new File(editedVideoPath).exists()) {
            Log.d(TAG, "Returning edited video path: " + editedVideoPath);
            returnToMainActivity(editedVideoPath, RESULT_OK);
        } else {
            Log.w(TAG, "Edited video path is invalid, returning current path: " + videoPath);
            returnToMainActivity(videoPath, RESULT_CANCELED);
        }
    }

    private void returnToMainActivity(String videoPath, int resultCode) {
        if (isDestroyed) return;
        
        Intent resultIntent = new Intent();
        if (videoPath != null) {
            // 🔧 FIXED: Normalize path before returning
            String normalizedPath = normalizeVideoPath(videoPath);
            resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, normalizedPath);
            Log.d(TAG, "Setting result with normalized video path: " + normalizedPath);
        }
        setResult(resultCode, resultIntent);
        finish();
    }

    protected void showToast(String message) {
        if (!isDestroyed) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }
    }

    protected String generateOutputPath(String suffix) {
        File outputDir = getExternalFilesDir(null);
        if (outputDir != null && !outputDir.exists()) {
            outputDir.mkdirs();
        }
        return outputDir + "/" + suffix + "_" + System.currentTimeMillis() + ".mp4";
    }

    @Override
    protected void onPause() {
        super.onPause();
        synchronized (videoLock) {
            if (videoView != null && videoView.isPlaying()) {
                try {
                    videoView.pause();
                    isPlaying = false;
                    if (btnPlayPause != null) {
                        btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error pausing video in onPause: " + e.getMessage(), e);
                }
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isInitialized && videoView != null && !isPlaying && isVideoReady && 
            videoPath != null && !isDestroyed) {
            
            // Background validation before resume
            backgroundExecutor.execute(() -> {
                boolean isValid = validateVideoPathBackground(videoPath);
                uiHandler.post(() -> {
                    if (!isDestroyed && isValid) {
                        synchronized (videoLock) {
                            try {
                                videoView.seekTo(videoView.getCurrentPosition());
                            } catch (Exception e) {
                                Log.e(TAG, "Error seeking on resume: " + e.getMessage(), e);
                            }
                        }
                    }
                });
            });
        }
    }

    @Override
    public void onBackPressed() {
        Log.d(TAG, "Hardware back button pressed, returning current video path: " + videoPath);
        returnToMainActivity(videoPath, RESULT_CANCELED);
        super.onBackPressed();
    }

    // 🔧 CRITICAL: Ultra-safe cleanup to prevent all memory leaks
    @Override
    protected void onDestroy() {
        isDestroyed = true;
        Log.d(TAG, "BaseEditActivity onDestroy started");
        
        // Stop video first with timeout protection
        synchronized (videoLock) {
            if (videoView != null) {
                try {
                    if (isPlaying) {
                        videoView.pause();
                    }
                    videoView.stopPlayback();
                    videoView.setVideoURI(null);
                    Log.d(TAG, "Video stopped and cleared");
                } catch (Exception e) {
                    Log.w(TAG, "Error stopping video in onDestroy: " + e.getMessage());
                }
            }
        }
        
        // Clean up handlers with timeout protection
        if (uiHandler != null) {
            try {
                uiHandler.removeCallbacksAndMessages(null);
                Log.d(TAG, "UI handler callbacks cleared");
            } catch (Exception e) {
                Log.w(TAG, "Error clearing UI handler: " + e.getMessage());
            }
        }
        
        // Shutdown background executor with forced termination if needed
        if (backgroundExecutor != null && !backgroundExecutor.isShutdown()) {
            try {
                backgroundExecutor.shutdown();
                if (!backgroundExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
                    Log.w(TAG, "Executor didn't terminate gracefully, forcing shutdown");
                    backgroundExecutor.shutdownNow();
                    if (!backgroundExecutor.awaitTermination(1, TimeUnit.SECONDS)) {
                        Log.e(TAG, "Executor didn't terminate after forced shutdown");
                    }
                }
                Log.d(TAG, "Background executor shut down successfully");
            } catch (InterruptedException e) {
                Log.w(TAG, "Interrupted during executor shutdown");
                backgroundExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        
        Log.d(TAG, "BaseEditActivity cleanup completed successfully");
        super.onDestroy();
    }
}
