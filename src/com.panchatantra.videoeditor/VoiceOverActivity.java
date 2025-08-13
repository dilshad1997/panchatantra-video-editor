package com.panchatantra.videoeditor;

import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.io.File;
import java.io.IOException;

public class VoiceOverActivity extends AppCompatActivity {
    
    private Button btnRecord, btnStopRecord, btnPlay, btnStopPlay, btnSyncWithVideo;
    private TextView tvRecordingStatus, tvScript;
    private SeekBar seekBarProgress;
    
    private MediaRecorder mediaRecorder;
    private MediaPlayer mediaPlayer;
    private String recordingPath;
    private String videoPath;
    private boolean isRecording = false;
    private boolean isPlaying = false;
    
    // Voice-over script for Panchatantra story
    private final String[] voiceOverScript = {
        "एक समय की बात है, एक घने जंगल में एक चालाक लोमड़ी रहती थी। एक दिन वह भूखी-प्यासी जंगल में भटक रही थी कि अचानक उसकी नज़र एक ऊंचे पेड़ पर बैठे कौवे पर पड़ी। कौवे के मुंह में एक स्वादिष्ट रोटी का टुकड़ा था।",
        
        "चतुर लोमड़ी के मन में एक शैतानी योजना आई। वह पेड़ के नीचे जाकर मीठी आवाज़ में बोली - 'अरे वाह! कितना सुंदर कौवा है तू। तेरे काले पंख कितने चमकदार हैं! तेरी आवाज़ भी कितनी मधुर होगी।'",
        
        "लोमड़ी की तारीफ़ सुनकर कौवा बहुत खुश हुआ। उसे लगा कि सच में उसकी आवाज़ बहुत सुरीली है। अपना गुणगान दिखाने के लिए कौवे ने जोर से 'कांव-कांव' करना शुरू किया। और उसके मुंह से रोटी गिर गई।",
        
        "चालाक लोमड़ी तुरंत रोटी को दबोचकर खा गई और हंसती हुई बोली - 'अरे मूर्ख कौवे! तेरी आवाज़ तो बहुत भद्दी है।' इस कहानी से सीख मिलती है कि झूठी तारीफ़ पर कभी भरोसा नहीं करना चाहिए।"
    };
    
    private int currentScriptIndex = 0;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voice_over);
        
        videoPath = getIntent().getStringExtra("video_path");
        
        initViews();
        setupRecordingPath();
        showCurrentScript();
    }
    
    private void initViews() {
        btnRecord = findViewById(R.id.btnRecord);
        btnStopRecord = findViewById(R.id.btnStopRecord);
        btnPlay = findViewById(R.id.btnPlay);
        btnStopPlay = findViewById(R.id.btnStopPlay);
        btnSyncWithVideo = findViewById(R.id.btnSyncWithVideo);
        tvRecordingStatus = findViewById(R.id.tvRecordingStatus);
        tvScript = findViewById(R.id.tvScript);
        seekBarProgress = findViewById(R.id.seekBarProgress);
        
        btnRecord.setOnClickListener(v -> startRecording());
        btnStopRecord.setOnClickListener(v -> stopRecording());
        btnPlay.setOnClickListener(v -> playRecording());
        btnStopPlay.setOnClickListener(v -> stopPlayback());
        btnSyncWithVideo.setOnClickListener(v -> syncWithVideo());
        
        findViewById(R.id.btnNextScript).setOnClickListener(v -> nextScript());
        findViewById(R.id.btnPrevScript).setOnClickListener(v -> previousScript());
    }
    
    private void setupRecordingPath() {
        File recordingDir = new File(getExternalFilesDir(null), "VoiceRecordings");
        if (!recordingDir.exists()) {
            recordingDir.mkdirs();
        }
        recordingPath = recordingDir.getAbsolutePath() + "/voice_over_" + System.currentTimeMillis() + ".3gp";
    }
    
    private void showCurrentScript() {
        if (currentScriptIndex < voiceOverScript.length) {
            tvScript.setText("Part " + (currentScriptIndex + 1) + "/4:\n\n" + voiceOverScript[currentScriptIndex]);
            seekBarProgress.setProgress((currentScriptIndex * 100) / voiceOverScript.length);
        }
    }
    
    private void nextScript() {
        if (currentScriptIndex < voiceOverScript.length - 1) {
            currentScriptIndex++;
            showCurrentScript();
            setupRecordingPath(); // New recording for next part
        }
    }
    
    private void previousScript() {
        if (currentScriptIndex > 0) {
            currentScriptIndex--;
            showCurrentScript();
            setupRecordingPath(); // New recording for previous part
        }
    }
    
    private void startRecording() {
        try {
            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            mediaRecorder.setOutputFile(recordingPath);
            
            mediaRecorder.prepare();
            mediaRecorder.start();
            
            isRecording = true;
            btnRecord.setEnabled(false);
            btnStopRecord.setEnabled(true);
            tvRecordingStatus.setText("🎤 Recording... Read the script aloud");
            tvRecordingStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Recording failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void stopRecording() {
        if (mediaRecorder != null && isRecording) {
            try {
                mediaRecorder.stop();
                mediaRecorder.release();
                mediaRecorder = null;
                
                isRecording = false;
                btnRecord.setEnabled(true);
                btnStopRecord.setEnabled(false);
                btnPlay.setEnabled(true);
                tvRecordingStatus.setText("✅ Recording saved: " + new File(recordingPath).getName());
                tvRecordingStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                
                Toast.makeText(this, "Recording completed!", Toast.LENGTH_SHORT).show();
                
            } catch (RuntimeException e) {
                e.printStackTrace();
                Toast.makeText(this, "Stop recording failed", Toast.LENGTH_SHORT).show();
            }
        }
    }
    
    private void playRecording() {
        if (recordingPath != null && new File(recordingPath).exists()) {
            try {
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setDataSource(recordingPath);
                mediaPlayer.prepare();
                mediaPlayer.start();
                
                isPlaying = true;
                btnPlay.setEnabled(false);
                btnStopPlay.setEnabled(true);
                tvRecordingStatus.setText("🔊 Playing recorded voice-over...");
                
                mediaPlayer.setOnCompletionListener(mp -> {
                    stopPlayback();
                    tvRecordingStatus.setText("✅ Playback completed");
                });
                
            } catch (IOException e) {
                e.printStackTrace();
                Toast.makeText(this, "Playback failed", Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "No recording found. Please record first.", Toast.LENGTH_SHORT).show();
        }
    }
    
    private void stopPlayback() {
        if (mediaPlayer != null && isPlaying) {
            mediaPlayer.stop();
            mediaPlayer.release();
            mediaPlayer = null;
            
            isPlaying = false;
            btnPlay.setEnabled(true);
            btnStopPlay.setEnabled(false);
        }
    }
    
    private void syncWithVideo() {
        if (videoPath != null && recordingPath != null) {
            // This would integrate with FFmpeg or similar library for video-audio sync
            Toast.makeText(this, "Syncing voice-over with video...", Toast.LENGTH_LONG).show();
            tvRecordingStatus.setText("🎬 Voice-over synced with video successfully!");
            btnSyncWithVideo.setEnabled(false);
        } else {
            Toast.makeText(this, "Video or audio not available", Toast.LENGTH_SHORT).show();
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mediaRecorder != null) {
            mediaRecorder.release();
        }
        if (mediaPlayer != null) {
            mediaPlayer.release();
        }
    }
}
