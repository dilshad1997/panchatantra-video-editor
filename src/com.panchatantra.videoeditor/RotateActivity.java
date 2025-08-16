package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class RotateActivity extends AppCompatActivity {

    private Spinner spinnerRotation;
    private Button btnApply, btnCancel;
    private String videoPath;
    private String tempDir;
    private final String[] rotations = {"None", "90°", "180°", "270°", "Flip Horizontal", "Flip Vertical"};
    private final String[] rotationValues = {"none", "90", "180", "270", "flip_horizontal", "flip_vertical"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rotate);

        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");

        initViews();
    }

    private void initViews() {
        spinnerRotation = findViewById(R.id.spinnerRotation);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, rotations);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRotation.setAdapter(adapter);

        btnApply.setOnClickListener(v -> applyRotation());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void applyRotation() {
        int position = spinnerRotation.getSelectedItemPosition();
        if (position == 0) {
            Toast.makeText(this, "Please select a rotation option", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent result = new Intent();
        result.putExtra("rotation", rotationValues[position]);
        setResult(RESULT_OK, result);
        finish();
    }
}