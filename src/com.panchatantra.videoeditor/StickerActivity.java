package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class StickerActivity extends BaseEditActivity {
    private GridLayout stickerGrid;
    private TextView tvSelectedSticker;
    private Button btnApply, btnReset;
    private String selectedSticker = "None";
    private String[] stickers = {"😀", "😎", "❤️", "⭐", "🔥", "💯", "👍", "🎉"};

    @Override
    protected int getLayoutResId() { return R.layout.activity_sticker; }

    @Override
    protected void initSpecificViews() {
        stickerGrid = findViewById(R.id.stickerGrid);
        tvSelectedSticker = findViewById(R.id.tvSelectedSticker);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        setupStickerGrid();
        updateSelectedSticker();
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> { 
            selectedSticker = "None"; 
            updateSelectedSticker(); 
            applyRealTimePreview(); 
        });
    }

    private void setupStickerGrid() {
        for (String sticker : stickers) {
            Button btn = new Button(this);
            btn.setText(sticker);
            btn.setTextSize(24);
            btn.setOnClickListener(v -> { 
                selectedSticker = sticker; 
                updateSelectedSticker(); 
                applyRealTimePreview(); 
            });
            stickerGrid.addView(btn);
        }
    }

    private void updateSelectedSticker() {
        tvSelectedSticker.setText("Selected: " + selectedSticker);
    }

    protected void applyRealTimePreview() {
        Toast.makeText(this, "Preview: Sticker " + selectedSticker, Toast.LENGTH_SHORT).show();
        // Actual implementation would overlay sticker on video using FFmpeg/OpenGL
    }

    @Override
    protected void applyChanges() {
        if (selectedSticker.equals("None")) {
            showToast("Please select a sticker");
            return;
        }

        String outputPath = getExternalFilesDir(null) + "/stickered_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = String.format(
            "-i %s -vf drawtext=text='%s':fontcolor=white:fontsize=50:x=(w-tw)/2:y=(h-th)/2 %s",
            videoPath, selectedSticker, outputPath
        );

        // Placeholder for FFmpeg execution
        showToast("Adding sticker: " + selectedSticker);

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}