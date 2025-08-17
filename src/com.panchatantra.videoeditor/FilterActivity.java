package com.panchatantra.videoeditor.fragments;

import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.View;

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
            applyFilterPreview(filterName);
        });
        
        return button;
    }

    private void updateSelectedFilter() {
        tvSelectedFilter.setText("Filter: " + selectedFilter);
    }

    private void applyFilterPreview(String filterName) {
        // In a real implementation, you would apply the filter to the video preview
        showToast("Preview: " + filterName + " filter");
    }

    private void resetFilter() {
        selectedFilter = "Original";
        updateSelectedFilter();
        applyFilterPreview("Original");
    }

    @Override
    protected void applyChanges() {
        showToast("Applying " + selectedFilter + " filter to video");
        
        // In a real implementation, you would process the video with the selected filter
        // For now, we'll just return the result
        returnResult();
    }
}