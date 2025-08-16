package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import java.io.File;
import java.util.ArrayList;
import java.util.concurrent.Executors;

public class MergeActivity extends AppCompatActivity {

    private Button btnApply, btnCancel;
    private ArrayList<String> videoPaths;
    private String tempDir;
    private String outputPath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_merge);

        videoPaths = getIntent().getStringArrayListExtra("video_paths");
        tempDir = getIntent().getStringExtra("temp_dir");
        outputPath = tempDir + "merge_" + System.currentTimeMillis() + ".mp4";

        initViews();
    }

    private void initViews() {
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);

        btnApply.setOnClickListener(v -> applyMerge());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void applyMerge() {
        if (videoPaths.size() < 2) {
            Toast.makeText(this, "Select at least two videos to merge", Toast.LENGTH_SHORT).show();
            return;
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = mergeVideos();
            runOnUiThread(() -> {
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

    private boolean mergeVideos() {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-y ");
            for (String video : videoPaths) {
                command.append("-i \"").append(video).append("\" ");
            }
            command.append("-filter_complex \"");
            for (int i = 0; i < videoPaths.size(); i++) {
                command.append("[").append(i).append(":v:0][").append(i).append(":a:0]");
            }
            command.append("concat=n=").append(videoPaths.size()).append(":v=1:a=1[v][a]\" ");
            command.append("-map \"[v]\" -map \"[a]\" -c:v libx264 -c:a aac -b:a 192k \"").append(outputPath).append("\"");

            FFmpegSession session = FFmpegKit.execute(command.toString());
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            return false;
        }
    }
}