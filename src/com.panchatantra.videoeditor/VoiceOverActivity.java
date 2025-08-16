package com.panchatantra.videoeditor;

import android.content.Intent;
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
    private TextView tvRecordingStatus, tvScript, tvTimer, tvProgressPercent;
    private SeekBar seekBarProgress;
    private MediaRecorder mediaRecorder;
    private MediaPlayer mediaPlayer;
    private String recordingPath;
    private String videoPath;
    private String tempDir;
    private boolean isRecording = false;
    private boolean isPlaying = false;
    private Handler timerHandler = new Handler(Looper.getMainLooper());
    private Runnable timerRunnable;
    private long recordingStartTime = 0;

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
        tvProgressPercent = findViewById(R.id.tvProgressPercent);
        seekBarProgress = findViewById(R.id.seekBarProgress);

        btnRecord.setOnClickListener(v -> startRecording());
        btnStopRecord.setOnClickListener(v -> stopRecording());
        btnPlay.setOnClickListener(v -> playRecording());
        btnStopPlay.setOnClickListener(v -> stopPlayback());
        btnSyncWithVideo.setOnClickListener(v -> applyVoiceOver());
        btnNextScript.setOnClickListener(v -> nextScript());
        btnPrevScript.setOnClickListener(v -> previousScript());
    }

    private void setupRecordingPath() {
        recordingPath = tempDir + "voice_over_" + System.currentTimeMillis() + ".mp3";
    }

    private void showCurrentScript() {
        tvScript.setText(voiceOverScript[currentScriptIndex]);
        tvRecordingStatus.setText(scriptTitles[currentScriptIndex]);
        btnPrevScript.setEnabled(currentScriptIndex > 0);
        btnNextScript.setEnabled(currentScriptIndex < voiceOverScript.length - 1);
    }

    private void setupTimer() {
        timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecording) {
                    long elapsedMillis = System.currentTimeMillis() - recordingStartTime;
                    tvTimer.setText(formatDuration(elapsedMillis));
                    int progress = (int) (elapsedMillis / 15000.0 * 100); // Assume 15s max per script
                    seekBarProgress.setProgress(Math.min(progress, 100));
                    tvProgressPercent.setText(progress + "%");
                    timerHandler.postDelayed(this, 100);
                }
            }
        };
    }

    private String formatDuration(long milliseconds) {
        long seconds = milliseconds / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void startRecording() {
        if (!PermissionUtils.hasAllPermissions(this, new String[]{android.Manifest.permission.RECORD_AUDIO})) {
            Toast.makeText(this, "Microphone permission required", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setOutputFile(recordingPath);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.prepare();
            mediaRecorder.start();

            isRecording = true;
            recordingStartTime = System.currentTimeMillis();
            btnRecord.setEnabled(false);
            btnStopRecord.setEnabled(true);
            tvRecordingStatus.setText("🎙 Recording Scene " + (currentScriptIndex + 1) + "...");
            timerHandler.post(timerRunnable);
        } catch (IOException e) {
            Log.e("VoiceOver", "Recording failed: " + e.getMessage());
            Toast.makeText(this, "Recording failed", Toast.LENGTH_SHORT).show();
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
                tvRecordingStatus.setText("✅ Recording stopped for Scene " + (currentScriptIndex + 1));
                timerHandler.removeCallbacks(timerRunnable);
                seekBarProgress.setProgress(0);
                tvProgressPercent.setText("0%");
                tvTimer.setText("00:00");
            } catch (Exception e) {
                Log.e("VoiceOver", "Stop recording failed: " + e.getMessage());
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
                mediaPlayer.start();isPlaying = true;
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

    private void applyVoiceOver() {
        if (recordingPath == null || !new File(recordingPath).exists()) {
            Toast.makeText(this, "No voice recording found", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent result = new Intent();
        result.putExtra("voice_over_path", recordingPath);
        setResult(RESULT_OK, result);
        finish();
    }

    private void nextScript() {
        if (currentScriptIndex < voiceOverScript.length - 1) {
            currentScriptIndex++;
            showCurrentScript();
            setupRecordingPath(); // New recording path for next script
        }
    }

    private void previousScript() {
        if (currentScriptIndex > 0) {
            currentScriptIndex--;
            showCurrentScript();
            setupRecordingPath(); // New recording path for previous script
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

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