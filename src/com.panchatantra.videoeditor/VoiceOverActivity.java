package com.panchatantra.videoeditor;

import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.Executors;

public class VoiceOverActivity extends AppCompatActivity {
    
    private Button btnRecord, btnStopRecord, btnPlay, btnStopPlay, btnSyncWithVideo, btnNextScript, btnPrevScript;
    private TextView tvRecordingStatus, tvScript, tvTimer;
    private SeekBar seekBarProgress;
    
    private MediaRecorder mediaRecorder;
    private MediaPlayer mediaPlayer;
    private String recordingPath;
    private String videoPath;
    private String tempDir;
    private String finalOutputPath;
    private boolean isRecording = false;
    private boolean isPlaying = false;
    
    private Handler timerHandler = new Handler(Looper.getMainLooper());
    private Runnable timerRunnable;
    private long recordingStartTime = 0;
    
    // Complete Panchatantra voice-over script with timing
    private final String[] voiceOverScript = {
        "एक समय की बात है, एक घने जंगल में एक चालाक लोमड़ी रहती थी। एक दिन वह भूखी-प्यासी जंगल में भटक रही थी कि अचानक उसकी नज़र एक ऊंचे पेड़ पर बैठे कौवे पर पड़ी। कौवे के मुंह में एक स्वादिष्ट रोटी का टुकड़ा था।",
        
        "चतुर लोमड़ी के मन में एक शैतानी योजना आई। वह पेड़ के नीचे जाकर मीठी आवाज़ में बोली - 'अरे वाह! कितना सुंदर कौवा है तू। तेरे काले पंख कितने चमकदार हैं! तेरी आवाज़ भी कितनी मधुर होगी।'",
        
        "लोमड़ी की तारीफ़ सुनकर कौवा बहुत खुश हुआ। उसे लगा कि सच में उसकी आवाज़ बहुत सुरीली है। अपना गुणगान दिखाने के लिए कौवे ने जोर से 'कांव-कांव' करना शुरू किया। और उसके मुंह से रोटी गिर गई।",
        
        "चालाक लोमड़ी तुरंत रोटी को दबोचकर खा गई और हंसती हुई बोली - 'अरे मूर्ख कौवे! तेरी आवाज़ तो बहुत भद्दी है।' इस कहानी से सीख मिलती है कि झूठी तारीफ़ पर कभी भरोसा नहीं करना चाहिए।"
    };
    
    private final String[] scriptTitles = {
        "🎬 Scene 1: शुरुआत (0-15 सेकंड)",
        "🎭 Scene 2: लोमड़ी की चालाकी (15-30 सेकंड)", 
        "😊 Scene 3: कौवे की मूर्खता (30-45 सेकंड)",
        "📖 Scene 4: अंत और सीख (45-60 सेकंड)"
    };
    
    private int currentScriptIndex = 0;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voice_over);
        
        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");
        
        initViews();
        setupRecordingPath();
        showCurrentScript();
        setupTimer();
    }
    
    private void initViews() {
        btnRecord = findViewById(R.id.btnRecord);
        btnStopRecord = findViewById(R.id.btnStopRecord);
        btnPlay = findViewById(R.id.btnPlay);
        btnStopPlay = findViewById(R.id.btnStopPlay);
        btnSyncWithVideo = findViewById(R.id.btnSyncWithVideo);
        btnNextScript = findViewById(R.id.btnNextScript);
        btnPrevScript = findViewById(R.id.btnPrevScript);
        tvRecordingStatus = findViewById(R.id.tvRecordingStatus);
        tvScript = findViewById(R.id.tvScript);
        tvTimer = findViewById(R.id.tvTimer);
        seekBarProgress = findViewById(R.id.seekBarProgress);
        
        btnRecord.setOnClickListener(v -> startRecording());
        btnStopRecord.setOnClickListener(v -> stopRecording());
        btnPlay.setOnClickListener(v -> playRecording());
        btnStopPlay.setOnClickListener(v -> stopPlayback());
        btnSyncWithVideo.setOnClickListener(v -> syncVoiceOverWithVideo());
        btnNextScript.setOnClickListener(v -> nextScript());
        btnPrevScript.setOnClickListener(v -> previousScript());
    }
    
    private void setupRecordingPath() {
        File recordingDir = new File(tempDir, "VoiceRecordings");
        if (!recordingDir.exists()) {
            recordingDir.mkdirs();
        }
        recordingPath = recordingDir.getAbsolutePath() + "/voice_part_" + (currentScriptIndex + 1) + "_" + System.currentTimeMillis() + ".3gp";
        
        // Final output path
        File outputDir = new File(getExternalFilesDir(null), "PanchatantraVideos");
        finalOutputPath = outputDir.getAbsolutePath() + "/final_panchatantra_" + System.currentTimeMillis() + ".mp4";
    }
    
    private void setupTimer() {
        timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecording) {
                    long elapsed = System.currentTimeMillis() - recordingStartTime;
                    long seconds = elapsed / 1000;
                    long minutes = seconds / 60;
                    seconds = seconds % 60;
                    
                    tvTimer.setText(String.format("⏱️ %02d:%02d", minutes, seconds));
                    
                    // Auto stop at 15 seconds for each scene
                    if (elapsed >= 15000) {
                        stopRecording();
                        Toast.makeText(VoiceOverActivity.this, "Auto-stopped at 15 seconds", Toast.LENGTH_SHORT).show();
                    } else {
                        timerHandler.postDelayed(this, 1000);
                    }
                }
            }
        };
    }
    
    private void showCurrentScript() {
        if (currentScriptIndex < voiceOverScript.length) {
            tvScript.setText(scriptTitles[currentScriptIndex] + "\n\n" + voiceOverScript[currentScriptIndex]);
            seekBarProgress.setProgress((currentScriptIndex * 100) / voiceOverScript.length);
            
            // Update recording path for current script
            setupRecordingPath();
            
            // Update navigation buttons
            btnPrevScript.setEnabled(currentScriptIndex > 0);
            btnNextScript.setEnabled(currentScriptIndex < voiceOverScript.length - 1);
        }
    }
    
    private void nextScript() {
        if (currentScriptIndex < voiceOverScript.length - 1) {
            currentScriptIndex++;
            showCurrentScript();
            resetRecordingState();
        }
    }
    
    private void previousScript() {
        if (currentScriptIndex > 0) {
            currentScriptIndex--;
            showCurrentScript();
            resetRecordingState();
        }
    }
    
    private void resetRecordingState() {
        tvRecordingStatus.setText("Ready to record Scene " + (currentScriptIndex + 1));
        tvTimer.setText("⏱️ 00:00");
        btnPlay.setEnabled(false);
        btnSyncWithVideo.setEnabled(false);
    }
    
    private void startRecording() {
        try {
            if (mediaRecorder != null) {
                mediaRecorder.release();
            }
            
            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            mediaRecorder.setOutputFile(recordingPath);
            
            mediaRecorder.prepare();
            mediaRecorder.start();
            
            isRecording = true;
            recordingStartTime = System.currentTimeMillis();
            
            btnRecord.setEnabled(false);
            btnStopRecord.setEnabled(true);
            btnNextScript.setEnabled(false);
            btnPrevScript.setEnabled(false);
            
            tvRecordingStatus.setText("🎤 Recording Scene " + (currentScriptIndex + 1) + "... Read script aloud");
            tvRecordingStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            
            // Start timer
            timerHandler.post(timerRunnable);
            
            Log.i("VoiceOver", "Recording started: " + recordingPath);
            
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Recording failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            resetRecordingState();
        }
    }
    
    private void stopRecording() {
        if (mediaRecorder != null && isRecording) {
            try {
                mediaRecorder.stop();
                mediaRecorder.release();
                mediaRecorder = null;
                
                isRecording = false;
                timerHandler.removeCallbacks(timerRunnable);
                
                btnRecord.setEnabled(true);
                btnStopRecord.setEnabled(false);
                btnPlay.setEnabled(true);
                btnNextScript.setEnabled(currentScriptIndex < voiceOverScript.length - 1);
                btnPrevScript.setEnabled(currentScriptIndex > 0);
                
                tvRecordingStatus.setText("✅ Scene " + (currentScriptIndex + 1) + " recorded successfully!");
                tvRecordingStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                
                // Enable sync if this is the last scene or user wants to test
                btnSyncWithVideo.setEnabled(true);
                
                Toast.makeText(this, "Scene " + (currentScriptIndex + 1) + " recording completed!", Toast.LENGTH_SHORT).show();
                Log.i("VoiceOver", "Recording stopped: " + recordingPath);
                
            } catch (RuntimeException e) {
                Log.e("VoiceOver", "Stop recording failed: " + e.getMessage());
                Toast.makeText(this, "Stop recording failed", Toast.LENGTH_SHORT).show();
            }
        }
    }
    
    private void playRecording() {
        if (recordingPath != null && new File(recordingPath).exists()) {
            try {
                if (mediaPlayer != null) {
                    mediaPlayer.release();
                }
                
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setDataSource(recordingPath);
                mediaPlayer.prepare();
                mediaPlayer.start();
                
                isPlaying = true;
                btnPlay.setEnabled(false);
                btnStopPlay.setEnabled(true);
                tvRecordingStatus.setText("🔊 Playing Scene " + (currentScriptIndex + 1) + " recording...");
                
                mediaPlayer.setOnCompletionListener(mp -> {
                    stopPlayback();
                    tvRecordingStatus.setText("✅ Playback completed");
                });
                
            } catch (IOException e) {
                Log.e("VoiceOver", "Playback failed: " + e.getMessage());
                Toast.makeText(this, "Playback failed", Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "No recording found. Please record first.", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void stopPlayback() {
        if (mediaPlayer != null && isPlaying) {
            try {
                mediaPlayer.stop();
                mediaPlayer.release();
                mediaPlayer = null;
                
                isPlaying = false;
                btnPlay.setEnabled(true);
                btnStopPlay.setEnabled(false);
            } catch (Exception e) {
                Log.e("VoiceOver", "Stop playback error: " + e.getMessage());
            }
        }
    }
    
    private void syncVoiceOverWithVideo() {
        if (videoPath == null || !new File(videoPath).exists()) {
            Toast.makeText(this, "Video file not found", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (recordingPath == null || !new File(recordingPath).exists()) {
            Toast.makeText(this, "No voice recording found", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Show progress
        btnSyncWithVideo.setEnabled(false);
        tvRecordingStatus.setText("🎬 Syncing voice-over with video...");
        
        // Run sync in background
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = addVoiceOverToVideo();
            
            runOnUiThread(() -> {
                btnSyncWithVideo.setEnabled(true);
                
                if (success) {
                    tvRecordingStatus.setText("🎉 Voice-over synced successfully!\n📁 Output: " + new File(finalOutputPath).getName());
                    tvRecordingStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                    Toast.makeText(this, "Panchatantra story with voice-over ready!", Toast.LENGTH_LONG).show();
                    
                    // Show preview option
                    showPreviewOption();
                } else {
                    tvRecordingStatus.setText("❌ Failed to sync voice-over");
                    tvRecordingStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(this, "Voice-over sync failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
    
    private boolean addVoiceOverToVideo() {
        try {
            // FFmpeg command to overlay voice-over on video
            String command = "-i \"" + videoPath + "\" " +
                           "-i \"" + recordingPath + "\" " +
                           "-filter_complex \"[0:a][1:a]amix=inputs=2:duration=first:dropout_transition=3\" " +
                           "-c:v copy -c:a aac -b:a 192k " +
                           "-y \"" + finalOutputPath + "\"";
            
            Log.d("FFmpegVoiceOver", "Command: " + command);
            
            // Execute FFmpeg command
            FFmpegSession session = FFmpegKit.execute(command);
            
            // Check result
            if (ReturnCode.isSuccess(session.getReturnCode())) {
                Log.i("VoiceOverSync", "Voice-over sync successful");
                return true;
            } else {
                Log.e("VoiceOverSync", "Voice-over sync failed");
                Log.e("VoiceOverSync", "Return code: " + session.getReturnCode());
                
                if (session.getFailStackTrace() != null) {
                    Log.e("VoiceOverSync", "Error: " + session.getFailStackTrace());
                }
                
                return false;
            }
            
        } catch (Exception e) {
            Log.e("VoiceOverSync", "Exception during voice-over sync: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    private void showPreviewOption() {
        Button btnPreview = new Button(this);
        btnPreview.setText("🎬 Preview Final Video");
        btnPreview.setOnClickListener(v -> {
            // Open video player
            try {
                android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW);
                intent.setDataAndType(android.net.Uri.fromFile(new File(finalOutputPath)), "video/mp4");
                intent.setFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this, "No video player found", Toast.LENGTH_SHORT).show();
            }
        });
        
        // Add to layout programmatically (you can also add to XML)
        btnPreview.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 
            150
        ));
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Cleanup resources
        if (mediaRecorder != null) {
            try {
                mediaRecorder.release();
            } catch (Exception e) {
                Log.e("VoiceOver", "Error releasing MediaRecorder: " + e.getMessage());
            }
        }
        
        if (mediaPlayer != null) {
            try {
                mediaPlayer.release();
            } catch (Exception e) {
                Log.e("VoiceOver", "Error releasing MediaPlayer: " + e.getMessage());
            }
        }
        
        if (timerHandler != null) {
            timerHandler.removeCallbacks(timerRunnable);
        }
    }
}
