
package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class FlipActivity extends BaseEditActivity {
    private Button btnFlipHorizontal, btnFlipVertical, btnApply, btnReset;
    private TextView tvFlipStatus;
    private boolean horizontalFlip = false, verticalFlip = false;

    @Override
    protected int getLayoutResId() { return R.layout.activity_flip; }

    @Override
    protected void initSpecificViews() {
        btnFlipHorizontal = findViewById(R.id.btnFlipHorizontal);
        btnFlipVertical = findViewById(R.id.btnFlipVertical);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        tvFlipStatus = findViewById(R.id.tvFlipStatus);
        updateFlipStatus();
    }

    @Override
    protected void setupSpecificListeners() {
        btnFlipHorizontal.setOnClickListener(v -> { 
            horizontalFlip = !horizontalFlip; 
            updateFlipStatus(); 
            applyRealTimePreview(); 
        });
        btnFlipVertical.setOnClickListener(v -> { 
            verticalFlip = !verticalFlip; 
            updateFlipStatus(); 
            applyRealTimePreview(); 
        });
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> { 
            horizontalFlip = verticalFlip = false; 
            updateFlipStatus(); 
            applyRealTimePreview(); 
        });
    }

    private void updateFlipStatus() {
        String status = "Flip: ";
        if (horizontalFlip) status += "Horizontal ";
        if (verticalFlip) status += "Vertical ";
        if (!horizontalFlip && !verticalFlip) status += "None";
        tvFlipStatus.setText(status);
    }

    protected void applyRealTimePreview() {
        String status = horizontalFlip ? "Horizontal" : "";
        status += verticalFlip ? (status.isEmpty() ? "Vertical" : " + Vertical") : "";
        status = status.isEmpty() ? "None" : status;
        Toast.makeText(this, "Preview: Flip " + status, Toast.LENGTH_SHORT).show();
        // Actual implementation would use FFmpeg/OpenGL for real-time flip preview
    }

    @Override
    protected void applyChanges() {
        String outputPath = getExternalFilesDir(null) + "/flipped_video_" + System.currentTimeMillis() + ".mp4";
        StringBuilder filterCommand = new StringBuilder();
        if (horizontalFlip) filterCommand.append("hflip");
        if (verticalFlip) {
            if (filterCommand.length() > 0) filterCommand.append(",");
            filterCommand.append("vflip");
        }
        if (filterCommand.length() == 0) filterCommand.append("null");

        String ffmpegCommand = String.format(
            "-i %s -vf %s %s",
            videoPath, filterCommand.toString(), outputPath
        );

        // Placeholder for FFmpeg execution
        showToast("Applying flip transformations");

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}