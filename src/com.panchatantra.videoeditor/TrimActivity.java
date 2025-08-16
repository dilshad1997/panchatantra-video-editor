package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class TrimActivity extends AppCompatActivity {

    private EditText editStartTime, editEndTime;
    private Button btnApply, btnCancel;
    private String videoPath;
    private String tempDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trim);

        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");

        initViews();
    }

    private void initViews() {
        editStartTime = findViewById(R.id.editStartTime);
        editEndTime = findViewById(R.id.editEndTime);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);

        btnApply.setOnClickListener(v -> applyTrim());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void applyTrim() {
        String startTime = editStartTime.getText().toString().trim();
        String endTime = editEndTime.getText().toString().trim();
        if (startTime.isEmpty() || endTime.isEmpty()) {
            Toast.makeText(this, "Please enter start and end times", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent result = new Intent();
        result.putExtra("start_time", startTime);
        result.putExtra("end_time", endTime);
        setResult(RESULT_OK, result);
        finish();
    }
}