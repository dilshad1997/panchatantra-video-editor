package com.panchatantra.videoeditor;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class CropActivity extends AppCompatActivity {
    
    private RadioGroup radioGroupPresets;
    private EditText editWidth, editHeight, editX, editY;
    private Button btnApply, btnCancel;
    
    private String videoPath;
    private String tempDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crop);
        
        // Get intent data
        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");
        
        initViews();
        setupClickListeners();
    }
    
    private void initViews() {
        radioGroupPresets = findViewById(R.id.radioGroupPresets);
        editWidth = findViewById(R.id.editWidth);
        editHeight = findViewById(R.id.editHeight);
        editX = findViewById(R.id.editX);
        editY = findViewById(R.id.editY);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
    }
    
    private void setupClickListeners() {
        radioGroupPresets.setOnCheckedChangeListener((group, checkedId) -> {
            // Clear custom values when preset is selected
            editWidth.setText("");
            editHeight.setText("");
            editX.setText("");
            editY.setText("");
        });
        
        btnApply.setOnClickListener(v -> applyCrop());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }
    
    private void applyCrop() {
        Intent result = new Intent();
        
        int selectedId = radioGroupPresets.getCheckedRadioButtonId();
        if (selectedId != -1) {
            // Use preset
            RadioButton selectedRadio = findViewById(selectedId);
            String presetName = selectedRadio.getText().toString();
            result.putExtra("crop_type", "preset");
            result.putExtra("preset_name", presetName);
        } else {
            // Use custom values
            String width = editWidth.getText().toString();
            String height = editHeight.getText().toString();
            String x = editX.getText().toString();
            String y = editY.getText().toString();
            
            if (width.isEmpty() || height.isEmpty() || x.isEmpty() || y.isEmpty()) {
                Toast.makeText(this, "Please select a preset or fill all custom values", Toast.LENGTH_SHORT).show();
                return;
            }
            
            result.putExtra("crop_type", "custom");
            result.putExtra("width", width);
            result.putExtra("height", height);
            result.putExtra("x", x);
            result.putExtra("y", y);
        }
        
        setResult(RESULT_OK, result);
        finish();
    }
}