
package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import android.widget.ArrayAdapter;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback;
import com.arthenica.ffmpegkit.Statistics;
import com.arthenica.ffmpegkit.StatisticsCallback;
import java.util.concurrent.Executors;

public class CropActivity extends AppCompatActivity {
    private static final String TAG = "CropActivity";
    
    private EditText etStartTime, etEndTime;
    private Spinner spinnerCropPreset;
    private Button btnApply, btnCancel;
    private ProgressBar progressBar;
    private TextView tvProgress;
    
    private String videoPath;
    private String tempDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crop);
        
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
        etStartTime = findViewById(R.id.etStartTime);
        etEndTime = findViewById(R.id.etEndTime);
        spinnerCropPreset = findViewById(R.id.spinnerCropPreset);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);

        // Setup spinner
        String[] presets = {"None", "First 10 seconds", "Last 10 seconds", "Middle part"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
            android.R.layout.simple_spinner_item, presets);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCropPreset.setAdapter(adapter);

        btnApply.setOnClickListener(v -> applyCrop());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        
        // Hide progress initially
        progressBar.setVisibility(android.view.View.GONE);
        tvProgress.setVisibility(android.view.View.GONE);
    }

    private void applyCrop() {
        String startTime = etStartTime.getText().toString().trim();
        String endTime = etEndTime.getText().toString().trim();
        String cropPreset = spinnerCropPreset.getSelectedItem().toString();

        // Validate input
        if (startTime.isEmpty() && endTime.isEmpty() && cropPreset.equals("None")) {
            Toast.makeText(this, "Please enter start/end time or select a preset", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show progress
        progressBar.setVisibility(android.view.View.VISIBLE);
        tvProgress.setVisibility(android.view.View.VISIBLE);
        tvProgress.setText("Processing...");
        btnApply.setEnabled(false);

        String outputPath = tempDir + "cropped_" + System.currentTimeMillis() + ".mp4";

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performCrop(startTime, endTime, cropPreset, outputPath);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(android.view.View.GONE);
                tvProgress.setVisibility(android.view.View.GONE);
                btnApply.setEnabled(true);
                
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", outputPath);
                    result.putExtra("start_time", startTime.isEmpty() ? null : startTime);
                    result.putExtra("end_time", endTime.isEmpty() ? null : endTime);
                    result.putExtra("crop_preset", !cropPreset.equals("None") ? cropPreset : null);
                    setResult(RESULT_OK, result);
                    finish();
                } else {
                    Toast.makeText(this, "Crop failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean performCrop(String startTime, String endTime, String preset, String outputPath) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-i \"").append(videoPath).append("\" -y ");

            // Handle presets
            if (!preset.equals("None")) {
                switch (preset) {
                    case "First 10 seconds":
                        command.append("-t 00:00:10 ");
                        break;
                    case "Last 10 seconds":
                        command.append("-ss -00:00:10 ");
                        break;
                    case "Middle part":
                        command.append("-ss 00:00:05 -t 00:00:20 ");
                        break;
                }
            } else {
                // Handle manual time input
                if (!startTime.isEmpty()) {
                    command.append("-ss ").append(startTime).append(" ");
                }
                if (!endTime.isEmpty()) {
                    command.append("-to ").append(endTime).append(" ");
                }
            }

            command.append("-c:v libx264 -c:a copy \"").append(outputPath).append("\"");

            Log.d(TAG, "Crop command: " + command.toString());

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        runOnUiThread(() -> {
                            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                Log.e(TAG, "Crop failed: " + session.getFailStackTrace());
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
                                int progress = (int) (statistics.getTime() / 1000.0 * 2); // Rough estimate
                                progressBar.setProgress(Math.min(progress, 100));
                                tvProgress.setText("Processing: " + Math.min(progress, 100) + "%");
                            }
                        });
                    }
                });

            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Crop failed: " + e.getMessage());
            return false;
        }
    }
}
