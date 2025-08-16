package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import android.widget.ArrayAdapter;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback;
import com.arthenica.ffmpegkit.Statistics;
import com.arthenica.ffmpegkit.StatisticsCallback;
import java.util.ArrayList;
import java.util.concurrent.Executors;

public class MergeActivity extends AppCompatActivity {
    private static final String TAG = "MergeActivity";

    private Button btnApply, btnCancel;
    private EditText etTransitionDuration;
    private Spinner spinnerTransitionEffect;
    private ProgressBar progressBar;
    private TextView tvProgress;
    
    private ArrayList<String> videoPaths;
    private String tempDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_merge);
        
        videoPaths = getIntent().getStringArrayListExtra("video_paths");
        tempDir = getIntent().getStringExtra("temp_dir");
        
        if (videoPaths == null || videoPaths.size() < 2 || tempDir == null) {
            Toast.makeText(this, "Need at least 2 videos to merge", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        
        initViews();
    }

    private void initViews() {
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        etTransitionDuration = findViewById(R.id.etTransitionDuration);
        spinnerTransitionEffect = findViewById(R.id.spinnerTransitionEffect);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);

        // Setup transition effects
        String[] effects = {"None", "Fade", "Dissolve", "Slide"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
            android.R.layout.simple_spinner_item, effects);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTransitionEffect.setAdapter(adapter);

        etTransitionDuration.setText("0.5");

        btnApply.setOnClickListener(v -> applyMerge());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        
        // Hide progress initially
        progressBar.setVisibility(android.view.View.GONE);
        tvProgress.setVisibility(android.view.View.GONE);
    }

    private void applyMerge() {
        float transitionDuration = 0.5f;
        try {
            String durationText = etTransitionDuration.getText().toString().trim();
            if (!durationText.isEmpty()) {
                transitionDuration = Float.parseFloat(durationText);
            }
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Invalid transition duration", Toast.LENGTH_SHORT).show();
            return;
        }

        String transitionEffect = spinnerTransitionEffect.getSelectedItem().toString();

        // Show progress
        progressBar.setVisibility(android.view.View.VISIBLE);
        tvProgress.setVisibility(android.view.View.VISIBLE);
        tvProgress.setText("Merging videos...");
        btnApply.setEnabled(false);

        String outputPath = tempDir + "merged_" + System.currentTimeMillis() + ".mp4";

        final float finalTransitionDuration = transitionDuration;
        final String finalTransitionEffect = transitionEffect;

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = mergeVideos(outputPath, finalTransitionDuration, finalTransitionEffect);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(android.view.View.GONE);
                tvProgress.setVisibility(android.view.View.GONE);
                btnApply.setEnabled(true);
                
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", outputPath);
                    setResult(RESULT_OK, result);
                    finish();
                } else {
                    Toast.makeText(this, "Merge failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean mergeVideos(String outputPath, float transitionDuration, String transitionEffect) {
        try {
            // Build FFmpeg command for simple concat
            StringBuilder inputCmd = new StringBuilder();
            for (String video : videoPaths) {
                inputCmd.append("-i \"").append(video).append("\" ");
            }

            StringBuilder filterComplex = new StringBuilder();
            int count = videoPaths.size();
            
            filterComplex.append("\"");
            for (int i = 0; i < count; i++) {
                filterComplex.append("[").append(i).append(":v:0][").append(i).append(":a:0]");
            }
            filterComplex.append("concat=n=").append(count).append(":v=1:a=1[v][a]\"");

            String cmd = String.format(
                "-y %s-filter_complex %s -map \"[v]\" -map \"[a]\" -c:v libx264 -c:a aac -b:a 192k \"%s\"",
                inputCmd.toString(),
                filterComplex.toString(),
                outputPath
            );

            Log.d(TAG, "Merge command: " + cmd);

            FFmpegSession session = FFmpegKit.executeAsync(cmd,
                new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        runOnUiThread(() -> {
                            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                Log.e(TAG, "Merge failed: " + session.getFailStackTrace());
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
            Log.e(TAG, "Merge failed: " + e.getMessage());
            return false;
        }
    }
}
