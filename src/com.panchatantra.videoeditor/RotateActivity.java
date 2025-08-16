package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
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

public class RotateActivity extends AppCompatActivity {
    private static final String TAG = "RotateActivity";

    private Spinner spinnerRotation;
    private Button btnApply, btnCancel;
    private ProgressBar progressBar;
    private TextView tvProgress;
    
    private String videoPath;
    private String tempDir;

    private final String[] rotations = {"None", "90° CW", "180°", "270° CW", "Flip Horizontal", "Flip Vertical"};
    private final String[] rotationFilters = {"", "rotate=90*PI/180", "rotate=180*PI/180", "rotate=270*PI/180", "hflip", "vflip"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rotate);
        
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
        spinnerRotation = findViewById(R.id.spinnerRotation);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
            android.R.layout.simple_spinner_item, rotations);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRotation.setAdapter(adapter);

        btnApply.setOnClickListener(v -> applyRotation());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        
        // Hide progress initially
        progressBar.setVisibility(android.view.View.GONE);
        tvProgress.setVisibility(android.view.View.GONE);
    }

    private void applyRotation() {
        int position = spinnerRotation.getSelectedItemPosition();
        if (position == 0) {
            Toast.makeText(this, "Please select a rotation option", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show progress
        progressBar.setVisibility(android.view.View.VISIBLE);
        tvProgress.setVisibility(android.view.View.VISIBLE);
        tvProgress.setText("Rotating video...");
        btnApply.setEnabled(false);

        String outputPath = tempDir + "rotated_" + System.currentTimeMillis() + ".mp4";

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performRotation(rotationFilters[position], outputPath);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(android.view.View.GONE);
                tvProgress.setVisibility(android.view.View.GONE);
                btnApply.setEnabled(true);
                
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", outputPath);
                    result.putExtra("rotation", getRotationValue(position));
                    result.putExtra("rotate_preset", rotations[position]);
                    setResult(RESULT_OK, result);
                    finish();
                } else {
                    Toast.makeText(this, "Rotation failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean performRotation(String rotationFilter, String outputPath) {
        try {
            String command = String.format(
                "-i \"%s\" -vf \"%s\" -c:v libx264 -c:a copy -y \"%s\"",
                videoPath, rotationFilter, outputPath
            );

            Log.d(TAG, "Rotation command: " + command);

            FFmpegSession session = FFmpegKit.executeAsync(command,
                new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        runOnUiThread(() -> {
                            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                Log.e(TAG, "Rotation failed: " + session.getFailStackTrace());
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
            Log.e(TAG, "Rotation failed: " + e.getMessage());
            return false;
        }
    }

    private String getRotationValue(int position) {
        switch (position) {
            case 1: return "90";
            case 2: return "180";
            case 3: return "270";
            case 4: return "flip_horizontal";
            case 5: return "flip_vertical";
            default: return "";
        }
    }
}
