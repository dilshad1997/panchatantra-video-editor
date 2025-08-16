
package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.ArrayAdapter;

public class CropActivity extends AppCompatActivity {

    private static final String TAG = "CropActivity";

    private EditText etStartTime, etEndTime;
    private Spinner spinnerCropPreset;
    private Button btnApply, btnCancel;
    private String videoPath;
    private String tempDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crop);

        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");

        initViews();
    }

    private void initViews() {
        etStartTime = findViewById(R.id.etStartTime);
        etEndTime = findViewById(R.id.etEndTime);
        spinnerCropPreset = findViewById(R.id.spinnerCropPreset);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.crop_presets, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCropPreset.setAdapter(adapter);

        btnApply.setOnClickListener(v -> applyCrop());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void applyCrop() {
        String startTime = etStartTime.getText().toString().trim();
        String endTime = etEndTime.getText().toString().trim();
        String cropPreset = spinnerCropPreset.getSelectedItem().toString();
        if (!startTime.isEmpty() || !endTime.isEmpty() || !cropPreset.equals("None")) {
            Intent result = new Intent();
            result.putExtra("start_time", startTime.isEmpty() ? null : startTime);
            result.putExtra("end_time", endTime.isEmpty() ? null : endTime);
            result.putExtra("crop_preset", !cropPreset.equals("None") ? cropPreset : null);
            setResult(RESULT_OK, result);
            finish();
        } else {
            Toast.makeText(this, "Enter start/end time or select a preset", Toast.LENGTH_SHORT).show();
        }
    }
}