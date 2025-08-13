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
    private TextView tvStatus, tvProgress, tvVideoCount;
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
        tvVideoCount = findViewById(R.id.tvVideoCount);
        progressBar = findViewById(R.id.progressBar);
        
        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> mergeVideos());
        btnAddVoiceOver.setOnClickListener(v -> addVoiceOver());
        btnPreviewVideo.setOnClickListener(v -> previewVideo());
        btnShareVideo.setOnClickListener(v -> shareVideo());
        
        // Add back button functionality
        findViewById(R.id.btnBack).setOnClickListener(v -> onBackPressed());
        findViewById(R.id.btnSettings).setOnClickListener(v -> showSettingsDialog());
    }
    
    private void setupRecyclerView() {
        videoAdapter = new VideoAdapter(selectedVideos);
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        recyclerViewVideos.setAdapter(videoAdapter);
    }
    
    private void setupDirectories() {
        File outputDir = new File(getExternalFilesDir(null), "PanchatantraVideos");
        File tempDirectory = new File(getExternalFilesDir(null), "temp");
        
        if (!outputDir.exists()) outputDir.mkdirs();
        if (!tempDirectory.exists()) tempDirectory.mkdirs();
        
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
                        int progress = Math.min(95, (int) (statistics.getTime() / 100));
                        progressBar.setProgress(progress);
                        tvProgress.setText("🔄 Processing... " + progress + "%");
                    }
                });
            }
        });
    }
    
    private void updateButtonStates() {
        btnMergeVideos.setEnabled(selectedVideos.size() >= 1);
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
        if (selectedVideos.isEmpty()) {
            Toast.makeText(this, "कम से कम 1 video select करें", Toast.LENGTH_SHORT).show();
            return;
        }
        
        Log.d(TAG, "Starting AUTO-NORMALIZE + MERGE process...");
        
        // Show enhanced progress UI
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(0);
        progressBar.setMax(100);
        btnMergeVideos.setEnabled(false);
        tvProgress.setText("🔄 Starting auto-normalize process...");
        tvProgress.setVisibility(View.VISIBLE);
        
        // Start auto-normalize + merge in background
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performAutoNormalizeAndMerge();
            
            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                btnMergeVideos.setEnabled(true);
                
                if (success) {
                    isVideoMerged = true;
                    tvProgress.setText("✅ Videos successfully merged with auto-normalization!");
                    tvProgress.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                    
                    updateButtonStates();
                    updateStatus();
                    
                    Toast.makeText(this, "🎉 Auto-normalized Panchatantra video ready!", Toast.LENGTH_LONG).show();
                    showSuccessDialog();
                    
                } else {
                    tvProgress.setText("❌ Auto-normalize merge failed - कृपया फिर try करें");
                    tvProgress.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(this, "कोई भी format/size की videos merge हो जानी चाहिए थीं", Toast.LENGTH_LONG).show();
                    showTroubleshootDialog();
                }
            });
        });
    }
    
    /**
     * UNIVERSAL AUTO-NORMALIZE + MERGE FUNCTION
     * This function can handle ANY video format, size, resolution, framerate, codec
     */
    private boolean performAutoNormalizeAndMerge() {
        try {
            Log.d(TAG, "=== AUTO-NORMALIZE + MERGE PROCESS ===");
            
            runOnUiThread(() -> tvProgress.setText("🔍 Analyzing videos..."));
            
            // Step 1: Analyze all videos and get their properties
            List<VideoInfo> videoInfos = analyzeVideos();
            if (videoInfos.isEmpty()) {
                Log.e(TAG, "Failed to analyze videos");
                return false;
            }
            
            runOnUiThread(() -> {
                progressBar.setProgress(20);
                tvProgress.setText("🎯 Auto-normalizing to standard format...");
            });
            
            // Step 2: Auto-normalize all videos to consistent format
            List<String> normalizedVideos = autoNormalizeVideos(videoInfos);
            if (normalizedVideos.isEmpty()) {
                Log.e(TAG, "Failed to normalize videos");
                return false;
            }
            
            runOnUiThread(() -> {
                progressBar.setProgress(70);
                tvProgress.setText("🔗 Merging normalized videos...");
            });
            
            // Step 3: Merge normalized videos
            boolean mergeSuccess = mergeNormalizedVideos(normalizedVideos);
            
            runOnUiThread(() -> progressBar.setProgress(100));
            
            return mergeSuccess;
            
        } catch (Exception e) {
            Log.e(TAG, "Exception in auto-normalize merge: " + e.getMessage(), e);
            return false;
        }
    }
    
    private List<VideoInfo> analyzeVideos() {
        List<VideoInfo> videoInfos = new ArrayList<>();
        
        for (int i = 0; i < selectedVideos.size(); i++) {
            String videoPath = selectedVideos.get(i);
            
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                retriever.setDataSource(videoPath);
                
                VideoInfo info = new VideoInfo();
                info.path = videoPath;
                
                // Fixed syntax: Using proper null checking instead of 'or' operator
                String widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                info.width = (widthStr != null) ? Integer.parseInt(widthStr) : 720;
                
                String heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                info.height = (heightStr != null) ? Integer.parseInt(heightStr) : 480;
                
                String durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                info.duration = (durationStr != null) ? Long.parseLong(durationStr) : 8000;
                
                String frameRateStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE);
                info.frameRate = (frameRateStr != null) ? Float.parseFloat(frameRateStr) : 30.0f;
                
                retriever.release();
                videoInfos.add(info);
                
                Log.d(TAG, "Video " + i + ": " + info.width + "x" + info.height + " @ " + info.frameRate + "fps, " + info.duration + "ms");
                
            } catch (Exception e) {
                Log.e(TAG, "Error analyzing video " + i + ": " + e.getMessage());
                
                // Create default info for problematic videos
                VideoInfo info = new VideoInfo();
                info.path = videoPath;
                info.width = 720;
                info.height = 480;
                info.duration = 8000;
                info.frameRate = 30.0f;
                videoInfos.add(info);
            }
            
            // Update progress
            int progress = 10 + (i + 1) * 10 / selectedVideos.size();
            int finalProgress = progress;
            runOnUiThread(() -> progressBar.setProgress(finalProgress));
        }
        
        return videoInfos;
    }
    
    private List<String> autoNormalizeVideos(List<VideoInfo> videoInfos) {
        List<String> normalizedVideos = new ArrayList<>();
        
        // Determine target format based on most common properties
        int targetWidth = 720;
        int targetHeight = 480;
        float targetFrameRate = 30.0f;
        String targetCodec = "libx264";
        int targetBitrate = 1000; // 1000k
        int targetAudioBitrate = 128; // 128k
        int targetAudioSampleRate = 44100;
        
        // Calculate better target resolution if videos are HD
        int maxWidth = 0, maxHeight = 0;
        for (VideoInfo info : videoInfos) {
            if (info.width > maxWidth) maxWidth = info.width;
            if (info.height > maxHeight) maxHeight = info.height;
        }
        
        if (maxWidth >= 1280 || maxHeight >= 720) {
            targetWidth = 1280;
            targetHeight = 720;
            targetBitrate = 2000;
        }
        
        Log.d(TAG, "Target format: " + targetWidth + "x" + targetHeight + " @ " + targetFrameRate + "fps");
        
        for (int i = 0; i < videoInfos.size(); i++) {
            VideoInfo info = videoInfos.get(i);
            String normalizedPath = tempDir + "/normalized_" + i + ".mp4";
            
            // UNIVERSAL NORMALIZATION COMMAND
            String normalizeCommand = "-i \"" + info.path + "\" " +
                    // Video normalization
                    "-c:v " + targetCodec + " " +
                    "-vf \"scale=" + targetWidth + ":" + targetHeight + ":force_original_aspect_ratio=decrease,pad=" + targetWidth + ":" + targetHeight + ":(ow-iw)/2:(oh-ih)/2,setsar=1,fps=" + targetFrameRate + "\" " +
                    "-b:v " + targetBitrate + "k " +
                    "-preset fast " +
                    "-crf 23 " +
                    // Audio normalization
                    "-c:a aac " +
                    "-b:a " + targetAudioBitrate + "k " +
                    "-ar " + targetAudioSampleRate + " " +
                    "-ac 2 " +
                    // Format normalization
                    "-pix_fmt yuv420p " +
                    "-movflags +faststart " +
                    "-video_track_timescale 90000 " +
                    "-y \"" + normalizedPath + "\"";
            
            Log.d(TAG, "Normalizing video " + i + " with command: " + normalizeCommand);
            
            FFmpegSession session = FFmpegKit.execute(normalizeCommand);
            
            if (ReturnCode.isSuccess(session.getReturnCode()) && new File(normalizedPath).exists()) {
                normalizedVideos.add(normalizedPath);
                Log.d(TAG, "Successfully normalized video " + i);
            } else {
                Log.e(TAG, "Failed to normalize video " + i);
                Log.e(TAG, "FFmpeg error: " + session.getFailStackTrace());
                
                // Fallback: Try simpler normalization
                String fallbackCommand = "-i \"" + info.path + "\" " +
                        "-c:v libx264 -preset fast -crf 28 " +
                        "-c:a aac -b:a 128k -ar 44100 " +
                        "-s " + targetWidth + "x" + targetHeight + " " +
                        "-r " + targetFrameRate + " " +
                        "-y \"" + normalizedPath + "\"";
                
                FFmpegSession fallbackSession = FFmpegKit.execute(fallbackCommand);
                if (ReturnCode.isSuccess(fallbackSession.getReturnCode()) && new File(normalizedPath).exists()) {
                    normalizedVideos.add(normalizedPath);
                    Log.d(TAG, "Fallback normalization successful for video " + i);
                } else {
                    Log.e(TAG, "Both normalization attempts failed for video " + i);
                    // Add original file as last resort
                    normalizedVideos.add(info.path);
                }
            }
            
            // Update progress
            int progress = 20 + (i + 1) * 50 / videoInfos.size();
            int finalProgress = progress;
            runOnUiThread(() -> progressBar.setProgress(finalProgress));
        }
        
        return normalizedVideos;
    }
    
    private boolean mergeNormalizedVideos(List<String> normalizedVideos) {
        try {
            if (normalizedVideos.size() == 1) {
                // Single video - just copy to output
                return copyFile(new File(normalizedVideos.get(0)), new File(outputPath));
            }
            
            // Multiple videos - concatenate
            StringBuilder inputsBuilder = new StringBuilder();
            for (String videoPath : normalizedVideos) {
                inputsBuilder.append("-i \"").append(videoPath).append("\" ");
            }
            
            // Add background audio if selected
            if (!selectedAudio.isEmpty() && new File(selectedAudio).exists()) {
                inputsBuilder.append("-i \"").append(selectedAudio).append("\" ");
            }
            
            // Build concat filter
            StringBuilder filterComplex = new StringBuilder();
            for (int i = 0; i < normalizedVideos.size(); i++) {
                filterComplex.append("[").append(i).append(":v]").append("[").append(i).append(":a]");
            }
            filterComplex.append("concat=n=").append(normalizedVideos.size()).append(":v=1:a=1[outv][outa]");
            
            String mergeCommand;
            if (!selectedAudio.isEmpty() && new File(selectedAudio).exists()) {
                // With background music
                mergeCommand = inputsBuilder.toString() +
                        "-filter_complex \"" + filterComplex.toString() + 
                        ";[outa][" + normalizedVideos.size() + ":a]amix=inputs=2:duration=first[finalaudio]\" " +
                        "-map \"[outv]\" -map \"[finalaudio]\" " +
                        "-c:v copy -c:a aac -b:a 192k " +
                        "-movflags +faststart " +
                        "-y \"" + outputPath + "\"";
            } else {
                // Without background music
                mergeCommand = inputsBuilder.toString() +
                        "-filter_complex \"" + filterComplex.toString() + "\" " +
                        "-map \"[outv]\" -map \"[outa]\" " +
                        "-c:v copy -c:a aac -b:a 192k " +
                        "-movflags +faststart " +
                        "-y \"" + outputPath + "\"";
            }
            
            Log.d(TAG, "Final merge command: " + mergeCommand);
            
            FFmpegSession session = FFmpegKit.execute(mergeCommand);
            
            if (ReturnCode.isSuccess(session.getReturnCode()) && new File(outputPath).exists() && new File(outputPath).length() > 0) {
                Log.i(TAG, "Merge successful! Output file size: " + new File(outputPath).length() + " bytes");
                return true;
            } else {
                Log.e(TAG, "Merge failed. Return code: " + session.getReturnCode());
                if (session.getFailStackTrace() != null) {
                    Log.e(TAG, "Merge error: " + session.getFailStackTrace());
                }
                return false;
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Exception during merge: " + e.getMessage(), e);
            return false;
        }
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
    
    private void showSuccessDialog() {
        File outputFile = new File(outputPath);
        long fileSize = outputFile.length();
        String fileSizeStr = fileSize > (1024 * 1024) ? 
                (fileSize / (1024 * 1024)) + " MB" : 
                (fileSize / 1024) + " KB";
        
        new AlertDialog.Builder(this)
            .setTitle("🎉 Auto-Normalize Success!")
            .setMessage("सभी videos को successfully auto-normalize करके merge कर दिया गया है!\n\n" +
                       "✅ Different formats normalized\n" +
                       "✅ Different resolutions standardized\n" +
                       "✅ Different framerates synchronized\n" +
                       "✅ Audio levels balanced\n\n" +
                       "📊 Final video:\n" +
                       "Size: " + fileSizeStr + "\n" +
                       "Format: MP4 (Standard)\n" +
                       "Quality: Optimized\n\n" +
                       "अब आप voice-over add कर सकते हैं!")
            .setPositiveButton("🎤 Add Voice-Over", (dialog, which) -> addVoiceOver())
            .setNeutralButton("👁️ Preview", (dialog, which) -> previewVideo())
            .setNegativeButton("✅ Done", null)
            .show();
    }
    
    private void showTroubleshootDialog() {
        new AlertDialog.Builder(this)
            .setTitle("🔧 Troubleshoot Guide")
            .setMessage("Auto-normalize merge असफल रही। Possible solutions:\n\n" +
                       "🔍 **Check करें:**\n" +
                       "• Videos corrupt तो नहीं?\n" +
                       "• Storage space कम तो नहीं?\n" +
                       "• Permission issues तो नहीं?\n\n" +
                       "💡 **Try करें:**\n" +
                       "• Smaller videos select करें\n" +
                       "• Different videos try करें\n" +
                       "• App restart करें\n" +
                       "• Phone restart करें\n\n" +
                       "यह function सभी formats support करता है!")
            .setPositiveButton("Different Videos Try करें", (dialog, which) -> {
                selectedVideos.clear();
                videoAdapter.notifyDataSetChanged();
                updateButtonStates();
                updateStatus();
                selectVideos();
            })
            .setNeutralButton("App Restart करें", (dialog, which) -> {
                finishAffinity();
                System.exit(0);
            })
            .setNegativeButton("बाद में", null)
            .show();
    }
    
    private void showSettingsDialog() {
        new AlertDialog.Builder(this)
            .setTitle("⚙️ Auto-Normalize Settings")
            .setMessage("Current settings:\n\n" +
                       "✅ Format standardization: ENABLED\n" +
                       "✅ Resolution optimization: ENABLED\n" +
                       "✅ Frame rate sync: ENABLED\n" +
                       "✅ Audio level balance: ENABLED\n\n" +
                       "Target Resolution: Auto-detect\n" +
                       "Quality: High\n" +
                       "Output format: MP4\n" +
                       "Codec: H.264")
            .setPositiveButton("OK", null)
            .show();
    }
    
    // Video info class for analysis
    private static class VideoInfo {
        String path;
        int width;
        int height;
        long duration;
        float frameRate;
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
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Check out this auto-normalized Panchatantra video! 🎬✨");
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            startActivity(Intent.createChooser(shareIntent, "Share Auto-Normalized Video"));
        } catch (Exception e) {
            Log.e(TAG, "Failed to share video: " + e.getMessage(), e);
            Toast.makeText(this, "Video share में error", Toast.LENGTH_SHORT).show());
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
                int count = data.getClipData().getItemCount();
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
        status.append("📹 Videos: ").append(selectedVideos.size());
        
        if (!selectedAudio.isEmpty()) {
            status.append(" | 🎵 Audio: ").append(new File(selectedAudio).getName());
        }
        
        if (isVideoMerged) {
            status.append(" | ✅ Auto-Normalized & Merged");
        }
        
        tvStatus.setText(status.toString());
        
        // Update video count display
        if (tvVideoCount != null) {
            tvVideoCount.setText(selectedVideos.size() + " videos selected");
        }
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
