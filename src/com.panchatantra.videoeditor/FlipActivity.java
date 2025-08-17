
package com.panchatantra.videoeditor.fragments;

import android.widget.Button;
import android.widget.TextView;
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
        btnFlipHorizontal.setOnClickListener(v -> { horizontalFlip = !horizontalFlip; updateFlipStatus(); });
        btnFlipVertical.setOnClickListener(v -> { verticalFlip = !verticalFlip; updateFlipStatus(); });
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> { horizontalFlip = verticalFlip = false; updateFlipStatus(); });
    }

    private void updateFlipStatus() {
        String status = "Flip: ";
        if (horizontalFlip) status += "Horizontal ";
        if (verticalFlip) status += "Vertical ";
        if (!horizontalFlip && !verticalFlip) status += "None";
        tvFlipStatus.setText(status);
    }

    @Override
    protected void applyChanges() {
        showToast("Applying flip transformations");
        returnResult();
    }
}
