package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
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

public class TrimActivity extends AppCompatActivity {
    private static final String TAG = "TrimActivity";

    private EditText editStartTime, editEndTime;
    private Button btnApply, btnCancel;
    private ProgressBar progressBar;
    private TextView tvProgress;
    
    private String videoPath;
    private String tempDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trim);
        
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
        editStartTime = findViewById(R.id.editStartTime);
        editEndTime = findViewById(R.id.editEndTime);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);

        // Set hints for time format
        editStartTime.setHint("00:00:10 (HH:MM:SS)");
        editEndTime.setHint("00:01:30 (HH:MM:SS)");

        btnApply.setOnClickListener(v -> applyTrim());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        
        // Hide progress initially
        progressBar.setVisibility(android.view.View.GONE);
        tvProgress.setVisibility(android.view.View.GONE);
    }

    private void applyTrim() {
        String startTime = editStartTime.getText().toString().trim();
        String endTime = editEndTime.getText().toString().trim();
        
        if (startTime.isEmpty() && endTime.isEmpty()) {
            Toast.makeText(this, "Please enter start or end time", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show progress
        progressBar.setVisibility(android.view.View.VISIBLE);
        tvProgress.setVisibility(android.view.View.VISIBLE);
        tvProgress.setText("Trimming video...");
        btnApply.setEnabled(false);

        String outputPath = tempDir + "trimmed_" + System.currentTimeMillis() + ".mp4";

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performTrim(startTime, endTime, outputPath);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(android.view.View.GONE);
                tvProgress.setVisibility(android.view.View.GONE);
                btnApply.setEnabled(true);
                
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", outputPath);
                    result.putExtra("start_time", startTime);
                    result.putExtra("end_time", endTime);
                    setResult(RESULT_OK, result);
                    finish();
                } else {
                    Toast.makeText(this, "Trim failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean performTrim(String startTime, String endTime, String outputPath) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-i \"").append(videoPath).append("\" -y ");

            if (!startTime.isEmpty()) {
                command.append("-ss ").append(startTime).append(" ");
            }
            if (!endTime.isEmpty()) {
                command.append("-to ").append(endTime).append(" ");
            }

            command.append("-c:v libx264 -c:a copy \"").append(outputPath).append("\"");

            Log.d(TAG, "Trim command: " + command.toString());

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        runOnUiThread(() -> {
                            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                Log.e(TAG, "Trim failed: " + session.getFailStackTrace());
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
            Log.e(TAG, "Trim failed: " + e.getMessage());
            return false;
        }
    }
}
