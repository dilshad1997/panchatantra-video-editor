package com.panchatantra.videoeditor;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.widget.ArrayAdapter;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback;
import com.arthenica.ffmpegkit.Statistics;
import com.arthenica.ffmpegkit.StatisticsCallback;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.Executors;

public class VoiceOverActivity extends AppCompatActivity {
    private static final String TAG = "VoiceOverActivity";
    private static final int PERMISSION_REQUEST_CODE = 1001;

    private Button btnRecord, btnStopRecord, btnPlay, btnStopPlay, btnApply, btnCancel;
    private TextView tvRecordingStatus, tvScript, tvTimer, tvProgress;
    private SeekBar seekBarProgress;
    private Spinner spinnerVoiceEffect;
    private ProgressBar progressBar;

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
        "एक समय की बात है, एक घने जंगल में एक चालाक लोमड़ी रहती थी।",
        "चतुर लोमड़ी के मन में एक शैतानी योजना आई।",
        "लोमड़ी की तारीफ़ सुनकर कौवा बहुत खुश हुआ।",
        "चालाक लोमड़ी तुरंत रोटी को दबोचकर खा गई।"
    };
    private int currentScriptIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voice_over);
        
        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");
        
        if (videoPath == null || tempDir == null) {
            Toast.makeText(this, "Invalid video path", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        
        checkPermissions();
        initViews();
        setupRecordingPath();
        showCurrentScript();
        setupTimer();
    }

    private void checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) 
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, 
                new String[]{Manifest.permission.RECORD_AUDIO}, PERMISSION_REQUEST_CODE);
        }
    }

    private void initViews() {
        btnRecord = findViewById(R.id.btnRecord);
        btnStopRecord = findViewById(R.id.btnStopRecord);
        btnPlay = findViewById(R.id.btnPlay);
        btnStopPlay = findViewById(R.id.btnStopPlay);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        tvRecordingStatus = findViewById(R.id.tvRecordingStatus);
        tvScript = findViewById(R.id.tvScript);
        tvTimer = findViewById(R.id.tvTimer);
        tvProgress = findViewById(R.id.tvProgress);
        seekBarProgress = findViewById(R.id.seekBarProgress);
        spinnerVoiceEffect = findViewById(R.id.spinnerVoiceEffect);
        progressBar = findViewById(R.id.progressBar);

        // Setup voice effects
        String[] effects = {"None", "Echo", "Pitch Up", "Pitch Down", "Robot"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
            android.R.layout.simple_spinner_item, effects);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerVoiceEffect.setAdapter(adapter);

        btnRecord.setOnClickListener(v -> startRecording());
        btnStopRecord.setOnClickListener(v -> stopRecording());
        btnPlay.setOnClickListener(v -> playRecording());
        btnStopPlay.setOnClickListener(v -> stopPlayback());
        btnApply.setOnClickListener(v -> applyVoiceOver());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        
        // Initially disable some buttons
        btnStopRecord.setEnabled(false);
        btnStopPlay.setEnabled(false);
        progressBar.setVisibility(android.view.View.GONE);
        tvProgress.setVisibility(android.view.View.GONE);
    }

    private void setupRecordingPath() {
        recordingPath = tempDir + "voice_over_" + System.currentTimeMillis() + ".mp3";
    }

    private void showCurrentScript() {
        tvScript.setText(voiceOverScript[currentScriptIndex]);
        tvRecordingStatus.setText("Scene " + (currentScriptIndex + 1));
    }

    private void setupTimer() {
        timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecording) {
                    long elapsedMillis = System.currentTimeMillis() - recordingStartTime;
                    tvTimer.setText(formatDuration(elapsedMillis));
                    int progress = (int) (elapsedMillis / 15000.0 * 100);
                    seekBarProgress.setProgress(Math.min(progress, 100));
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
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) 
            != PackageManager.PERMISSION_GRANTED) {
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
            tvRecordingStatus.setText("Recording Scene " + (currentScriptIndex + 1) + "...");
            timerHandler.post(timerRunnable);
        } catch (IOException e) {
            Log.e(TAG, "Recording failed: " + e.getMessage());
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
                tvRecordingStatus.setText("Recording stopped for Scene " + (currentScriptIndex + 1));
                timerHandler.removeCallbacks(timerRunnable);
                seekBarProgress.setProgress(0);
                tvTimer.setText("00:00");
            } catch (Exception e) {
                Log.e(TAG, "Stop recording failed: " + e.getMessage());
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
                tvRecordingStatus.setText("Playing Scene " + (currentScriptIndex + 1) + " recording...");
                mediaPlayer.setOnCompletionListener(mp -> stopPlayback());
            } catch (IOException e) {
                Log.e(TAG, "Playback failed: " + e.getMessage());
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
                tvRecordingStatus.setText("Playback stopped");
            } catch (Exception e) {
                Log.e(TAG, "Stop playback error: " + e.getMessage());
            }
        }
    }

    private void applyVoiceOver() {
        if (recordingPath == null || !new File(recordingPath).exists()) {
            Toast.makeText(this, "No voice recording found", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show progress
        progressBar.setVisibility(android.view.View.VISIBLE);
        tvProgress.setVisibility(android.view.View.VISIBLE);
        tvProgress.setText("Adding voice over...");
        btnApply.setEnabled(false);

        String outputPath = tempDir + "voice_over_" + System.currentTimeMillis() + ".mp4";
        String voiceEffect = spinnerVoiceEffect.getSelectedItem().toString();

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performVoiceOverMix(outputPath, voiceEffect);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(android.view.View.GONE);
                tvProgress.setVisibility(android.view.View.GONE);
                btnApply.setEnabled(true);
                
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", outputPath);
                    result.putExtra("voice_over_path", recordingPath);
                    result.putExtra("voice_effect", voiceEffect);
                    setResult(RESULT_OK, result);
                    finish();
                } else {
                    Toast.makeText(this, "Voice over failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean performVoiceOverMix(String outputPath, String voiceEffect) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-i \"").append(videoPath).append("\" -i \"").append(recordingPath).append("\" -y ");
            
            // Apply voice effects if selected
            if (!voiceEffect.equals("None")) {
                switch (voiceEffect.toLowerCase()) {
                    case "echo":
                        command.append("-filter_complex \"[1:a]aecho=0.8:0.9:100:0.3[ae];[0:a][ae]amix=inputs=2:duration=first[a]\" ");
                        break;
                    case "pitch up":
                        command.append("-filter_complex \"[1:a]asetrate=44100*1.25,aresample=44100[ae];[0:a][ae]amix=inputs=2:duration=first[a]\" ");
                        break;
                    case "pitch down":
                        command.append("-filter_complex \"[1:a]asetrate=44100*0.8,aresample=44100[ae];[0:a][ae]amix=inputs=2:duration=first[a]\" ");
                        break;
                    default:
                        command.append("-filter_complex \"[0:a][1:a]amix=inputs=2:duration=first:dropout_transition=2[a]\" ");
                        break;
                }
                command.append("-map 0:v -map \"[a]\" ");
            } else {
                command.append("-filter_complex \"[0:a][1:a]amix=inputs=2:duration=first:dropout_transition=2[a]\" ");
                command.append("-map 0:v -map \"[a]\" ");
            }
            
            command.append("-c:v copy -c:a aac -b:a 192k \"").append(outputPath).append("\"");

            Log.d(TAG, "Voice over command: " + command.toString());

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        runOnUiThread(() -> {
                            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                Log.e(TAG, "Voice over failed: " + session.getFailStackTrace());
                            }
                        });
                    }
                },
                null,
                new StatisticsCallback() {
                    @Override
                    public void apply(Statistics statistics) {
                        runOnUiThread(() -> {
                            if (statistics != null) {
                                int progress = (int) (statistics.getTime() / 1000.0 * 2);
                                progressBar.setProgress(Math.min(progress, 100));
                                tvProgress.setText("Processing: " + Math.min(progress, 100) + "%");
                            }
                        });
                    }
                });

            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Voice over failed: " + e.getMessage());
            return false;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mediaRecorder != null) {
            try {
                mediaRecorder.release();
            } catch (Exception e) {
                Log.e(TAG, "Error releasing MediaRecorder: " + e.getMessage());
            }
        }
        if (mediaPlayer != null) {
            try {
                mediaPlayer.release();
            } catch (Exception e) {
                Log.e(TAG, "Error releasing MediaPlayer: " + e.getMessage());
            }
        }
        timerHandler.removeCallbacks(timerRunnable);
    }
}
