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

import java.io.File;

public abstract class BaseEditActivity extends AppCompatActivity {

    protected VideoView videoView;
    protected ImageButton btnBack, btnPlayPause;
    protected String videoPath;
    protected boolean isPlaying = false;
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_PERMISSION_SETTING = 101;
    private static final String TAG = "BaseEditActivity";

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
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                showToast("Storage permission is required to access videos.");
                ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_STORAGE_PERMISSION);
            } else {
                // User previously denied with "Don't ask again"
                showToast("Please enable storage permission in app settings.");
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
            checkStoragePermission(); // Re-check permission after returning from settings
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission granted, proceed with video setup
                getVideoPath();
                setupVideo();
                setupBaseClickListeners();
                initSpecificViews();
                setupSpecificListeners();
            } else {
                showToast("Storage permission denied. Cannot load video.");
                finish();
            }
        }
    }

    private void getVideoPath() {
        Intent intent = getIntent();
        videoPath = intent.getStringExtra(MainActivity.EXTRA_VIDEO_PATH);

        if (videoPath == null) {
            Log.e(TAG, "Video path is null");
            showToast("No video selected");
            finish();
            return;
        }

        // Validate Uri
        try {
            Uri videoUri = Uri.parse(videoPath);
            // Take persistable URI permission if needed
            getContentResolver().takePersistableUriPermission(videoUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception e) {
            Log.e(TAG, "Invalid video URI: " + e.getMessage());
            showToast("Invalid video path");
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
                    // Auto-start video for better user experience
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
                    showToast(errorMessage);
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
                showToast("Failed to load video: " + e.getMessage());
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
        if (videoView != null && !isPlaying) {
            videoView.seekTo(videoView.getCurrentPosition());
        }
    }
}