package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MusicActivity extends BaseEditActivity {
    
    private static final String TAG = "MusicActivity";
    private static final int REQUEST_SELECT_MUSIC = 200;
    
    // UI Components
    private SeekBar volumeSeekBar;
    private TextView tvSelectedMusic, tvVolume;
    private Button btnSelectMusic, btnApply, btnRemoveMusic;
    private LinearLayout musicListContainer;
    
    // Data
    private String selectedMusicPath;
    private MediaPlayer musicPlayer;
    private int currentVolume = 50;
    private List<MusicItem> musicList;
    private boolean isProcessing = false;
    private ProgressDialog progressDialog;
    private ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_music;
    }

    @Override
    protected void initSpecificViews() {
        volumeSeekBar = findViewById(R.id.volumeSeekBar);
        tvSelectedMusic = findViewById(R.id.tvSelectedMusic);
        tvVolume = findViewById(R.id.tvVolume);
        btnSelectMusic = findViewById(R.id.btnSelectMusic);
        btnApply = findViewById(R.id.btnApply);
        btnRemoveMusic = findViewById(R.id.btnRemoveMusic);
        musicListContainer = findViewById(R.id.musicListContainer);
        
        setupMusicList();
        setupSeekBar();
    }

    @Override
    protected void setupSpecificListeners() {
        setupClickListeners();
    }

    private void setupMusicList() {
        musicList = new ArrayList<>();
        musicList.add(new MusicItem("Upbeat Pop", "upbeat_pop.mp3", "2:30"));
        musicList.add(new MusicItem("Chill Vibes", "chill_vibes.mp3", "3:15"));
        musicList.add(new MusicItem("Electronic Beat", "electronic_beat.mp3", "2:45"));
        musicList.add(new MusicItem("Acoustic Guitar", "acoustic_guitar.mp3", "3:00"));
        musicList.add(new MusicItem("Hip Hop Beat", "hip_hop_beat.mp3", "2:20"));
        
        populateMusicList();
    }

    private void populateMusicList() {
        musicListContainer.removeAllViews();
        
        for (MusicItem music : musicList) {
            View musicItemView = getLayoutInflater().inflate(R.layout.item_music, null);
            
            TextView tvMusicName = musicItemView.findViewById(R.id.tvMusicName);
            TextView tvMusicDuration = musicItemView.findViewById(R.id.tvMusicDuration);
            Button btnPreview = musicItemView.findViewById(R.id.btnPreview);
            Button btnSelect = musicItemView.findViewById(R.id.btnSelect);
            
            tvMusicName.setText(music.getName());
            tvMusicDuration.setText(music.getDuration());
            
            btnPreview.setOnClickListener(v -> previewMusic(music));
            btnSelect.setOnClickListener(v -> selectMusic(music));
            
            musicListContainer.addView(musicItemView);
        }
    }

    private void setupSeekBar() {
        volumeSeekBar.setMax(100);
        volumeSeekBar.setProgress(currentVolume);
        tvVolume.setText("Volume: " + currentVolume + "%");
        
        volumeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    currentVolume = progress;
                    tvVolume.setText("Volume: " + currentVolume + "%");
                    if (musicPlayer != null) {
                        float volume = currentVolume / 100.0f;
                        musicPlayer.setVolume(volume, volume);
                    }
                    applyRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void setupClickListeners() {
        btnSelectMusic.setOnClickListener(v -> selectCustomMusic());
        btnRemoveMusic.setOnClickListener(v -> removeMusic());
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) applyChanges();
        });
    }

    private void previewMusic(MusicItem music) {
        try {
            if (musicPlayer != null) {
                musicPlayer.release();
            }
            // Placeholder for actual music preview
            showToast("Previewing: " + music.getName() + " with volume: " + currentVolume + "%");
            applyRealTimePreview();
        } catch (Exception e) {
            Log.e(TAG, "Error playing music preview: " + e.getMessage(), e);
            showToast("Error playing music: " + e.getMessage());
        }
    }

    private void selectMusic(MusicItem music) {
        selectedMusicPath = music.getPath();
        tvSelectedMusic.setText("Selected: " + music.getName());
        applyRealTimePreview();
    }

    private void selectCustomMusic() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("audio/*");
        startActivityForResult(intent, REQUEST_SELECT_MUSIC);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == REQUEST_SELECT_MUSIC && resultCode == RESULT_OK && data != null) {
            selectedMusicPath = data.getData().toString();
            try {
                getContentResolver().takePersistableUriPermission(data.getData(), 
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
                tvSelectedMusic.setText("Selected: Custom Music");
                applyRealTimePreview();
            } catch (Exception e) {
                Log.e(TAG, "Error selecting music: " + e.getMessage(), e);
                showToast("Error selecting music: " + e.getMessage());
            }
        }
    }

    private void removeMusic() {
        selectedMusicPath = null;
        tvSelectedMusic.setText("No music selected");
        if (musicPlayer != null) {
            musicPlayer.release();
            musicPlayer = null;
        }
        applyRealTimePreview();
    }

    @Override
    protected void applyRealTimePreview() {
        String status = selectedMusicPath == null ? "No music" : "Selected music";
        // Real-time preview would be implemented here using FFmpeg/OpenGL
        Log.d(TAG, "Preview: " + status + ", Volume: " + currentVolume + "%");
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Processing in progress... Please wait");
            return;
        }

        if (selectedMusicPath == null) {
            showToast("Please select music first");
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        btnApply.setText("PROCESSING...");
        
        // Show progress dialog
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Adding music... Please wait");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("music");
                String inputPath = videoPath;
                
                // Handle content URI - copy to temp location if needed
                if (videoPath.startsWith("content://")) {
                    inputPath = copyVideoToInternalStorage(videoPath);
                    if (inputPath == null) {
                        throw new Exception("Failed to prepare video for processing");
                    }
                    Log.d(TAG, "Temp video file created: " + inputPath);
                }

                String musicInputPath = selectedMusicPath;
                // Handle music content URI
                if (selectedMusicPath.startsWith("content://")) {
                    musicInputPath = copyMusicToInternalStorage(selectedMusicPath);
                    if (musicInputPath == null) {
                        throw new Exception("Failed to prepare music for processing");
                    }
                    Log.d(TAG, "Temp music file created: " + musicInputPath);
                }

                final String finalVideoPath = inputPath;
                final String finalMusicPath = musicInputPath;
                final String finalOutputPath = outputPath;
                final String originalPath = videoPath;

                // Build FFmpeg command for audio mixing
                String ffmpegCmd = String.format(
                    "-y -i \"%s\" -i \"%s\" -filter_complex \"[1:a]volume=%f[a];[0:a][a]amix=inputs=2:duration=first:dropout_transition=2\" -c:v copy -c:a aac \"%s\"",
                    finalVideoPath, finalMusicPath, currentVolume / 100.0f, finalOutputPath);

                Log.d(TAG, "Executing FFmpeg: " + ffmpegCmd);

                // Execute FFmpeg
                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    try {
                        int returnCode = session.getReturnCode().getValue();
                        Log.d(TAG, "FFmpeg return code: " + returnCode);
                        
                        uiHandler.post(() -> {
                            try {
                                if (progressDialog != null && progressDialog.isShowing()) {
                                    progressDialog.dismiss();
                                }
                                
                                isProcessing = false;
                                setButtonsEnabled(true);
                                btnApply.setText("APPLY MUSIC");

                                if (ReturnCode.isSuccess(session.getReturnCode())) {
                                    File outputFile = new File(finalOutputPath);
                                    if (outputFile.exists() && outputFile.length() > 0) {
                                        Log.d(TAG, "Success! Output file size: " + outputFile.length());
                                        showToast("Music added successfully!");
                                        
                                        // Return to MainActivity
                                        Intent resultIntent = new Intent();
                                        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, finalOutputPath);
                                        resultIntent.putExtra("music_path", selectedMusicPath);
                                        resultIntent.putExtra("music_volume", currentVolume);
                                        setResult(RESULT_OK, resultIntent);
                                        finish();
                                    } else {
                                        Log.e(TAG, "Output file not created");
                                        showToast("Processing failed - no output");
                                        returnResult(originalPath);
                                    }
                                } else {
                                    Log.e(TAG, "FFmpeg failed with code: " + returnCode);
                                    showToast("Music addition failed");
                                    returnResult(originalPath);
                                }

                                // Cleanup temp files
                                cleanupTempFiles(finalVideoPath, finalMusicPath, originalPath);

                            } catch (Exception e) {
                                Log.e(TAG, "Error in UI callback: " + e.getMessage(), e);
                                returnResult(originalPath);
                            }
                        });
                        
                    } catch (Exception e) {
                        Log.e(TAG, "Error in FFmpeg callback: " + e.getMessage(), e);
                        uiHandler.post(() -> {
                            if (progressDialog != null && progressDialog.isShowing()) {
                                progressDialog.dismiss();
                            }
                            isProcessing = false;
                            setButtonsEnabled(true);
                            btnApply.setText("APPLY MUSIC");
                            showToast("Processing error");
                            returnResult(originalPath);
                        });
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Exception in applyChanges: " + e.getMessage(), e);
                uiHandler.post(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) {
                        progressDialog.dismiss();
                    }
                    isProcessing = false;
                    setButtonsEnabled(true);
                    btnApply.setText("APPLY MUSIC");
                    showToast("Error: " + e.getMessage());
                    returnResult(videoPath);
                });
            }
        });
    }

    private String copyMusicToInternalStorage(String musicPath) {
        try {
            String outputPath = getExternalFilesDir("temp") + "/temp_music_" + System.currentTimeMillis() + ".mp3";
            File outputFile = new File(outputPath);
            
            // Ensure parent directory exists
            File parentDir = outputFile.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs();
            }

            Uri musicUri = Uri.parse(musicPath);
            try (java.io.InputStream inStream = getContentResolver().openInputStream(musicUri);
                 java.io.FileOutputStream outStream = new java.io.FileOutputStream(outputFile)) {
                
                if (inStream != null) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    
                    while ((bytesRead = inStream.read(buffer)) != -1) {
                        outStream.write(buffer, 0, bytesRead);
                    }
                    
                    outStream.flush();
                    Log.d(TAG, "Music copied to: " + outputPath);
                    return outputPath;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error copying music: " + e.getMessage(), e);
        }
        return null;
    }

    private void cleanupTempFiles(String videoPath, String musicPath, String originalPath) {
        try {
            if (!videoPath.equals(originalPath)) {
                new File(videoPath).delete();
                Log.d(TAG, "Cleaned up temp video file");
            }
            if (!musicPath.equals(selectedMusicPath)) {
                new File(musicPath).delete();
                Log.d(TAG, "Cleaned up temp music file");
            }
        } catch (Exception e) {
            Log.w(TAG, "Error cleaning temp files: " + e.getMessage());
        }
    }

    private void setButtonsEnabled(boolean enabled) {
        btnSelectMusic.setEnabled(enabled);
        btnRemoveMusic.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        volumeSeekBar.setEnabled(enabled);
        btnBack.setEnabled(enabled);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (musicPlayer != null) {
            musicPlayer.release();
        }
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        if (executor != null && !executor.isShutdown()) {
            executor.shutdownNow();
        }
    }

    // Music item data class
    private static class MusicItem {
        private String name;
        private String path;
        private String duration;

        public MusicItem(String name, String path, String duration) {
            this.name = name;
            this.path = path;
            this.duration = duration;
        }

        public String getName() { return name; }
        public String getPath() { return path; }
        public String getDuration() { return duration; }
    }
}
