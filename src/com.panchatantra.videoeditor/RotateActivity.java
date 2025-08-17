
// RotateActivity.java
package com.panchatantra.videoeditor.fragments;

import android.widget.Button;
import android.widget.TextView;
import com.panchatantra.videoeditor.R;

public class RotateActivity extends BaseEditActivity {
    private Button btnRotate90, btnRotate180, btnRotate270, btnApply, btnReset;
    private TextView tvRotation;
    private int rotation = 0;

    @Override
    protected int getLayoutResId() { return R.layout.activity_rotate; }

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
        btnRotate90.setOnClickListener(v -> rotate(90));
        btnRotate180.setOnClickListener(v -> rotate(180));
        btnRotate270.setOnClickListener(v -> rotate(270));
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> { rotation = 0; updateRotationDisplay(); });
    }

    private void rotate(int degrees) {
        rotation = (rotation + degrees) % 360;
        updateRotationDisplay();
    }

    private void updateRotationDisplay() {
        tvRotation.setText("Rotation: " + rotation + "°");
    }

    @Override
    protected void applyChanges() {
        showToast("Rotating video by " + rotation + " degrees");
        returnResult();
    }
}
