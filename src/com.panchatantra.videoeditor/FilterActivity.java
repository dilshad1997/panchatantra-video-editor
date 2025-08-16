package com.panchatantra.videoeditor;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class FilterActivity extends AppCompatActivity {

    private Spinner spinnerFilters;
    private Button btnApply, btnCancel;
    private String videoPath;
    private String tempDir;
    private final String[] filters = {"None", "Grayscale", "Sepia", "Invert"};
    private final String[] filterValues = {"", "lutyuv=y=val:u=128:v=128", "colorchannelmixer=.3:.4:.3:0:.3:.4:.3:0:.3:.4:.3", "negate"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_filter);

        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");

        initViews();
    }

    private void initViews() {
        spinnerFilters = findViewById(R.id.spinnerFilters);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, filters);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFilters.setAdapter(adapter);

        btnApply.setOnClickListener(v -> applyFilter());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void applyFilter() {
        int position = spinnerFilters.getSelectedItemPosition();
        if (position == 0) {
            Toast.makeText(this, "Please select a filter", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent result = new Intent();
        result.putExtra("filter", filterValues[position]);
        result.putExtra("filter_preset", filters[position]); // Pass preset name
        setResult(RESULT_OK, result);
        finish();
    }
}