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
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.io.File;

public abstract class BaseEditActivity extends AppCompatActivity {

    protected VideoView videoView;
    protected ImageButton btnBack, btnPlayPause;
    protected String videoPath;
    protected String originalVideoPath; // Store original path
    protected boolean isPlaying = false;
    protected boolean isVideoReady = false;
    protected Handler uiHandler;
    
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_PERMISSION_SETTING = 101;
    private static final String TAG = "BaseEditActivity";
    private boolean permissionRequested = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(getLayoutResId());

        uiHandler = new Handler(Looper.getMainLooper());
        initBaseViews();
        checkStoragePermission();
    }

    protected abstract int getLayoutResId();
    protected abstract void initSpecificViews();
    protected abstract void setupSpecificListeners();
    protected abstract void applyChanges();

    // New method for real-time preview
    protected void applyRealTimePreview() {
        // Override in child classes for real-time preview
    }

    private void initBaseViews() {
        videoView = findViewById(R.id.videoView);
        btnBack = findViewById(R.id.btnBack);
        btnPlayPause = findViewById(R.id.btnPlayPause);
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
                Toast.makeText(this, "Storage permission is required to access videos.", Toast.LENGTH_LONG).show();
                ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_STORAGE_PERMISSION);
            } else {
                Toast.makeText(this, "Please enable storage permission in app settings to load videos.", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, REQUEST_PERMISSION_SETTING);
            }
        } else {
            getVideoPath();
            setupVideo();
            setupBaseClickListeners();
            initSpecificViews();
            setupSpecificListeners();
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
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                permissionRequested = false;
                getVideoPath();
                setupVideo();
                setupBaseClickListeners();
                initSpecificViews();
                setupSpecificListeners();
            } else {
                permissionRequested = false;
                Toast.makeText(this, "Storage permission denied. Cannot load video.", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    private void getVideoPath() {
        Intent intent = getIntent();
        videoPath = intent.getStringExtra(MainActivity.EXTRA_VIDEO_PATH);
        originalVideoPath = videoPath; // Store original

        if (videoPath == null) {
            Log.e(TAG, "Video path is null");
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Validate video file existence
        try {
            if (videoPath.startsWith("content://")) {
                // Content URI - try to take persistable permission
                Uri videoUri = Uri.parse(videoPath);
                getContentResolver().takePersistableUriPermission(videoUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } else {
                // File path - check if file exists
                File videoFile = new File(videoPath);
                if (!videoFile.exists()) {
                    Log.e(TAG, "Video file does not exist: " + videoPath);
                    Toast.makeText(this, "Video file not found", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error validating video path: " + e.getMessage());
            Toast.makeText(this, "Invalid video path", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    protected void setupVideo() {
        if (videoPath != null) {
            try {
                Uri videoUri;
                if (videoPath.startsWith("content://")) {
                    videoUri = Uri.parse(videoPath);
                } else {
                    videoUri = Uri.fromFile(new File(videoPath));
                }
                
                videoView.setVideoURI(videoUri);

                videoView.setOnPreparedListener(mp -> {
                    mp.setLooping(true);
                    isVideoReady = true;
                    onVideoPrepared();
                    
                    // Auto-start video
                    uiHandler.postDelayed(() -> {
                        if (videoView != null) {
                            videoView.start();
                            isPlaying = true;
                            btnPlayPause.setImageResource(R.drawable.ic_pause);
                        }
                    }, 100);
                });

                videoView.setOnErrorListener((mp, what, extra) -> {
                    String errorMessage = getVideoErrorMessage(what);
                    Log.e(TAG, "VideoView error: " + errorMessage);
                    Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show();
                    finish();
                    return true;
                });

                videoView.setOnCompletionListener(mp -> {
                    isPlaying = false;
                    btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
                    videoView.seekTo(0);
                });

            } catch (Exception e) {
                Log.e(TAG, "Exception setting up VideoView: " + e.getMessage());
                Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    private String getVideoErrorMessage(int what) {
        switch (what) {
            case MediaPlayer.MEDIA_ERROR_UNKNOWN:
                return "Unknown error occurred while playing video";
            case MediaPlayer.MEDIA_ERROR_SERVER_DIED:
                return "Media server died";
            case MediaPlayer.MEDIA_ERROR_NOT_VALID_FOR_PROGRESSIVE_PLAYBACK:
                return "Video not valid for progressive playback";
            case MediaPlayer.MEDIA_ERROR_IO:
                return "IO error occurred";
            case MediaPlayer.MEDIA_ERROR_MALFORMED:
                return "Video file is malformed";
            case MediaPlayer.MEDIA_ERROR_UNSUPPORTED:
                return "Video format not supported";
            case MediaPlayer.MEDIA_ERROR_TIMED_OUT:
                return "Video loading timed out";
            default:
                return "Cannot play this video. Error code: " + what;
        }
    }

    protected void onVideoPrepared() {
        // Override in child classes if needed
    }

    private void setupBaseClickListeners() {
        btnBack.setOnClickListener(v -> {
            // Return to MainActivity with original video path
            Intent resultIntent = new Intent();
            resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, originalVideoPath);
            setResult(RESULT_CANCELED, resultIntent);
            finish();
        });
        
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
    }

    protected void togglePlayPause() {
        if (!isVideoReady) return;
        
        if (isPlaying) {
            videoView.pause();
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        } else {
            videoView.start();
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
        isPlaying = !isPlaying;
    }

    protected void returnResult(String editedVideoPath) {
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, editedVideoPath != null ? editedVideoPath : originalVideoPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    protected void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    protected String generateOutputPath(String suffix) {
        return getExternalFilesDir(null) + "/" + suffix + "_" + System.currentTimeMillis() + ".mp4";
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
            isPlaying = false;
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (videoView != null && !isPlaying && videoPath != null && isVideoReady) {
            videoView.seekTo(videoView.getCurrentPosition());
        }
    }

    @Override
    public void onBackPressed() {
        // Return to MainActivity with original video path
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, originalVideoPath);
        setResult(RESULT_CANCELED, resultIntent);
        finish();
    }
}