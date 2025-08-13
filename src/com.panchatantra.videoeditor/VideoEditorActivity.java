package com.panchatantra.videoeditor;

import android.content.Intent;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class VideoEditorActivity extends AppCompatActivity {
    
    private static final String TAG = "VideoEditor";
    private static final int PICK_VIDEOS_REQUEST = 1;
    private static final int PICK_AUDIO_REQUEST = 2;
    
    private RecyclerView recyclerViewVideos;
    private Button btnSelectVideos, btnSelectAudio, btnMergeVideos, btnAddVoiceOver, btnPreviewVideo, btnShareVideo;
    private TextView tvStatus, tvProgress;
    private ProgressBar progressBar;
    
    private VideoAdapter videoAdapter;
    private List<String> selectedVideos = new ArrayList<>();
    private String selectedAudio = "";
    private String outputPath = "";
    private String tempDir;
    private boolean isVideoMerged = false;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_editor);
        
        initViews();
        setupRecyclerView();
        setupDirectories();
        updateButtonStates();
    }
    
    private void initViews() {
        recyclerViewVideos = findViewById(R.id.recyclerViewVideos);
        btnSelectVideos = findViewById(R.id.btnSelectVideos);
        btnSelectAudio = findViewById(R.id.btnSelectAudio);
        btnMergeVideos = findViewById(R.id.btnMergeVideos);
        btnAddVoiceOver = findViewById(R.id.btnAddVoiceOver);
        btnPreviewVideo = findViewById(R.id.btnPreviewVideo);
        btnShareVideo = findViewById(R.id.btnShareVideo);
        tvStatus = findViewById(R.id.tvStatus);
        tvProgress = findViewById(R.id.tvProgress);
        progressBar = findViewById(R.id.progressBar);
        
        // Set click listeners
        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> mergeVideos());
        btnAddVoiceOver.setOnClickListener(v -> addVoiceOver());
        btnPreviewVideo.setOnClickListener(v -> previewVideo());
        btnShareVideo.setOnClickListener(v -> shareVideo());
    }
    
    private void setupRecyclerView() {
        videoAdapter = new VideoAdapter(selectedVideos);
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewVideos.setAdapter(videoAdapter);
    }
    
    private void setupDirectories() {
        File outputDir = new File(getExternalFilesDir(null), "PanchatantraVideos");
        File tempDirectory = new File(getExternalFilesDir(null), "temp");
        
        if (!outputDir.exists()) {
            boolean created = outputDir.mkdirs();
            Log.d(TAG, "Output directory created: " + created);
        }
        if (!tempDirectory.exists()) {
            boolean created = tempDirectory.mkdirs();
            Log.d(TAG, "Temp directory created: " + created);
        }
        
        tempDir = tempDirectory.getAbsolutePath();
        outputPath = outputDir.getAbsolutePath() + "/panchatantra_story_" + System.currentTimeMillis() + ".mp4";
        
        Log.d(TAG, "Output path: " + outputPath);
        Log.d(TAG, "Temp dir: " + tempDir);
    }
    
    private void updateButtonStates() {
        // Update merge button state
        btnMergeVideos.setEnabled(selectedVideos.size() >= 2);
        
        // Update voice over button state
        btnAddVoiceOver.setEnabled(isVideoMerged && new File(outputPath).exists());
        
        // Update preview and share button states
        btnPreviewVideo.setEnabled(isVideoMerged && new File(outputPath).exists());
        btnShareVideo.setEnabled(isVideoMerged && new File(outputPath).exists());
        
        // Update alpha for visual feedback
        btnMergeVideos.setAlpha(btnMergeVideos.isEnabled() ? 1.0f : 0.5f);
        btnAddVoiceOver.setAlpha(btnAddVoiceOver.isEnabled() ? 1.0f : 0.5f);
        btnPreviewVideo.setAlpha(btnPreviewVideo.isEnabled() ? 1.0f : 0.5f);
        btnShareVideo.setAlpha(btnShareVideo.isEnabled() ? 1.0f : 0.5f);
    }
    
    private void selectVideos() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(Intent.createChooser(intent, "Select Videos for Panchatantra Story"), PICK_VIDEOS_REQUEST);
    }
    
    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        startActivityForResult(Intent.createChooser(intent, "Select Background Music"), PICK_AUDIO_REQUEST);
    }
    
    private void mergeVideos() {
        if (selectedVideos.size() < 2) {
            Toast.makeText(this, "कम से कम 2 videos select करें", Toast.LENGTH_SHORT).show();
            return;
        }
        
        Log.d(TAG, "Starting video merge process...");
        
        // Show progress
        progressBar.setVisibility(View.VISIBLE);
        btnMergeVideos.setEnabled(false);
        tvProgress.setText("🔄 Videos merge हो रहे हैं... कृपया wait करें");
        tvProgress.setVisibility(View.VISIBLE);
        
        // Start merge in background
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = mergeVideoFiles();
            
            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                btnMergeVideos.setEnabled(true);
                
                if (success) {
                    isVideoMerged = true;
                    tvProgress.setText("✅ Videos successfully merge हो गए!");
                    tvProgress.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                    
                    updateButtonStates();
                    updateStatus();
                    
                    Toast.makeText(this, "🎉 Panchatantra story video ready!", Toast.LENGTH_LONG).show();
                    
                    // Show success dialog
                    showSuccessDialog();
                } else {
                    tvProgress.setText("❌ Video merge failed - कृपया फिर try करें");
                    tvProgress.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(this, "Video merge नहीं हो सके", Toast.LENGTH_LONG).show();
                }
            });
        });
    }
    
    private boolean mergeVideoFiles() {
        try {
            Log.d(TAG, "Building FFmpeg command for " + selectedVideos.size() + " videos");
            
            // Prepare input command
            StringBuilder inputsBuilder = new StringBuilder();
            for (int i = 0; i < selectedVideos.size(); i++) {
                String videoPath = selectedVideos.get(i);
                Log.d(TAG, "Input video " + i + ": " + videoPath);
                
                if (!new File(videoPath).exists()) {
                    Log.e(TAG, "Video file does not exist: " + videoPath);
                    return false;
                }
                
                inputsBuilder.append("-i \"").append(videoPath).append("\" ");
            }
            
            // Add background audio if selected
            if (!selectedAudio.isEmpty() && new File(selectedAudio).exists()) {
                inputsBuilder.append("-i \"").append(selectedAudio).append("\" ");
                Log.d(TAG, "Added background audio: " + selectedAudio);
            }
            
            // Build filter complex for concatenation
            StringBuilder filterComplex = new StringBuilder("[");
            for (int i = 0; i < selectedVideos.size(); i++) {
                filterComplex.append(i).append(":v").append(i).append(":a");
                if (i < selectedVideos.size() - 1) {
                    filterComplex.append("][");
                }
            }
            filterComplex.append("]concat=n=").append(selectedVideos.size()).append(":v=1:a=1[outv][outa]");
            
            // Build complete FFmpeg command
            String command;
            if (!selectedAudio.isEmpty() && new File(selectedAudio).exists()) {
                // With background music
                command = inputsBuilder.toString() + 
                         "-filter_complex \"" + filterComplex.toString() + 
                         ";[outa][" + selectedVideos.size() + ":a]amix=inputs=2:duration=first[finalaudio]\" " +
                         "-map \"[outv]\" -map \"[finalaudio]\" " +
                         "-c:v libx264 -preset fast -crf 23 " +
                         "-c:a aac -b:a 192k -ar 44100 " +
                         "-movflags +faststart " +
                         "-y \"" + outputPath + "\"";
            } else {
                // Without background music
                command = inputsBuilder.toString() +
                         "-filter_complex \"" + filterComplex.toString() + "\" " +
                         "-map \"[outv]\" -map \"[outa]\" " +
                         "-c:v libx264 -preset fast -crf 23 " +
                         "-c:a aac -b:a 192k -ar 44100 " +
                         "-movflags +faststart " +
                         "-y \"" + outputPath + "\"";
            }
            
            Log.d(TAG, "FFmpeg command: " + command);
            
            // Execute FFmpeg command
            FFmpegSession session = FFmpegKit.execute(command);
            
            // Check result
            if (ReturnCode.isSuccess(session.getReturnCode())) {
                Log.i(TAG, "Video merge successful");
                
                // Verify output file exists and has content
                File outputFile = new File(outputPath);
                if (outputFile.exists() && outputFile.length() > 0) {
                    Log.d(TAG, "Output file verified: " + outputFile.length() + " bytes");
                    return true;
                } else {
                    Log.e(TAG, "Output file is empty or doesn't exist");
                    return false;
                }
            } else {
                Log.e(TAG, "Video merge failed with return code: " + session.getReturnCode());
                if (session.getFailStackTrace() != null) {
                    Log.e(TAG, "FFmpeg error: " + session.getFailStackTrace());
                }
                return false;
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Exception during video merge: " + e.getMessage(), e);
            return false;
        }
    }
    
    private void showSuccessDialog() {
        new AlertDialog.Builder(this)
            .setTitle("🎉 Success!")
            .setMessage("Panchatantra story video successfully बन गया है!\n\nअब आप:\n• Voice-over add कर सकते हैं\n• Video preview कर सकते हैं\n• Video share कर सकते हैं")
            .setPositiveButton("Voice-Over Add करें", (dialog, which) -> {
                addVoiceOver();
            })
            .setNeutralButton("Preview करें", (dialog, which) -> {
                previewVideo();
            })
            .setNegativeButton("बाद में", null)
            .show();
    }
    
    private void addVoiceOver() {
        Log.d(TAG, "Add voice over button clicked");
        
        if (!isVideoMerged || !new File(outputPath).exists()) {
            Toast.makeText(this, "पहले videos merge करें", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            Intent intent = new Intent(this, VoiceOverActivity.class);
            intent.putExtra("video_path", outputPath);
            intent.putExtra("temp_dir", tempDir);
            
            Log.d(TAG, "Starting VoiceOverActivity with video: " + outputPath);
            startActivity(intent);
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to start VoiceOverActivity: " + e.getMessage(), e);
            Toast.makeText(this, "Voice-over activity शुरू करने में error", Toast.LENGTH_LONG).show();
        }
    }
    
    private void previewVideo() {
        Log.d(TAG, "Preview video button clicked");
        
        if (!isVideoMerged || !new File(outputPath).exists()) {
            Toast.makeText(this, "कोई video नहीं मिली preview करने के लिए", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            File videoFile = new File(outputPath);
            if (!videoFile.exists() || videoFile.length() == 0) {
                Toast.makeText(this, "Video file corrupt है", Toast.LENGTH_SHORT).show();
                return;
            }
            
            // Use FileProvider for Android 7+ compatibility
            Uri videoUri;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                videoUri = FileProvider.getUriForFile(this, getPackageName() + ".provider", videoFile);
            } else {
                videoUri = Uri.fromFile(videoFile);
            }
            
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(videoUri, "video/mp4");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
                Log.d(TAG, "Video preview started");
            } else {
                Toast.makeText(this, "Video player नहीं मिला", Toast.LENGTH_SHORT).show();
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to preview video: " + e.getMessage(), e);
            Toast.makeText(this, "Video preview करने में error", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void shareVideo() {
        Log.d(TAG, "Share video button clicked");
        
        if (!isVideoMerged || !new File(outputPath).exists()) {
            Toast.makeText(this, "Share करने के लिए कोई video नहीं", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            File videoFile = new File(outputPath);
            if (!videoFile.exists() || videoFile.length() == 0) {
                Toast.makeText(this, "Video file corrupt है", Toast.LENGTH_SHORT).show();
                return;
            }
            
            // Use FileProvider for sharing
            Uri videoUri;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                videoUri = FileProvider.getUriForFile(this, getPackageName() + ".provider", videoFile);
            } else {
                videoUri = Uri.fromFile(videoFile);
            }
            
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("video/mp4");
            shareIntent.putExtra(Intent.EXTRA_STREAM, videoUri);
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Check out this Panchatantra story video! 🎬");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Panchatantra Story Video");
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            Intent chooser = Intent.createChooser(shareIntent, "Share Panchatantra Video");
            if (chooser.resolveActivity(getPackageManager()) != null) {
                startActivity(chooser);
                Log.d(TAG, "Video share dialog opened");
            } else {
                Toast.makeText(this, "Share करने के लिए कोई app नहीं मिला", Toast.LENGTH_SHORT).show();
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to share video: " + e.getMessage(), e);
            Toast.makeText(this, "Video share करने में error", Toast.LENGTH_SHORT).show();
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
            }
        }
    }
    
    private void handleVideoSelection(Intent data) {
        selectedVideos.clear();
        
        try {
            if (data.getClipData() != null) {
                // Multiple videos selected
                int count = Math.min(data.getClipData().getItemCount(), 4);
                for (int i = 0; i < count; i++) {
                    Uri videoUri = data.getClipData().getItemAt(i).getUri();
                    String videoPath = getRealPathFromUri(videoUri);
                    if (videoPath != null && new File(videoPath).exists()) {
                        selectedVideos.add(videoPath);
                        Log.d(TAG, "Selected video: " + videoPath);
                    }
                }
            } else if (data.getData() != null) {
                // Single video selected
                Uri videoUri = data.getData();
                String videoPath = getRealPathFromUri(videoUri);
                if (videoPath != null && new File(videoPath).exists()) {
                    selectedVideos.add(videoPath);
                    Log.d(TAG, "Selected single video: " + videoPath);
                }
            }
            
            videoAdapter.notifyDataSetChanged();
            updateStatus();
            updateButtonStates();
            
        } catch (Exception e) {
            Log.e(TAG, "Error handling video selection: " + e.getMessage(), e);
            Toast.makeText(this, "Video selection में error", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void handleAudioSelection(Intent data) {
        try {
            Uri audioUri = data.getData();
            selectedAudio = getRealPathFromUri(audioUri);
            if (selectedAudio != null && new File(selectedAudio).exists()) {
                Log.d(TAG, "Selected audio: " + selectedAudio);
                updateStatus();
            } else {
                Toast.makeText(this, "Audio file access नहीं हो सका", Toast.LENGTH_SHORT).show();
                selectedAudio = "";
            }
        } catch (Exception e) {
            Log.e(TAG, "Error handling audio selection: " + e.getMessage(), e);
            Toast.makeText(this, "Audio selection में error", Toast.LENGTH_SHORT).show();
            selectedAudio = "";
        }
    }
    
    private void updateStatus() {
        StringBuilder status = new StringBuilder();
        status.append("📹 Videos: ").append(selectedVideos.size()).append("/4");
        
        if (!selectedAudio.isEmpty()) {
            status.append(" | 🎵 Audio: ").append(new File(selectedAudio).getName());
        }
        
        if (isVideoMerged) {
            status.append(" | ✅ Merged");
        }
        
        tvStatus.setText(status.toString());
    }
    
    private String getRealPathFromUri(Uri uri) {
        try {
            String[] projection = {MediaStore.MediaColumns.DATA};
            Cursor cursor = getContentResolver().query(uri, projection, null, null, null);
            if (cursor != null) {
                int column_index = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA);
                cursor.moveToFirst();
                String path = cursor.getString(column_index);
                cursor.close();
                return path;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting real path from URI: " + e.getMessage(), e);
        }
        return null;
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        // Update button states when returning from other activities
        updateButtonStates();
        updateStatus();
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        cleanupTempFiles();
    }
    
    private void cleanupTempFiles() {
        try {
            File tempDirectory = new File(tempDir);
            if (tempDirectory.exists()) {
                File[] files = tempDirectory.listFiles();
                if (files != null) {
                    for (File file : files) {
                        if (file.isFile() && file.delete()) {
                            Log.d(TAG, "Deleted temp file: " + file.getName());
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error cleaning temp files: " + e.getMessage(), e);
        }
    }
}
