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
import com.arthenica.ffmpegkit.FFmpegKitConfig;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.LogCallback;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.StatisticsCallback;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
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
        setupFFmpegLogging();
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
    
    private void setupFFmpegLogging() {
        FFmpegKitConfig.enableLogCallback(new LogCallback() {
            @Override
            public void apply(com.arthenica.ffmpegkit.Log log) {
                Log.d("FFmpeg", log.getMessage());
            }
        });
        
        FFmpegKitConfig.enableStatisticsCallback(new StatisticsCallback() {
            @Override
            public void apply(com.arthenica.ffmpegkit.Statistics statistics) {
                runOnUiThread(() -> {
                    if (progressBar.getVisibility() == View.VISIBLE) {
                        // Update progress based on time
                        int progress = Math.min(90, (int) (statistics.getTime() / 1000));
                        progressBar.setProgress(progress);
                        tvProgress.setText("🔄 Processing... " + progress + "%");
                    }
                });
            }
        });
    }
    
    private void updateButtonStates() {
        btnMergeVideos.setEnabled(selectedVideos.size() >= 2);
        btnAddVoiceOver.setEnabled(isVideoMerged && new File(outputPath).exists());
        btnPreviewVideo.setEnabled(isVideoMerged && new File(outputPath).exists());
        btnShareVideo.setEnabled(isVideoMerged && new File(outputPath).exists());
        
        btnMergeVideos.setAlpha(btnMergeVideos.isEnabled() ? 1.0f : 0.5f);
        btnAddVoiceOver.setAlpha(btnAddVoiceOver.isEnabled() ? 1.0f : 0.5f);
        btnPreviewVideo.setAlpha(btnPreviewVideo.isEnabled() ? 1.0f : 0.5f);
        btnShareVideo.setAlpha(btnShareVideo.isEnabled() ? 1.0f : 0.5f);
    }
    
    private void selectVideos() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(Intent.createChooser(intent, "Select Videos"), PICK_VIDEOS_REQUEST);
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
        
        Log.d(TAG, "Starting enhanced video merge process...");
        
        // Show progress UI
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(0);
        btnMergeVideos.setEnabled(false);
        tvProgress.setText("🔄 Videos को process कर रहे हैं...");
        tvProgress.setVisibility(View.VISIBLE);
        
        // Start merge in background thread
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performEnhancedVideoMerge();
            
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
                    showSuccessDialog();
                    
                } else {
                    tvProgress.setText("❌ Video merge failed - कृपया फिर try करें");
                    tvProgress.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(this, "Video merge नहीं हो सके. Different videos try करें", Toast.LENGTH_LONG).show();
                    
                    // Show detailed error dialog
                    showErrorDialog();
                }
            });
        });
    }
    
    private boolean performEnhancedVideoMerge() {
        try {
            Log.d(TAG, "=== Starting Enhanced Video Merge ===");
            
            // Step 1: Validate all input files
            if (!validateInputFiles()) {
                Log.e(TAG, "Input file validation failed");
                return false;
            }
            
            // Step 2: Copy videos to temp directory for processing
            List<String> tempVideos = copyVideosToTemp();
            if (tempVideos.isEmpty()) {
                Log.e(TAG, "Failed to copy videos to temp directory");
                return false;
            }
            
            // Step 3: Try different merge strategies
            return tryMultipleMergeStrategies(tempVideos);
            
        } catch (Exception e) {
            Log.e(TAG, "Exception in enhanced video merge: " + e.getMessage(), e);
            return false;
        }
    }
    
    private boolean validateInputFiles() {
        Log.d(TAG, "Validating " + selectedVideos.size() + " input files...");
        
        for (int i = 0; i < selectedVideos.size(); i++) {
            String videoPath = selectedVideos.get(i);
            File videoFile = new File(videoPath);
            
            if (!videoFile.exists()) {
                Log.e(TAG, "Video file does not exist: " + videoPath);
                return false;
            }
            
            if (videoFile.length() == 0) {
                Log.e(TAG, "Video file is empty: " + videoPath);
                return false;
            }
            
            // Check if video is readable
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                retriever.setDataSource(videoPath);
                String duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                retriever.release();
                
                Log.d(TAG, "Video " + i + " duration: " + duration + "ms");
                
                if (duration == null) {
                    Log.e(TAG, "Could not get duration for video: " + videoPath);
                    return false;
                }
            } catch (Exception e) {
                Log.e(TAG, "Error reading video metadata: " + videoPath, e);
                return false;
            }
        }
        
        Log.d(TAG, "All input files validated successfully");
        return true;
    }
    
    private List<String> copyVideosToTemp() {
        List<String> tempVideos = new ArrayList<>();
        
        try {
            for (int i = 0; i < selectedVideos.size(); i++) {
                String originalPath = selectedVideos.get(i);
                String tempPath = tempDir + "/temp_video_" + i + ".mp4";
                
                File originalFile = new File(originalPath);
                File tempFile = new File(tempPath);
                
                // Copy file to temp directory
                if (copyFile(originalFile, tempFile)) {
                    tempVideos.add(tempPath);
                    Log.d(TAG, "Copied to temp: " + tempPath);
                } else {
                    Log.e(TAG, "Failed to copy file: " + originalPath);
                    return new ArrayList<>(); // Return empty list on failure
                }
                
                // Update progress
                int progress = (i + 1) * 20 / selectedVideos.size();
                runOnUiThread(() -> {
                    progressBar.setProgress(progress);
                    tvProgress.setText("📁 Files copy कर रहे हैं... " + (i + 1) + "/" + selectedVideos.size());
                });
            }
        } catch (Exception e) {
            Log.e(TAG, "Error copying videos to temp: " + e.getMessage(), e);
            return new ArrayList<>();
        }
        
        return tempVideos;
    }
    
    private boolean copyFile(File source, File dest) {
        try {
            FileInputStream inStream = new FileInputStream(source);
            FileOutputStream outStream = new FileOutputStream(dest);
            FileChannel inChannel = inStream.getChannel();
            FileChannel outChannel = outStream.getChannel();
            
            inChannel.transferTo(0, inChannel.size(), outChannel);
            
            inStream.close();
            outStream.close();
            inChannel.close();
            outChannel.close();
            
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Error copying file: " + e.getMessage(), e);
            return false;
        }
    }
    
    private boolean tryMultipleMergeStrategies(List<String> tempVideos) {
        Log.d(TAG, "Trying multiple merge strategies...");
        
        // Strategy 1: Simple concatenation
        runOnUiThread(() -> tvProgress.setText("🔄 Strategy 1: Simple merge..."));
        if (trySimpleConcatenation(tempVideos)) {
            Log.d(TAG, "Simple concatenation successful");
            return true;
        }
        
        // Strategy 2: Re-encode all videos first
        runOnUiThread(() -> tvProgress.setText("🔄 Strategy 2: Re-encoding videos..."));
        if (tryReencodeAndMerge(tempVideos)) {
            Log.d(TAG, "Re-encode and merge successful");
            return true;
        }
        
        // Strategy 3: Scale all videos to same resolution
        runOnUiThread(() -> tvProgress.setText("🔄 Strategy 3: Scaling videos..."));
        if (tryScaleAndMerge(tempVideos)) {
            Log.d(TAG, "Scale and merge successful");
            return true;
        }
        
        Log.e(TAG, "All merge strategies failed");
        return false;
    }
    
    private boolean trySimpleConcatenation(List<String> tempVideos) {
        try {
            StringBuilder inputsBuilder = new StringBuilder();
            for (String videoPath : tempVideos) {
                inputsBuilder.append("-i \"").append(videoPath).append("\" ");
            }
            
            // Add background audio if available
            if (!selectedAudio.isEmpty() && new File(selectedAudio).exists()) {
                inputsBuilder.append("-i \"").append(selectedAudio).append("\" ");
            }
            
            // Simple concat filter
            StringBuilder filterComplex = new StringBuilder();
            for (int i = 0; i < tempVideos.size(); i++) {
                filterComplex.append("[").append(i).append(":v]").append("[").append(i).append(":a]");
            }
            filterComplex.append("concat=n=").append(tempVideos.size()).append(":v=1:a=1[outv][outa]");
            
            String command = inputsBuilder.toString() +
                           "-filter_complex \"" + filterComplex.toString() + "\" " +
                           "-map \"[outv]\" -map \"[outa]\" " +
                           "-c:v libx264 -preset fast -crf 23 " +
                           "-c:a aac -b:a 128k " +
                           "-y \"" + outputPath + "\"";
            
            Log.d(TAG, "Simple concat command: " + command);
            
            FFmpegSession session = FFmpegKit.execute(command);
            return ReturnCode.isSuccess(session.getReturnCode()) && new File(outputPath).length() > 0;
            
        } catch (Exception e) {
            Log.e(TAG, "Simple concatenation failed: " + e.getMessage(), e);
            return false;
        }
    }
    
    private boolean tryReencodeAndMerge(List<String> tempVideos) {
        try {
            List<String> reencodedVideos = new ArrayList<>();
            
            // Re-encode each video to consistent format
            for (int i = 0; i < tempVideos.size(); i++) {
                String inputVideo = tempVideos.get(i);
                String reencodedPath = tempDir + "/reencoded_" + i + ".mp4";
                
                String reencodeCommand = "-i \"" + inputVideo + "\" " +
                                       "-c:v libx264 -preset fast -crf 23 " +
                                       "-c:a aac -ar 44100 -b:a 128k " +
                                       "-r 30 -s 720x480 " +
                                       "-y \"" + reencodedPath + "\"";
                
                FFmpegSession session = FFmpegKit.execute(reencodeCommand);
                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    reencodedVideos.add(reencodedPath);
                    Log.d(TAG, "Re-encoded video " + i + " successfully");
                } else {
                    Log.e(TAG, "Failed to re-encode video " + i);
                    return false;
                }
                
                // Update progress
                int progress = 30 + (i + 1) * 40 / tempVideos.size();
                runOnUiThread(() -> progressBar.setProgress(progress));
            }
            
            // Now merge re-encoded videos
            return trySimpleConcatenation(reencodedVideos);
            
        } catch (Exception e) {
            Log.e(TAG, "Re-encode and merge failed: " + e.getMessage(), e);
            return false;
        }
    }
    
    private boolean tryScaleAndMerge(List<String> tempVideos) {
        try {
            // Create list file for concat demuxer
            String listFilePath = tempDir + "/filelist.txt";
            File listFile = new File(listFilePath);
            
            StringBuilder listContent = new StringBuilder();
            for (String videoPath : tempVideos) {
                listContent.append("file '").append(videoPath).append("'\n");
            }
            
            // Write list file
            java.io.FileWriter writer = new java.io.FileWriter(listFile);
            writer.write(listContent.toString());
            writer.close();
            
            // Use concat demuxer
            String command = "-f concat -safe 0 -i \"" + listFilePath + "\" " +
                           "-c:v libx264 -preset fast -crf 23 " +
                           "-c:a aac -b:a 128k " +
                           "-y \"" + outputPath + "\"";
            
            Log.d(TAG, "Concat demuxer command: " + command);
            
            FFmpegSession session = FFmpegKit.execute(command);
            return ReturnCode.isSuccess(session.getReturnCode()) && new File(outputPath).length() > 0;
            
        } catch (Exception e) {
            Log.e(TAG, "Scale and merge failed: " + e.getMessage(), e);
            return false;
        }
    }
    
    private void showSuccessDialog() {
        new AlertDialog.Builder(this)
            .setTitle("🎉 Success!")
            .setMessage("Panchatantra story video successfully बन गया है!\n\n" +
                       "File size: " + getFileSize(new File(outputPath)) + "\n" +
                       "Location: " + new File(outputPath).getName() + "\n\n" +
                       "अब आप voice-over add कर सकते हैं या video preview कर सकते हैं।")
            .setPositiveButton("Voice-Over Add करें", (dialog, which) -> addVoiceOver())
            .setNeutralButton("Preview करें", (dialog, which) -> previewVideo())
            .setNegativeButton("बाद में", null)
            .show();
    }
    
    private void showErrorDialog() {
        new AlertDialog.Builder(this)
            .setTitle("❌ Video Merge Failed")
            .setMessage("Video merge नहीं हो सके। संभावित कारण:\n\n" +
                       "• Videos different formats में हैं\n" +
                       "• Storage space कम है\n" +
                       "• Videos corrupt हैं\n" +
                       "• Permission issues हैं\n\n" +
                       "समाधान:\n" +
                       "• Different videos try करें\n" +
                       "• Storage space check करें\n" +
                       "• App restart करें")
            .setPositiveButton("Different Videos Select करें", (dialog, which) -> {
                selectedVideos.clear();
                videoAdapter.notifyDataSetChanged();
                updateButtonStates();
                updateStatus();
                selectVideos();
            })
            .setNegativeButton("बाद में", null)
            .show();
    }
    
    private String getFileSize(File file) {
        if (!file.exists()) return "0 MB";
        
        long bytes = file.length();
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return (bytes / (1024 * 1024)) + " MB";
    }
    
    private void addVoiceOver() {
        if (!isVideoMerged || !new File(outputPath).exists()) {
            Toast.makeText(this, "पहले videos merge करें", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            Intent intent = new Intent(this, VoiceOverActivity.class);
            intent.putExtra("video_path", outputPath);
            intent.putExtra("temp_dir", tempDir);
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Failed to start VoiceOverActivity: " + e.getMessage(), e);
            Toast.makeText(this, "Voice-over activity शुरू करने में error", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void previewVideo() {
        if (!isVideoMerged || !new File(outputPath).exists()) {
            Toast.makeText(this, "कोई video नहीं मिली", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            File videoFile = new File(outputPath);
            Uri videoUri;
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                videoUri = FileProvider.getUriForFile(this, getPackageName() + ".provider", videoFile);
            } else {
                videoUri = Uri.fromFile(videoFile);
            }
            
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(videoUri, "video/mp4");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
            } else {
                Toast.makeText(this, "Video player नहीं मिला", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to preview video: " + e.getMessage(), e);
            Toast.makeText(this, "Video preview में error", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void shareVideo() {
        if (!isVideoMerged || !new File(outputPath).exists()) {
            Toast.makeText(this, "Share करने के लिए कोई video नहीं", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            File videoFile = new File(outputPath);
            Uri videoUri;
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                videoUri = FileProvider.getUriForFile(this, getPackageName() + ".provider", videoFile);
            } else {
                videoUri = Uri.fromFile(videoFile);
            }
            
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("video/mp4");
            shareIntent.putExtra(Intent.EXTRA_STREAM, videoUri);
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Check out this Panchatantra story! 🎬");
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            startActivity(Intent.createChooser(shareIntent, "Share Panchatantra Video"));
        } catch (Exception e) {
            Log.e(TAG, "Failed to share video: " + e.getMessage(), e);
            Toast.makeText(this, "Video share में error", Toast.LENGTH_SHORT).show();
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
                int count = Math.min(data.getClipData().getItemCount(), 4);
                for (int i = 0; i < count; i++) {
                    Uri videoUri = data.getClipData().getItemAt(i).getUri();
                    String videoPath = getRealPathFromUri(videoUri);
                    if (videoPath != null && new File(videoPath).exists()) {
                        selectedVideos.add(videoPath);
                    }
                }
            } else if (data.getData() != null) {
                Uri videoUri = data.getData();
                String videoPath = getRealPathFromUri(videoUri);
                if (videoPath != null && new File(videoPath).exists()) {
                    selectedVideos.add(videoPath);
                }
            }
            
            videoAdapter.notifyDataSetChanged();
            updateStatus();
            updateButtonStates();
            
        } catch (Exception e) {
            Log.e(TAG, "Error in video selection: " + e.getMessage(), e);
            Toast.makeText(this, "Video selection में error", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void handleAudioSelection(Intent data) {
        try {
            Uri audioUri = data.getData();
            selectedAudio = getRealPathFromUri(audioUri);
            if (selectedAudio != null && new File(selectedAudio).exists()) {
                updateStatus();
            } else {
                selectedAudio = "";
                Toast.makeText(this, "Audio file access नहीं हो सका", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in audio selection: " + e.getMessage(), e);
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
            Log.e(TAG, "Error getting path from URI: " + e.getMessage(), e);
        }
        return null;
    }
    
    @Override
    protected void onResume() {
        super.onResume();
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
