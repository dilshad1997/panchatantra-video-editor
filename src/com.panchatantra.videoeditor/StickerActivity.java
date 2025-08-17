// StickerActivity.java
package com.panchatantra.videoeditor.fragments;

import android.widget.Button;
import android.widget.GridLayout;
import android.widget.TextView;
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
        btnReset.setOnClickListener(v -> { selectedSticker = "None"; updateSelectedSticker(); });
    }

    private void setupStickerGrid() {
        for (String sticker : stickers) {
            Button btn = new Button(this);
            btn.setText(sticker);
            btn.setTextSize(24);
            btn.setOnClickListener(v -> { selectedSticker = sticker; updateSelectedSticker(); });
            stickerGrid.addView(btn);
        }
    }

    private void updateSelectedSticker() {
        tvSelectedSticker.setText("Selected: " + selectedSticker);
    }

    @Override
    protected void applyChanges() {
        showToast("Adding sticker: " + selectedSticker);
        returnResult();
    }
}
