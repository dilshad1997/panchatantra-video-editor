
package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class CropActivity extends BaseEditActivity {
    private SeekBar cropTopSeekBar, cropBottomSeekBar, cropLeftSeekBar, cropRightSeekBar;
    private TextView tvCropInfo;
    private Button btnApply, btnReset;
    private int cropTop = 0, cropBottom = 0, cropLeft = 0, cropRight = 0;

    @Override
    protected int getLayoutResId() { return R.layout.activity_crop; }

    @Override
    protected void initSpecificViews() {
        cropTopSeekBar = findViewById(R.id.cropTopSeekBar);
        cropBottomSeekBar = findViewById(R.id.cropBottomSeekBar);
        cropLeftSeekBar = findViewById(R.id.cropLeftSeekBar);
        cropRightSeekBar = findViewById(R.id.cropRightSeekBar);
        tvCropInfo = findViewById(R.id.tvCropInfo);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        setupSeekBars();
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> resetCrop());
    }

    private void setupSeekBars() {
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    updateCropInfo();
                    applyRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        
        cropTopSeekBar.setOnSeekBarChangeListener(listener);
        cropBottomSeekBar.setOnSeekBarChangeListener(listener);
        cropLeftSeekBar.setOnSeekBarChangeListener(listener);
        cropRightSeekBar.setOnSeekBarChangeListener(listener);
        updateCropInfo();
    }

    private void updateCropInfo() {
        cropTop = cropTopSeekBar.getProgress();
        cropBottom = cropBottomSeekBar.getProgress();
        cropLeft = cropLeftSeekBar.getProgress();
        cropRight = cropRightSeekBar.getProgress();
        
        tvCropInfo.setText(String.format("Crop: T:%d B:%d L:%d R:%d", 
            cropTop, cropBottom, cropLeft, cropRight));
    }

    private void resetCrop() {
        cropTop = cropBottom = cropLeft = cropRight = 0;
        cropTopSeekBar.setProgress(0);
        cropBottomSeekBar.setProgress(0);
        cropLeftSeekBar.setProgress(0);
        cropRightSeekBar.setProgress(0);
        updateCropInfo();
        applyRealTimePreview();
    }

    private void applyRealTimePreview() {
        Toast.makeText(this, "Preview: Crop T:" + cropTop + " B:" + cropBottom + 
                      " L:" + cropLeft + " R:" + cropRight, Toast.LENGTH_SHORT).show();
        // Actual implementation would use FFmpeg/OpenGL to show cropped video preview
    }

    @Override
    protected void applyChanges() {
        String outputPath = getExternalFilesDir(null) + "/cropped_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = String.format(
            "-i %s -vf crop=%d:%d:%d:%d %s",
            videoPath, 
            videoView.getWidth() - cropLeft - cropRight,
            videoView.getHeight() - cropTop - cropBottom,
            cropLeft, cropTop, outputPath
        );

        // Placeholder for FFmpeg execution
        showToast("Applying crop settings to video");

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}