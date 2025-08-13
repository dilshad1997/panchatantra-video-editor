package com.panchatantra.videoeditor;

import android.content.Intent;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.SessionState;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class VideoEditorActivity extends AppCompatActivity {
    
    private static final int PICK_VIDEOS_REQUEST = 1;
    private static final int PICK_AUDIO_REQUEST = 2;
    
    private RecyclerView recyclerViewVideos;
    private Button btnSelectVideos, btnSelectAudio, btnMergeVideos, btnAddVoiceOver, btnPreviewVideo;
    private TextView tvStatus, tvProgress;
    private ProgressBar progressBar;
    
    private VideoAdapter videoAdapter;
    private List<String> selectedVideos = new ArrayList<>();
    private String selectedAudio = "";
    private String outputPath;
    private String tempDir;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_editor);
        
        initViews();
        setupRecyclerView();
        setupDirectories();
    }
    
    private void initViews() {
        recyclerViewVideos = findViewById(R.id.recyclerViewVideos);
        btnSelectVideos = findViewById(R.id.btnSelectVideos);
        btnSelectAudio = findViewById(R.id.btnSelectAudio);
        btnMergeVideos = findViewById(R.id.btnMergeVideos);
        btnAddVoiceOver = findViewById(R.id.btnAddVoiceOver);
        btnPreviewVideo = findViewById(R.id.btnPreviewVideo);
        tvStatus = findViewById(R.id.tvStatus);
        tvProgress = findViewById(R.id.tvProgress);
        progressBar = findViewById(R.id.progressBar);
        
        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> startVideoMerging());
        btnAddVoiceOver.setOnClickListener(v -> addVoiceOver());
        btnPreviewVideo.setOnClickListener(v -> previewVideo());
    }
    
    private void setupRecyclerView() {
        videoAdapter = new VideoAdapter(selectedVideos);
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewVideos.setAdapter(videoAdapter);
    }
    
    private void setupDirectories() {
        File outputDir = new File(getExternalFilesDir(null), "PanchatantraVideos");
        File tempDirectory = new File(getExternalFilesDir(null), "temp");
        
        if (!outputDir.exists()) outputDir.mkdirs();
        if (!tempDirectory.exists()) tempDirectory.mkdirs();
        
        tempDir = tempDirectory.getAbsolutePath();
        outputPath = outputDir.getAbsolutePath() + "/panchatantra_story_" + System.currentTimeMillis() + ".mp4";
    }
    
    private void selectVideos() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(Intent.createChooser(intent, "Select 4 Videos for Story"), PICK_VIDEOS_REQUEST);
    }
    
    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        startActivityForResult(Intent.createChooser(intent, "Select Background Music"), PICK_AUDIO_REQUEST);
    }
    
    private void addVoiceOver() {
        if (new File(outputPath).exists()) {
            Intent intent = new Intent(this, VoiceOverActivity.class);
            intent.putExtra("video_path", outputPath);
            intent.putExtra("temp_dir", tempDir);
            startActivity(intent);
        } else {
            Toast.makeText(this, "Please merge videos first", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void previewVideo() {
        if (new File(outputPath).exists()) {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.fromFile(new File(outputPath)), "video/mp4");
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this, "No video player found", Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "No video to preview", Toast.LENGTH_SHORT).show();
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
        
        if (data.getClipData() != null) {
            // Multiple videos selected
            int count = Math.min(data.getClipData().getItemCount(), 4);
            for (int i = 0; i < count; i++) {
                Uri videoUri = data.getClipData().getItemAt(i).getUri();
                String videoPath = getRealPathFromUri(videoUri);
                if (videoPath != null) {
                    selectedVideos.add(videoPath);
                }
            }
        } else if (data.getData() != null) {
            // Single video selected
            Uri videoUri = data.getData();
            String videoPath = getRealPathFromUri(videoUri);
            if (videoPath != null) {
                selectedVideos.add(videoPath);
            }
        }
        
        videoAdapter.notifyDataSetChanged();
        updateStatus();
        
        if (selectedVideos.size() >= 2) {
            btnMergeVideos.setEnabled(true);
        }
    }
    
    private void handleAudioSelection(Intent data) {
        Uri audioUri = data.getData();
        selectedAudio = getRealPathFromUri(audioUri);
        if (selectedAudio != null) {
            updateStatus();
        }
    }
    
    private void updateStatus() {
        String status = "📹 Videos: " + selectedVideos.size() + "/4";
        if (!selectedAudio.isEmpty()) {
            status += " | 🎵 Audio: " + new File(selectedAudio).getName();
        }
        tvStatus.setText(status);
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
            Log.e("VideoEditor", "Error getting real path: " + e.getMessage());
        }
        return null;
    }
    
    private void startVideoMerging() {
        if (selectedVideos.size() < 2) {
            Toast.makeText(this, "Please select at least 2 videos", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Run video merging in background
        Executors.newSingleThreadExecutor().execute(() -> {
            runOnUiThread(() -> {
                progressBar.setVisibility(View.VISIBLE);
                btnMergeVideos.setEnabled(false);
                tvProgress.setText("🔄 Starting video merge...");
            });
            
            boolean success = mergeVideosWithFFmpeg();
            
            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                btnMergeVideos.setEnabled(true);
                
                if (success) {
                    tvProgress.setText("✅ Videos merged successfully!");
                    btnAddVoiceOver.setEnabled(true);
                    btnPreviewVideo.setEnabled(true);
                    Toast.makeText(this, "Panchatantra story video created!", Toast.LENGTH_LONG).show();
                } else {
                    tvProgress.setText("❌ Failed to merge videos");
                    Toast.makeText(this, "Video merge failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
    
    private boolean mergeVideosWithFFmpeg() {
        try {
            // Create filter complex string for concatenating videos
            StringBuilder filterComplex = new StringBuilder();
            StringBuilder inputsBuilder = new StringBuilder();
            
            // Add input files
            for (int i = 0; i < selectedVideos.size(); i++) {
                inputsBuilder.append("-i \"").append(selectedVideos.get(i)).append("\" ");
            }
            
            // Add background audio if selected
            if (!selectedAudio.isEmpty()) {
                inputsBuilder.append("-i \"").append(selectedAudio).append("\" ");
            }
            
            // Create concat filter
            filterComplex.append("[");
            for (int i = 0; i < selectedVideos.size(); i++) {
                filterComplex.append(i).append(":v").append(i).append(":a");
                if (i < selectedVideos.size() - 1) {
                    filterComplex.append("][");
                }
            }
            filterComplex.append("]concat=n=").append(selectedVideos.size()).append(":v=1:a=1[outv][outa]");
            
            // Build complete FFmpeg command
            String command;
            if (!selectedAudio.isEmpty()) {
                // With background music
                command = inputsBuilder.toString() + 
                         "-filter_complex \"" + filterComplex.toString() + 
                         ";[outa][" + selectedVideos.size() + ":a]amix=inputs=2:duration=first[finalaudio]\" " +
                         "-map \"[outv]\" -map \"[finalaudio]\" " +
                         "-c:v libx264 -preset medium -crf 23 " +
                         "-c:a aac -b:a 128k " +
                         "-y \"" + outputPath + "\"";
            } else {
                // Without background music
                command = inputsBuilder.toString() +
                         "-filter_complex \"" + filterComplex.toString() + "\" " +
                         "-map \"[outv]\" -map \"[outa]\" " +
                         "-c:v libx264 -preset medium -crf 23 " +
                         "-c:a aac -b:a 128k " +
                         "-y \"" + outputPath + "\"";
            }
            
            Log.d("FFmpegCommand", command);
            
            // Update progress
            runOnUiThread(() -> tvProgress.setText("🎬 Processing Panchatantra story..."));
            
            // Execute FFmpeg command
            FFmpegSession session = FFmpegKit.execute(command);
            
            // Check result
            if (ReturnCode.isSuccess(session.getReturnCode())) {
                Log.i("VideoMerge", "Video merge successful");
                
                // Update progress
                runOnUiThread(() -> tvProgress.setText("🎯 Finalizing video..."));
                
                return true;
            } else {
                Log.e("VideoMerge", "Video merge failed");
                Log.e("VideoMerge", "Return code: " + session.getReturnCode());
                Log.e("VideoMerge", "State: " + session.getState());
                
                if (session.getFailStackTrace() != null) {
                    Log.e("VideoMerge", "Error: " + session.getFailStackTrace());
                }
                
                return false;
            }
            
        } catch (Exception e) {
            Log.e("VideoMerge", "Exception during merge: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    private long getVideoDuration(String videoPath) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(videoPath);
            String time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return Long.parseLong(time);
        } catch (Exception e) {
            Log.e("VideoEditor", "Error getting duration: " + e.getMessage());
            return 15000; // Default 15 seconds
        } finally {
            try {
                retriever.release();
            } catch (Exception e) {
                Log.e("VideoEditor", "Error releasing retriever: " + e.getMessage());
            }
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Cleanup temp files
        cleanupTempFiles();
    }
    
    private void cleanupTempFiles() {
        try {
            File tempDirectory = new File(tempDir);
            if (tempDirectory.exists()) {
                File[] files = tempDirectory.listFiles();
                if (files != null) {
                    for (File file : files) {
                        if (file.isFile()) {
                            file.delete();
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e("VideoEditor", "Error cleaning temp files: " + e.getMessage());
        }
    }
}
