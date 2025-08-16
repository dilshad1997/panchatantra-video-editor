

package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class SpeedControlActivity extends AppCompatActivity {

    private static final String TAG = "SpeedControlActivity";

    private SeekBar seekBarSpeed;
    private TextView tvSpeedValue;
    private Button btnApply, btnCancel;
    private String videoPath;
    private String tempDir;
    private float speed = 1.0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_speed_control);

        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");

        initViews();
    }

    private void initViews() {
        seekBarSpeed = findViewById(R.id.seekBarSpeed);
        tvSpeedValue = findViewById(R.id.tvSpeedValue);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);

        seekBarSpeed.setMax(400); // 0.25x to 4x
        seekBarSpeed.setProgress(100); // Default 1x
        tvSpeedValue.setText("Speed: 1.0x");

        seekBarSpeed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                speed = 0.25f + (progress / 100.0f) * (4.0f - 0.25f);
                tvSpeedValue.setText(String.format("Speed: %.2fx", speed));
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnApply.setOnClickListener(v -> applySpeed());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void applySpeed() {
        Intent result = new Intent();
        result.putExtra("speed", speed);
        result.putExtra("speed_preset", speed == 1.0f ? "normal" : speed > 1.0f ? "fast" : "slow");
        setResult(RESULT_OK, result);
        finish();
    }
}