

package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback;
import com.arthenica.ffmpegkit.Statistics;
import com.arthenica.ffmpegkit.StatisticsCallback;
import java.util.concurrent.Executors;

public class SpeedControlActivity extends AppCompatActivity {
    private static final String TAG = "SpeedControlActivity";

    private SeekBar seekBarSpeed;
    private TextView tvSpeedValue;
    private Button btnApply, btnCancel;
    private ProgressBar progressBar;
    private TextView tvProgress;
    
    private String videoPath;
    private String tempDir;
    private float speed = 1.0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_speed_control);
        
        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");
        
        if (videoPath == null || tempDir == null) {
            Toast.makeText(this, "Invalid video path", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        
        initViews();
    }

    private void initViews() {
        seekBarSpeed = findViewById(R.id.seekBarSpeed);
        tvSpeedValue = findViewById(R.id.tvSpeedValue);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);

        seekBarSpeed.setMax(400); // 0.25x to 4x
        seekBarSpeed.setProgress(100); // Default 1x
        tvSpeedValue.setText("Speed: 1.0x");

        seekBarSpeed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                speed = 0.25f + (progress / 100.0f) * (4.0f - 0.25f);
                tvSpeedValue.setText(String.format("Speed: %.2fx", speed));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnApply.setOnClickListener(v -> applySpeed());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        
        // Hide progress initially
        progressBar.setVisibility(android.view.View.GONE);
        tvProgress.setVisibility(android.view.View.GONE);
    }

    private void applySpeed() {
        if (speed == 1.0f) {
            Toast.makeText(this, "Speed is already normal", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show progress
        progressBar.setVisibility(android.view.View.VISIBLE);
        tvProgress.setVisibility(android.view.View.VISIBLE);
        tvProgress.setText("Changing speed...");
        btnApply.setEnabled(false);

        String outputPath = tempDir + "speed_" + System.currentTimeMillis() + ".mp4";

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performSpeedChange(outputPath);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(android.view.View.GONE);
                tvProgress.setVisibility(android.view.View.GONE);
                btnApply.setEnabled(true);
                
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", outputPath);
                    result.putExtra("speed", speed);
                    result.putExtra("speed_preset", speed == 1.0f ? "normal" : speed > 1.0f ? "fast" : "slow");
                    setResult(RESULT_OK, result);
                    finish();
                } else {
                    Toast.makeText(this, "Speed change failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean performSpeedChange(String outputPath) {
        try {
            float videoSpeed = 1.0f / speed;
            float audioSpeed = speed;
            
            String command = String.format(
                "-i \"%s\" -filter_complex \"[0:v]setpts=%f*PTS[v];[0:a]atempo=%f[a]\" -map \"[v]\" -map \"[a]\" -c:v libx264 -c:a aac -y \"%s\"",
                videoPath, videoSpeed, audioSpeed, outputPath
            );

            Log.d(TAG, "Speed command: " + command);

            FFmpegSession session = FFmpegKit.executeAsync(command,
                new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        runOnUiThread(() -> {
                            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                Log.e(TAG, "Speed failed: " + session.getFailStackTrace());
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
            Log.e(TAG, "Speed change failed: " + e.getMessage());
            return false;
        }
    }
}
