package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import android.widget.ArrayAdapter;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;

import java.util.ArrayList;
import java.util.concurrent.Executors;

public class MergeActivity extends AppCompatActivity {

    private static final String TAG = "MergeActivity";

    private Button btnApply, btnCancel;
    private ArrayList<String> videoPaths;
    private String tempDir;
    private EditText etTransitionDuration;
    private Spinner spinnerTransitionEffect;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_merge);

        videoPaths = getIntent().getStringArrayListExtra("video_paths");
        tempDir = getIntent().getStringExtra("temp_dir");

        initViews();
    }

    private void initViews() {
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        etTransitionDuration = findViewById(R.id.etTransitionDuration);
        spinnerTransitionEffect = findViewById(R.id.spinnerTransitionEffect);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.transition_effects, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTransitionEffect.setAdapter(adapter);

        btnApply.setOnClickListener(v -> applyMerge());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void applyMerge() {
        if (videoPaths == null || videoPaths.size() < 2) {
            Toast.makeText(this, "Select at least two videos to merge", Toast.LENGTH_SHORT).show();
            return;
        }
        float transitionDuration = 0.5f;
        try {
            transitionDuration = Float.parseFloat(etTransitionDuration.getText().toString());
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Invalid transition duration", Toast.LENGTH_SHORT).show();
            return;
        }
        String transitionEffect = spinnerTransitionEffect.getSelectedItem().toString();
        String outputPath = tempDir + "/merge_" + System.currentTimeMillis() + ".mp4";

        // Make variables final for use in thread
        final float finalTransitionDuration = transitionDuration;
        final String finalTransitionEffect = transitionEffect;
        final String finalOutputPath = outputPath;

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = mergeVideos(finalOutputPath, finalTransitionDuration, finalTransitionEffect);
            runOnUiThread(() -> {
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", finalOutputPath);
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
            if (videoPaths == null || videoPaths.isEmpty()) {
                Log.e(TAG, "No videos to merge");
                return false;
            }

            // Build FFmpeg command (simple concat)
            StringBuilder inputCmd = new StringBuilder();
            for (String video : videoPaths) {
                inputCmd.append("-i \"").append(video).append("\" ");
            }

            StringBuilder filterComplex = new StringBuilder();
            int count = videoPaths.size();

            // Simple concat filter (for files with same codecs and streams)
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

            FFmpegSession session = FFmpegKit.execute(cmd);

            if (ReturnCode.isSuccess(session.getReturnCode())) {
                return true;
            } else {
                Log.e(TAG, "Merge failed: " + session.getFailStackTrace());
                return false;
            }
        } catch (Exception e) {
            Log.e(TAG, "Merge failed: " + e.getMessage());
            return false;
        }
    }
}
