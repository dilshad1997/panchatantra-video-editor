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

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public abstract class BaseEditActivity extends AppCompatActivity {

    protected VideoView videoView;
    protected ImageButton btnBack, btnPlayPause;
    protected String videoPath;
    protected boolean isPlaying = false;
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_PERMISSION_SETTING = 101;
    private static final String TAG = "BaseEditActivity";
    private boolean permissionRequested = false; // Added to track permission request state

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(getLayoutResId());

        initBaseViews();
        checkStoragePermission();
    }

    protected abstract int getLayoutResId();

    protected abstract void initSpecificViews();

    protected abstract void setupSpecificListeners();

    protected abstract void applyChanges();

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
                // User denied with "Don't ask again" or first-time denial
                Toast.makeText(this, "Please enable storage permission in app settings to load videos.", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, REQUEST_PERMISSION_SETTING);
            }
        } else {
            // Permission granted, proceed with video setup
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
            permissionRequested = false; // Reset flag
            checkStoragePermission(); // Re-check permission after returning from settings
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                permissionRequested = false;
                // Permission granted, proceed with video setup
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

        if (videoPath == null) {
            Log.e(TAG, "Video path is null");
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Validate Uri
        try {
            Uri videoUri = Uri.parse(videoPath);
            getContentResolver().takePersistableUriPermission(videoUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception e) {
            Log.e(TAG, "Invalid video URI: " + e.getMessage());
            Toast.makeText(this, "Invalid video path", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    protected void setupVideo() {
        if (videoPath != null) {
            try {
                Uri videoUri = Uri.parse(videoPath);
                videoView.setVideoURI(videoUri);

                videoView.setOnPreparedListener(mp -> {
                    mp.setLooping(true); // Enable looping for preview
                    onVideoPrepared();
                    videoView.start();
                    isPlaying = true;
                    btnPlayPause.setImageResource(R.drawable.ic_pause);
                });

                videoView.setOnErrorListener((mp, what, extra) -> {
                    String errorMessage;
                    switch (what) {
                        case MediaPlayer.MEDIA_ERROR_UNKNOWN:
                            errorMessage = "Unknown error occurred while playing video";
                            break;
                        case MediaPlayer.MEDIA_ERROR_SERVER_DIED:
                            errorMessage = "Media server died";
                            break;
                        default:
                            errorMessage = "Cannot play this video. Error code: " + what + ", Extra: " + extra;
                    }
                    Log.e(TAG, "VideoView error: " + errorMessage);
                    Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show();
                    finish();
                    return true;
                });

                videoView.setOnCompletionListener(mp -> {
                    isPlaying = false;
                    btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
                    videoView.seekTo(0); // Reset to start for looping
                });

            } catch (Exception e) {
                Log.e(TAG, "Exception setting up VideoView: " + e.getMessage());
                Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    protected void onVideoPrepared() {
        // Override in child classes if needed
    }

    private void setupBaseClickListeners() {
        btnBack.setOnClickListener(v -> onBackPressed());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
    }

    protected void togglePlayPause() {
        if (isPlaying) {
            videoView.pause();
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        } else {
            videoView.start();
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
        isPlaying = !isPlaying;
    }

    protected void returnResult() {
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, videoPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    protected void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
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
        if (videoView != null && !isPlaying && videoPath != null) {
            videoView.seekTo(videoView.getCurrentPosition());
        }
    }
}