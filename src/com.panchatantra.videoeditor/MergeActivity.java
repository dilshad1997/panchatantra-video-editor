
package com.panchatantra.videoeditor;




import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback;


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
        if (videoPaths.size() < 2) {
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
        String outputPath = tempDir + "merge_" + System.currentTimeMillis() + ".mp4";
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = mergeVideos(outputPath, transitionDuration, transitionEffect);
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

    private boolean mergeVideos(String outputPath, float transitionDuration, String transitionEffect) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-y ");
            for (int i = 0; i < videoPaths.size(); i++) {
                command.append("-i \"").append(videoPaths.get(i)).append("\" ");
            }
            command.append("-filter_complex \"");
            for (int i = 0; i < videoPaths.size(); i++) {
                command.append("[").append(i).append(":v:0][").append(i).append(":a:0]");
            }
            command.append("concat=n=").append(videoPaths.size()).append(":v=1:a=1[v][a]");
            if (transitionDuration > 0) {
                command.append(";[v]xfade=transition=").append(transitionEffect.toLowerCase())
                        .append(":duration=").append(transitionDuration).append(":offset=0");
                for (int i = 1; i < videoPaths.size(); i++) {
                    command.append(",xfade=transition=").append(transitionEffect.toLowerCase())
                            .append(":duration=").append(transitionDuration).append(":offset=")
                            .append(i * (videoPaths.get(i).length() / 1000));
                }
                command.append("[vout][aout]\" -map \"[vout]\" -map \"[aout]\"");
            } else {
                command.append("[vout][aout]\" -map \"[vout]\" -map \"[aout]\"");
            }
            command.append(" -c:v libx264 -c:a aac -b:a 192k \"").append(outputPath).append("\"");

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                    new FFmpegSessionCompleteCallback() {
                        @Override
                        public void apply(FFmpegSession session) {
                            runOnUiThread(() -> {
                                if (!session.getReturnCode().isValueSuccess()) {
                                    Log.e(TAG, "Merge failed: " + session.getFailStackTrace());
                                }
                            });
                        }
                    },
                    null);
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Merge failed: " + e.getMessage());
            return false;
        }
    }
}