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

public class FilterActivity extends AppCompatActivity {
    private static final String TAG = "FilterActivity";
    
    private Spinner spinnerFilters;
    private Button btnApply, btnCancel;
    private ProgressBar progressBar;
    private TextView tvProgress;
    
    private String videoPath;
    private String tempDir;

    private final String[] filters = {"None", "Grayscale", "Sepia", "Blur", "Brightness", "Contrast", "Vintage"};
    private final String[] filterValues = {
        "",
        "format=gray",
        "colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131",
        "boxblur=2:2",
        "eq=brightness=0.2",
        "eq=contrast=1.5",
        "curves=vintage"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_filter);
        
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
        spinnerFilters = findViewById(R.id.spinnerFilters);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
            android.R.layout.simple_spinner_item, filters);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFilters.setAdapter(adapter);

        btnApply.setOnClickListener(v -> applyFilter());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        
        // Hide progress initially
        progressBar.setVisibility(android.view.View.GONE);
        tvProgress.setVisibility(android.view.View.GONE);
    }

    private void applyFilter() {
        int position = spinnerFilters.getSelectedItemPosition();
        if (position == 0) {
            Toast.makeText(this, "Please select a filter", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show progress
        progressBar.setVisibility(android.view.View.VISIBLE);
        tvProgress.setVisibility(android.view.View.VISIBLE);
        tvProgress.setText("Applying filter...");
        btnApply.setEnabled(false);

        String outputPath = tempDir + "filtered_" + System.currentTimeMillis() + ".mp4";

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performFilter(filterValues[position], outputPath);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(android.view.View.GONE);
                tvProgress.setVisibility(android.view.View.GONE);
                btnApply.setEnabled(true);
                
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", outputPath);
                    result.putExtra("filter", filterValues[position]);
                    result.putExtra("filter_preset", filters[position]);
                    setResult(RESULT_OK, result);
                    finish();
                } else {
                    Toast.makeText(this, "Filter failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean performFilter(String filterValue, String outputPath) {
        try {
            String command = String.format(
                "-i \"%s\" -vf \"%s\" -c:a copy -y \"%s\"",
                videoPath, filterValue, outputPath
            );

            Log.d(TAG, "Filter command: " + command);

            FFmpegSession session = FFmpegKit.executeAsync(command,
                new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        runOnUiThread(() -> {
                            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                Log.e(TAG, "Filter failed: " + session.getFailStackTrace());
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
            Log.e(TAG, "Filter failed: " + e.getMessage());
            return false;
        }
    }
}
