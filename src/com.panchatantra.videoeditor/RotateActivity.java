package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class RotateActivity extends BaseEditActivity {
    private Button btnRotate90, btnRotate180, btnRotate270, btnApply, btnReset;
    private TextView tvRotation;
    private int rotation = 0;

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_rotate;
    }

    @Override
    protected void initSpecificViews() {
        btnRotate90 = findViewById(R.id.btnRotate90);
        btnRotate180 = findViewById(R.id.btnRotate180);
        btnRotate270 = findViewById(R.id.btnRotate270);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        tvRotation = findViewById(R.id.tvRotation);
        updateRotationDisplay();
    }

    @Override
    protected void setupSpecificListeners() {
        btnRotate90.setOnClickListener(v -> {
            rotation = (rotation + 90) % 360;
            updateRotationDisplay();
            applyRealTimePreview();
        });
        btnRotate180.setOnClickListener(v -> {
            rotation = (rotation + 180) % 360;
            updateRotationDisplay();
            applyRealTimePreview();
        });
        btnRotate270.setOnClickListener(v -> {
            rotation = (rotation + 270) % 360;
            updateRotationDisplay();
            applyRealTimePreview();
        });
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> {
            rotation = 0;
            updateRotationDisplay();
            applyRealTimePreview();
        });
    }

    private void updateRotationDisplay() {
        tvRotation.setText("Rotation: " + rotation + "°");
    }

    protected void applyRealTimePreview() {
        Toast.makeText(this, "Preview: Rotate " + rotation + "°", Toast.LENGTH_SHORT).show();
        // Actual implementation would rotate video preview using FFmpeg/OpenGL
    }

    @Override
    protected void applyChanges() {
        String outputPath = getExternalFilesDir(null) + "/rotated_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = String.format(
            "-i %s -vf rotate=%d*PI/180 %s",
            videoPath, rotation, outputPath
        );

        // Placeholder for FFmpeg execution
        showToast("Applying rotation: " + rotation + "°");

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}