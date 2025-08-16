package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class RotateActivity extends AppCompatActivity {

    private static final String TAG = "RotateActivity";

    private Spinner spinnerRotation;
    private Button btnApply, btnCancel;
    private String videoPath;
    private String tempDir;
    private final String[] rotations = {"None", "90°", "180°", "270°", "Flip Horizontal", "Flip Vertical"};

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
        result.putExtra("rotation", getRotationValue(position));
        result.putExtra("rotate_preset", rotations[position]);
        setResult(RESULT_OK, result);
        finish();
    }

    private String getRotationValue(int position) {
        switch (position) {
            case 1: return "90";
            case 2: return "180";
            case 3: return "270";
            case 4: return "flip_horizontal";
            case 5: return "flip_vertical";
            default: return "";
        }
    }
}