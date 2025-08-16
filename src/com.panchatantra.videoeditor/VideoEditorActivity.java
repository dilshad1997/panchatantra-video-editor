package com.panchatantra.videoeditor;

import android.Manifest;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class VideoEditorActivity extends AppCompatActivity {
    private static final String TAG = "VideoEditorActivity";
    private static final int PERMISSION_REQUEST_CODE = 1001;

    // Request codes for different activities
    private static final int PICK_VIDEOS_REQUEST = 1;
    private static final int PICK_AUDIO_REQUEST = 2;
    private static final int REQUEST_TEXT_OVERLAY = 100;
    private static final int REQUEST_CROP = 101;
    private static final int REQUEST_MERGE = 102;
    private static final int REQUEST_TRIM = 103;
    private static final int REQUEST_FILTER = 104;
    private static final int REQUEST_SPEED = 105;
    private static final int REQUEST_ROTATE = 106;
    private static final int REQUEST_VOICE_OVER = 107;

    // UI Components
    private RecyclerView recyclerViewVideos;
    private Button btnSelectVideos, btnSelectAudio, btnMergeVideos, btnAddVoiceOver;
    private Button btnAddFilters, btnAddText, btnSpeedControl, btnRotateFlip, btnExportOptions, btnSaveProject;
    private Button btnTrimCrop;
    private ImageView btnPlayPreview, btnPlayPause, btnPrevVideo, btnNextVideo;
    private TextView tvStatus, tvProgress, tvVideoCount, tvCurrentTime, tvTotalTime;
    private TextView tvProgressTitle, tvProgressDetail;
    private ProgressBar progressBar;
    private VideoView videoPreview;
    private ImageView ivVideoPreview;
    private LinearLayout progressSection;
    private SeekBar seekBarVideo;

    // Data variables
    private VideoAdapter videoAdapter;
    private List<String> selectedVideos = new ArrayList<>();
    private String selectedAudio = "";
    private String currentEditingVideo = "";
    private String tempDir;
    private String outputDir;
    private int currentVideoIndex = -1;
    
    // Media Player
    private MediaPlayer mediaPlayer;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable updateSeekBarRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_editor);

        checkPermissions();
        initViews();
        setupRecyclerView();
        setupDirectories();
        setupVideoPlayerControls();
        updateButtonStates();
    }

    private void checkPermissions() {
        String[] permissions = {
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.RECORD_AUDIO
        };
        
        List<String> permissionsNeeded = new ArrayList<>();
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(permission);
            }
        }
        
        if (!permissionsNeeded.isEmpty()) {
            ActivityCompat.requestPermissions(this, 
                permissionsNeeded.toArray(new String[0]), 
                PERMISSION_REQUEST_CODE);
        }
    }

    private void initViews() {
        // Video preview components
        videoPreview = findViewById(R.id.videoPreview);
        ivVideoPreview = findViewById(R.id.ivVideoPreview);
        btnPlayPreview = findViewById(R.id.btnPlayPreview);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnPrevVideo = findViewById(R.id.btnPrevVideo);
        btnNextVideo = findViewById(R.id.btnNextVideo);
        seekBarVideo = findViewById(R.id.seekBarVideo);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        tvVideoCount = findViewById(R.id.tvVideoCount);
        tvStatus = findViewById(R.id.tvStatus);

        // RecyclerView for video list
        recyclerViewVideos = findViewById(R.id.recyclerViewVideos);

        // Progress section
        progressSection = findViewById(R.id.progressSection);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);
        tvProgressTitle = findViewById(R.id.tvProgressTitle);
        tvProgressDetail = findViewById(R.id.tvProgressDetail);

        // Main editing buttons
        btnSelectVideos = findViewById(R.id.btnSelectVideos);
        btnSelectAudio = findViewById(R.id.btnSelectAudio);
        btnMergeVideos = findViewById(R.id.btnMergeVideos);
        btnAddVoiceOver = findViewById(R.id.btnAddVoiceOver);
        btnAddFilters = findViewById(R.id.btnAddFilters);
        btnAddText = findViewById(R.id.btnAddText);
        btnSpeedControl = findViewById(R.id.btnSpeedControl);
        btnRotateFlip = findViewById(R.id.btnRotateFlip);
        btnExportOptions = findViewById(R.id.btnExportOptions);
        btnSaveProject = findViewById(R.id.btnSaveProject);
        btnTrimCrop = findViewById(R.id.btnTrimCrop);

        // Set click listeners - Navigation to other activities only
        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> startMergeActivity());
        btnTrimCrop.setOnClickListener(v -> startTrimCropActivity());
        btnAddFilters.setOnClickListener(v -> startFilterActivity());
        btnAddText.setOnClickListener(v -> startTextOverlayActivity());
        btnSpeedControl.setOnClickListener(v -> startSpeedControlActivity());
        btnRotateFlip.setOnClickListener(v -> startRotateActivity());
        btnAddVoiceOver.setOnClickListener(v -> startVoiceOverActivity());
        btnExportOptions.setOnClickListener(v -> exportVideo());
        btnSaveProject.setOnClickListener(v -> saveProject());
        btnPlayPreview.setOnClickListener(v -> playPreview());
    }

    private void setupRecyclerView() {
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        videoAdapter = new VideoAdapter(selectedVideos, position -> {
            currentVideoIndex = position;
            currentEditingVideo = selectedVideos.get(position);
            updatePreview();
            updateButtonStates();
        });
        recyclerViewVideos.setAdapter(videoAdapter);
    }

    private void setupDirectories() {
        tempDir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) + "/Temp/";
        outputDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES) + "/PanchatantraEditor/";
        File temp = new File(tempDir);
        File output = new File(outputDir);
        if (!temp.exists()) temp.mkdirs();
        if (!output.exists()) output.mkdirs();
    }

    private void setupVideoPlayerControls() {
        updateSeekBarRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                        int currentPosition = mediaPlayer.getCurrentPosition();
                        seekBarVideo.setProgress(currentPosition);
                        tvCurrentTime.setText(formatDuration(currentPosition));
                    }
                } catch (IllegalStateException e) {
                    Log.e(TAG, "MediaPlayer state error: " + e.getMessage());
                }
                handler.postDelayed(this, 1000);
            }
        };

        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnPrevVideo.setOnClickListener(v -> playPreviousVideo());
        btnNextVideo.setOnClickListener(v -> playNextVideo());
        
        seekBarVideo.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && mediaPlayer != null) {
                    try {
                        mediaPlayer.seekTo(progress);
                    } catch (IllegalStateException e) {
                        Log.e(TAG, "MediaPlayer seek error: " + e.getMessage());
                    }
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        handler.postDelayed(updateSeekBarRunnable, 1000);
    }

    // Navigation methods to editing activities
    private void selectVideos() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, PICK_VIDEOS_REQUEST);
    }

    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, PICK_AUDIO_REQUEST);
    }

    private void startMergeActivity() {
        if (selectedVideos.isEmpty()) {
            Toast.makeText(this, "Please select videos first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedVideos.size() < 2) {
            Toast.makeText(this, "Please select at least 2 videos to merge", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, MergeActivity.class);
        intent.putStringArrayListExtra("video_paths", new ArrayList<>(selectedVideos));
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_MERGE);
    }

    private void startTrimCropActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, CropActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_CROP);
    }

    private void startFilterActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, FilterActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_FILTER);
    }

    private void startTextOverlayActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, TextOverlayActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_TEXT_OVERLAY);
    }

    private void startSpeedControlActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, SpeedControlActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_SPEED);
    }

    private void startRotateActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, RotateActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_ROTATE);
    }

    private void startVoiceOverActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, VoiceOverActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_VOICE_OVER);
    }

    // Handle results from editing activities
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (resultCode != RESULT_OK || data == null) return;
        
        switch (requestCode) {
            case PICK_VIDEOS_REQUEST:
                handleVideoSelection(data);
                break;
            case PICK_AUDIO_REQUEST:
                handleAudioSelection(data);
                break;
            case REQUEST_MERGE:
                handleMergeResult(data);
                break;
            case REQUEST_CROP:
            case REQUEST_TRIM:
                handleEditResult(data, "Crop/Trim");
                break;
            case REQUEST_FILTER:
                handleEditResult(data, "Filter");
                break;
            case REQUEST_TEXT_OVERLAY:
                handleEditResult(data, "Text Overlay");
                break;
            case REQUEST_SPEED:
                handleEditResult(data, "Speed Control");
                break;
            case REQUEST_ROTATE:
                handleEditResult(data, "Rotate/Flip");
                break;
            case REQUEST_VOICE_OVER:
                handleEditResult(data, "Voice Over");
                break;
        }
    }

    private void handleVideoSelection(Intent data) {
        if (data.getClipData() != null) {
            // Multiple videos selected
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                String path = getRealPathFromUri(uri);
                if (path != null) {
                    selectedVideos.add(path);
                }
            }
        } else if (data.getData() != null) {
            // Single video selected
            String path = getRealPathFromUri(data.getData());
            if (path != null) {
                selectedVideos.add(path);
            }
        }
        
        if (!selectedVideos.isEmpty()) {
            currentVideoIndex = 0;
            currentEditingVideo = selectedVideos.get(0);
            videoAdapter.notifyDataSetChanged();
            updatePreview();
            updateButtonStates();
            updateVideoCount();
            updateStatus(selectedVideos.size() + " video(s) loaded. Click any video to preview.");
        }
    }

    private void handleAudioSelection(Intent data) {
        String path = getRealPathFromUri(data.getData());
        if (path != null) {
            selectedAudio = path;
            Toast.makeText(this, "Audio selected: " + new File(path).getName(), Toast.LENGTH_SHORT).show();
        }
    }

    private void handleMergeResult(Intent data) {
        String outputPath = data.getStringExtra("output_path");
        if (outputPath != null) {
            // Replace all videos with merged video
            selectedVideos.clear();
            selectedVideos.add(outputPath);
            currentVideoIndex = 0;
            currentEditingVideo = outputPath;
            videoAdapter.notifyDataSetChanged();
            updatePreview();
            updateButtonStates();
            updateVideoCount();
            Toast.makeText(this, "Videos merged successfully", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleEditResult(Intent data, String operation) {
        String outputPath = data.getStringExtra("output_path");
        if (outputPath != null && currentVideoIndex >= 0) {
            // Replace current video with edited video
            selectedVideos.set(currentVideoIndex, outputPath);
            currentEditingVideo = outputPath;
            videoAdapter.notifyItemChanged(currentVideoIndex);
            updatePreview();
            Toast.makeText(this, operation + " applied successfully", Toast.LENGTH_SHORT).show();
        }
    }

    // Video player control methods
    private void playPreview() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video first", Toast.LENGTH_SHORT).show();
            return;
        }
        updatePreview();
        if (mediaPlayer != null) {
            try {
                mediaPlayer.start();
                btnPlayPause.setImageResource(android.R.drawable.ic_media_pause);
            } catch (IllegalStateException e) {
                Log.e(TAG, "MediaPlayer start error: " + e.getMessage());
            }
        }
    }

    private void togglePlayPause() {
        if (mediaPlayer == null) return;
        try {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.pause();
                btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
            } else {
                mediaPlayer.start();
                btnPlayPause.setImageResource(android.R.drawable.ic_media_pause);
            }
        } catch (IllegalStateException e) {
            Log.e(TAG, "MediaPlayer toggle error: " + e.getMessage());
            updatePreview();
        }
    }

    private void playPreviousVideo() {
        if (currentVideoIndex > 0) {
            currentVideoIndex--;
            currentEditingVideo = selectedVideos.get(currentVideoIndex);
            updatePreview();
            updateButtonStates();
        }
    }

    private void playNextVideo() {
        if (currentVideoIndex < selectedVideos.size() - 1) {
            currentVideoIndex++;
            currentEditingVideo = selectedVideos.get(currentVideoIndex);
            updatePreview();
            updateButtonStates();
        }
    }

    private void updatePreview() {
        if (currentEditingVideo.isEmpty()) {
            tvStatus.setText("No video selected");
            videoPreview.setVisibility(View.GONE);
            ivVideoPreview.setVisibility(View.VISIBLE);
            if (mediaPlayer != null) {
                mediaPlayer.release();
                mediaPlayer = null;
            }
            return;
        }

        videoPreview.setVideoPath(currentEditingVideo);
        videoPreview.setOnPreparedListener(mp -> {
            if (mediaPlayer != null) {
                mediaPlayer.release();
            }
            mediaPlayer = mp;
            seekBarVideo.setMax(mp.getDuration());
            tvTotalTime.setText("/ " + formatDuration(mp.getDuration()));
            btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
            ivVideoPreview.setVisibility(View.GONE);
            videoPreview.setVisibility(View.VISIBLE);
            tvStatus.setText("Ready to play: " + new File(currentEditingVideo).getName());
        });
        
        videoPreview.setOnCompletionListener(mp -> {
            btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
            try {
                mediaPlayer.seekTo(0);
                seekBarVideo.setProgress(0);
                tvCurrentTime.setText("00:00");
            } catch (IllegalStateException e) {
                Log.e(TAG, "MediaPlayer completion error: " + e.getMessage());
            }
        });
        
        videoPreview.setOnErrorListener((mp, what, extra) -> {
            Log.e(TAG, "MediaPlayer error: what=" + what + ", extra=" + extra);
            Toast.makeText(this, "Error playing video", Toast.LENGTH_SHORT).show();
            return true;
        });
        
        videoAdapter.notifyDataSetChanged();
    }

    // Export functionality
    private void exportVideo() {
        if (selectedVideos.isEmpty()) {
            Toast.makeText(this, "No videos to export", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (selectedVideos.size() == 1) {
            // Single video - copy to output directory
            String sourcePath = selectedVideos.get(0);
            String outputPath = outputDir + "Panchatantra_" + System.currentTimeMillis() + ".mp4";
            
            showProgress("Exporting Video", "Copying to gallery...");
            Executors.newSingleThreadExecutor().execute(() -> {
                boolean success = copyFile(sourcePath, outputPath);
                runOnUiThread(() -> {
                    hideProgress();
                    if (success) {
                        updateGallery(outputPath);
                        Toast.makeText(this, "Video exported successfully to gallery", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        } else {
            // Multiple videos - need to merge first
            Toast.makeText(this, "Please merge videos first before export", Toast.LENGTH_SHORT).show();
            startMergeActivity();
        }
    }

    private boolean copyFile(String sourcePath, String destPath) {
        try {
            FileInputStream fis = new FileInputStream(sourcePath);
            FileOutputStream fos = new FileOutputStream(destPath);
            
            byte[] buffer = new byte[1024];
            int length;
            while ((length = fis.read(buffer)) > 0) {
                fos.write(buffer, 0, length);
            }
            
            fis.close();
            fos.close();
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Copy failed: " + e.getMessage());
            return false;
        }
    }

    // Project management
    private void saveProject() {
        if (selectedVideos.isEmpty()) {
            Toast.makeText(this, "No project to save", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            JSONObject project = new JSONObject();
            project.put("name", "Panchatantra_Project_" + System.currentTimeMillis());
            project.put("created", System.currentTimeMillis());
            project.put("version", "1.0");
            
            JSONArray videos = new JSONArray();
            for (String videoPath : selectedVideos) {
                videos.put(videoPath);
            }
            project.put("videos", videos);
            
            if (!selectedAudio.isEmpty()) {
                project.put("audio", selectedAudio);
            }
            
            String projectFile = outputDir + "project_" + System.currentTimeMillis() + ".json";
            FileWriter writer = new FileWriter(projectFile);
            writer.write(project.toString(4));
            writer.close();
            
            Toast.makeText(this, "Project saved successfully", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Log.e(TAG, "Error saving project: " + e.getMessage());
            Toast.makeText(this, "Failed to save project", Toast.LENGTH_SHORT).show();
        }
    }

    // UI Update methods
    private void updateButtonStates() {
        boolean hasVideos = !selectedVideos.isEmpty();
        boolean hasCurrentVideo = !currentEditingVideo.isEmpty();
        
        // Enable/disable buttons based on video availability
        btnMergeVideos.setEnabled(hasVideos && selectedVideos.size() > 1);
        btnTrimCrop.setEnabled(hasCurrentVideo);
        btnAddFilters.setEnabled(hasCurrentVideo);
        btnAddText.setEnabled(hasCurrentVideo);
        btnSpeedControl.setEnabled(hasCurrentVideo);
        btnRotateFlip.setEnabled(hasCurrentVideo);
        btnAddVoiceOver.setEnabled(hasCurrentVideo);
        btnExportOptions.setEnabled(hasVideos);
        btnSaveProject.setEnabled(hasVideos);
        
        // Navigation buttons
        btnPrevVideo.setEnabled(currentVideoIndex > 0);
        btnNextVideo.setEnabled(currentVideoIndex < selectedVideos.size() - 1);
        
        // Update video counter with current position
        if (hasVideos) {
            tvVideoCount.setText((currentVideoIndex + 1) + " / " + selectedVideos.size() + " video(s)");
        } else {
            tvVideoCount.setText("0 video(s)");
        }
    }

    private void updateVideoCount() {
        if (!selectedVideos.isEmpty()) {
            tvVideoCount.setText((currentVideoIndex + 1) + " / " + selectedVideos.size() + " video(s)");
        } else {
            tvVideoCount.setText("0 video(s)");
        }
    }

    private void updateStatus(String status) {
        tvStatus.setText(status);
    }

    private void showProgress(String title, String detail) {
        progressSection.setVisibility(View.VISIBLE);
        tvProgressTitle.setText(title);
        tvProgressDetail.setText(detail);
        progressBar.setProgress(0);
        tvProgress.setText("0%");
    }

    private void hideProgress() {
        progressSection.setVisibility(View.GONE);
    }

    // Utility methods
    private String formatDuration(long milliseconds) {
        long seconds = milliseconds / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void updateGallery(String filePath) {
        Intent mediaScanIntent = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
        File file = new File(filePath);
        Uri contentUri = Uri.fromFile(file);
        mediaScanIntent.setData(contentUri);
        sendBroadcast(mediaScanIntent);
        
        // Add to MediaStore for better compatibility
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DATA, filePath);
        values.put(MediaStore.Video.Media.TITLE, file.getName());
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        values.put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000);
        getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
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
            Log.e(TAG, "Error getting path from URI: " + e.getMessage());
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

    // Lifecycle methods
    @Override
    protected void onResume() {
        super.onResume();
        updateButtonStates();
        updateVideoCount();
        if (!selectedVideos.isEmpty()) {
            updateStatus("Ready to edit " + selectedVideos.size() + " video(s)");
        } else {
            updateStatus("Select videos to start editing");
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
        }
        handler.removeCallbacks(updateSeekBarRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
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
                    long currentTime = System.currentTimeMillis();
                    for (File file : files) {
                        // Delete temp files older than 1 hour
                        if (file.isFile() && file.getName().startsWith("temp_") && 
                            (currentTime - file.lastModified()) > 3600000) {
                            if (!file.delete()) {
                                Log.w(TAG, "Could not delete temp file: " + file.getName());
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error cleaning up temp files: " + e.getMessage());
        }
    }
}
