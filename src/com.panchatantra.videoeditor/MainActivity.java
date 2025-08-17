package com.panchatantra.videoeditor;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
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

public class MainActivity extends AppCompatActivity {

    public static final int REQUEST_EDIT_VIDEO = 100;
    public static final String EXTRA_VIDEO_PATH = "video_path";
    private static final int VIDEO_PICK_REQUEST = 101;
    private static final int REQUEST_STORAGE_PERMISSION = 100;
    private static final int REQUEST_PERMISSION_SETTING = 101;
    private static final String TAG = "MainActivity";
    
    private VideoView videoView;
    private ImageView playIcon;
    private TextView tvTimeStamp;
    private LinearLayout thumbnailContainer;
    
    // Editing buttons
    private Button btnTrim, btnMusic, btnFilter, btnEffect;
    private Button btnText, btnSticker, btnSpeed, btnEnhance;
    private Button btnRecord, btnRotate, btnFlip, btnCrop;
    
    // Control buttons
    private ImageButton btnBack;
    private Button btnSave;
    private ImageButton btnRewind, btnPlayPause, btnFastForward;
    private ImageButton btnHome, btnExport, btnShare;
    
    // Added button for video selection
    private Button btnPickVideo;
    
    private String currentVideoPath;
    private boolean isPlaying = false;
    private boolean permissionRequested = false; // Added to track permission request state

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        initViews();
        setupClickListeners();
        
        // Get video path from intent
        String videoPath = getIntent().getStringExtra(EXTRA_VIDEO_PATH);
        if (videoPath != null) {
            loadVideo(videoPath);
        } else {
            loadDefaultVideo();
        }
    }

    private void initViews() {
        // Original initialization
        videoView = findViewById(R.id.videoView);
        playIcon = findViewById(R.id.playIcon);
        tvTimeStamp = findViewById(R.id.tvTimeStamp);
        thumbnailContainer = findViewById(R.id.thumbnailContainer);
        
        // Top bar buttons
        btnBack = findViewById(R.id.btnBack);
        btnSave = findViewById(R.id.btnSave);
        
        // Video control buttons
        btnRewind = findViewById(R.id.btnRewind);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnFastForward = findViewById(R.id.btnFastForward);
        
        // Editing buttons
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
        
        // Bottom navigation buttons
        btnHome = findViewById(R.id.btnHome);
        btnExport = findViewById(R.id.btnExport);
        btnShare = findViewById(R.id.btnShare);
        
        // Added initialization
        btnPickVideo = findViewById(R.id.btnPickVideo);
    }

    private void setupClickListeners() {
        // Original click listeners
        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(this, VideoSelectionActivity.class);
            startActivity(intent);
            finish();
        });
        btnSave.setOnClickListener(v -> saveVideo());
        
        // Video controls
        playIcon.setOnClickListener(v -> togglePlayPause());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnRewind.setOnClickListener(v -> rewindVideo());
        btnFastForward.setOnClickListener(v -> fastForwardVideo());
        
        // Editing tools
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
        
        // Bottom navigation
        btnHome.setOnClickListener(v -> goToHome());
        btnExport.setOnClickListener(v -> exportVideo());
        btnShare.setOnClickListener(v -> shareVideo());
        
        // Added click listener
        btnPickVideo.setOnClickListener(v -> checkStoragePermission());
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
                Toast.makeText(this, "Storage permission is required to select videos.", Toast.LENGTH_LONG).show();
                ActivityCompat.requestPermissions(this, new String[]{permission}, REQUEST_STORAGE_PERMISSION);
            } else {
                Toast.makeText(this, "Please enable storage permission in app settings to select videos.", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, REQUEST_PERMISSION_SETTING);
            }
        } else {
            pickVideo();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            permissionRequested = false;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pickVideo();
            } else {
                Toast.makeText(this, "Storage permission denied. Cannot select video.", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == REQUEST_EDIT_VIDEO && resultCode == RESULT_OK) {
            if (data != null && data.hasExtra(EXTRA_VIDEO_PATH)) {
                String editedVideoPath = data.getStringExtra(EXTRA_VIDEO_PATH);
                loadVideo(editedVideoPath);
                Toast.makeText(this, "Video edited successfully", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == VIDEO_PICK_REQUEST && resultCode == RESULT_OK && data != null) {
            Uri videoUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(videoUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                currentVideoPath = videoUri.toString();
                loadVideo(currentVideoPath);
            } catch (Exception e) {
                Log.e(TAG, "Error handling video URI: " + e.getMessage());
                Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQUEST_PERMISSION_SETTING) {
            permissionRequested = false;
            checkStoragePermission();
        }
    }

    private void pickVideo() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        startActivityForResult(intent, VIDEO_PICK_REQUEST);
    }

    private void openEditingActivity(Class<?> activityClass, String toolName) {
        if (currentVideoPath == null) {
            Toast.makeText(this, "Please select a video first", Toast.LENGTH_SHORT).show();
            return;
        }
        
        Intent intent = new Intent(this, activityClass);
        intent.putExtra(EXTRA_VIDEO_PATH, currentVideoPath);
        intent.putExtra("tool_name", toolName);
        startActivityForResult(intent, REQUEST_EDIT_VIDEO);
    }

    private void loadDefaultVideo() {
        // Original method
        tvTimeStamp.setText("[ 00:00 / 00:00 ]");
        Toast.makeText(this, "Please select a video to start editing", Toast.LENGTH_SHORT).show();
    }

    private void loadVideo(String videoPath) {
        currentVideoPath = videoPath;
        
        if (videoPath != null) {
            try {
                Uri videoUri = Uri.parse(videoPath);
                videoView.setVideoURI(videoUri);
                
                videoView.setOnPreparedListener(mp -> {
                    mp.setLooping(true); // Added for looping
                    playIcon.setVisibility(View.VISIBLE);
                    updateVideoInfo();
                    generateThumbnails();
                    // Auto-start video
                    videoView.start();
                    isPlaying = true;
                    btnPlayPause.setImageResource(R.drawable.ic_pause);
                    playIcon.setVisibility(View.GONE);
                });
                
                videoView.setOnCompletionListener(mp -> {
                    isPlaying = false;
                    playIcon.setVisibility(View.VISIBLE);
                    btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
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
                    return true;
                });
            } catch (Exception e) {
                Log.e(TAG, "Exception loading video: " + e.getMessage());
                Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private void togglePlayPause() {
        // Original method
        if (currentVideoPath == null) {
            Toast.makeText(this, "No video loaded", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (isPlaying) {
            videoView.pause();
            playIcon.setVisibility(View.VISIBLE);
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        } else {
            videoView.start();
            playIcon.setVisibility(View.GONE);
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
        isPlaying = !isPlaying;
    }

    private void rewindVideo() {
        // Original method
        if (videoView != null && currentVideoPath != null) {
            int currentPos = videoView.getCurrentPosition();
            videoView.seekTo(Math.max(0, currentPos - 10000)); // Rewind 10 seconds
        }
    }

    private void fastForwardVideo() {
        // Original method
        if (videoView != null && currentVideoPath != null) {
            int currentPos = videoView.getCurrentPosition();
            int duration = videoView.getDuration();
            videoView.seekTo(Math.min(duration, currentPos + 10000)); // Forward 10 seconds
        }
    }

    private void updateVideoInfo() {
        // Original method
        if (currentVideoPath != null) {
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                retriever.setDataSource(currentVideoPath);
                String duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                
                if (duration != null) {
                    long durationMs = Long.parseLong(duration);
                    String formattedDuration = formatTime(durationMs);
                    tvTimeStamp.setText("[ 00:00 / " + formattedDuration + " ]");
                }
                
                retriever.release();
            } catch (Exception e) {
                e.printStackTrace();
                tvTimeStamp.setText("[ 00:00 / 00:00 ]");
            }
        }
    }

    private void generateThumbnails() {
        // Original method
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
        // Original method
        int seconds = (int) (milliseconds / 1000);
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void saveVideo() {
        // Original method
        if (currentVideoPath != null) {
            Toast.makeText(this, "Video saved successfully", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "No video to save", Toast.LENGTH_SHORT).show();
        }
    }

    private void goToHome() {
        // Original method
        Intent intent = new Intent(this, VideoSelectionActivity.class);
        startActivity(intent);
        finish();
    }

    private void exportVideo() {
        // Original method
        if (currentVideoPath != null) {
            Toast.makeText(this, "Exporting video...", Toast.LENGTH_SHORT).show();
            // Implement video export functionality
        } else {
            Toast.makeText(this, "No video to export", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareVideo() {
        // Original method
        if (currentVideoPath != null) {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("video/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, Uri.parse(currentVideoPath));
            startActivity(Intent.createChooser(shareIntent, "Share Video"));
        } else {
            Toast.makeText(this, "No video to share", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onBackPressed() {
        // Original method
        Intent intent = new Intent(this, VideoSelectionActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
            isPlaying = false;
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
            playIcon.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (videoView != null && !isPlaying && currentVideoPath != null) {
            videoView.seekTo(videoView.getCurrentPosition());
        }
    }
}