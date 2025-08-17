package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.View;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class FilterActivity extends BaseEditActivity {

    private LinearLayout filterContainer;
    private TextView tvSelectedFilter;
    private Button btnApply, btnReset;
    private String selectedFilter = "Original";
    private String[] filters = {
        "Original", "Vintage", "Black & White", "Sepia", 
        "Cold", "Warm", "Dramatic", "Soft", "Vivid"
    };

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_filter;
    }

    @Override
    protected void initSpecificViews() {
        filterContainer = findViewById(R.id.filterContainer);
        tvSelectedFilter = findViewById(R.id.tvSelectedFilter);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        
        setupFilterGrid();
        updateSelectedFilter();
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> resetFilter());
    }

    private void setupFilterGrid() {
        filterContainer.removeAllViews();
        
        LinearLayout currentRow = null;
        
        for (int i = 0; i < filters.length; i++) {
            if (i % 3 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                filterContainer.addView(currentRow);
            }
            
            Button filterButton = createFilterButton(filters[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, 120, 1.0f
            );
            params.setMargins(5, 5, 5, 5);
            filterButton.setLayoutParams(params);
            
            currentRow.addView(filterButton);
        }
    }

    private Button createFilterButton(String filterName) {
        Button button = new Button(this);
        button.setText(filterName);
        button.setTextColor(getResources().getColor(android.R.color.white));
        button.setTextSize(12);
        button.setBackgroundResource(R.drawable.edit_button_bg);
        
        button.setOnClickListener(v -> {
            selectedFilter = filterName;
            updateSelectedFilter();
            applyRealTimePreview(filterName);
        });
        
        return button;
    }

    private void updateSelectedFilter() {
        tvSelectedFilter.setText("Filter: " + selectedFilter);
    }

    private void applyRealTimePreview(String filterName) {
        Toast.makeText(this, "Preview: " + filterName + " filter", Toast.LENGTH_SHORT).show();
        // Actual implementation would apply filter preview using FFmpeg/OpenGL
    }

    private void resetFilter() {
        selectedFilter = "Original";
        updateSelectedFilter();
        applyRealTimePreview("Original");
    }

    @Override
    protected void applyChanges() {
        String outputPath = getExternalFilesDir(null) + "/filtered_video_" + System.currentTimeMillis() + ".mp4";
        String ffmpegCommand = getFilterFFmpegCommand(selectedFilter);

        // Placeholder for FFmpeg execution
        showToast("Applying " + selectedFilter + " filter to video");

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    private String getFilterFFmpegCommand(String filterName) {
        String filterCommand;
        switch (filterName) {
            case "Vintage": filterCommand = "curves=vintage"; break;
            case "Black & White": filterCommand = "format=gray"; break;
            case "Sepia": filterCommand = "colorchannelmixer=.3:.4:.3:0:.3:.4:.3"; break;
            case "Cold": filterCommand = "eq=brightness=-0.1:saturation=0.8"; break;
            case "Warm": filterCommand = "eq=brightness=0.1:saturation=1.2"; break;
            case "Dramatic": filterCommand = "eq=contrast=1.5"; break;
            case "Soft": filterCommand = "eq=contrast=0.8:saturation=0.8"; break;
            case "Vivid": filterCommand = "eq=contrast=1.2:saturation=1.5"; break;
            default: filterCommand = "null"; // Original
        }
        return String.format("-i %s -vf %s %s", videoPath, filterCommand, 
                            getExternalFilesDir(null) + "/filtered_video_" + System.currentTimeMillis() + ".mp4");
    }
}