package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.graphics.Color;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public class TextActivity extends BaseEditActivity {

    private EditText etTextInput;
    private TextView tvPreview, tvTextSize, tvTextColor;
    private SeekBar seekBarTextSize;
    private LinearLayout colorContainer, positionContainer;
    private Button btnApply, btnReset;
    
    private String inputText = "";
    private int textSize = 24;
    private int textColor = Color.WHITE;
    private String textPosition = "Center";
    
    private int[] colors = {
        Color.WHITE, Color.BLACK, Color.RED, Color.GREEN, 
        Color.BLUE, Color.YELLOW, Color.CYAN, Color.MAGENTA
    };
    
    private String[] positions = {"Top", "Center", "Bottom"};

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_text;
    }

    @Override
    protected void initSpecificViews() {
        etTextInput = findViewById(R.id.etTextInput);
        tvPreview = findViewById(R.id.tvPreview);
        tvTextSize = findViewById(R.id.tvTextSize);
        tvTextColor = findViewById(R.id.tvTextColor);
        seekBarTextSize = findViewById(R.id.seekBarTextSize);
        colorContainer = findViewById(R.id.colorContainer);
        positionContainer = findViewById(R.id.positionContainer);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        
        setupTextSizeSeekBar();
        setupColorPalette();
        setupPositionButtons();
        updatePreview();
    }

    @Override
    protected void setupSpecificListeners() {
        btnApply.setOnClickListener(v -> applyChanges());
        btnReset.setOnClickListener(v -> resetText());
        
        etTextInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                inputText = s.toString();
                updatePreview();
                applyRealTimePreview();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });
    }

    private void setupTextSizeSeekBar() {
        seekBarTextSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    textSize = progress;
                    updateTextSizeDisplay();
                    updatePreview();
                    applyRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void setupColorPalette() {
        colorContainer.removeAllViews();
        for (int color : colors) {
            Button colorButton = new Button(this);
            colorButton.setBackgroundColor(color);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(50, 50);
            params.setMargins(5, 5, 5, 5);
            colorButton.setLayoutParams(params);
            colorButton.setOnClickListener(v -> {
                textColor = color;
                updateTextColorDisplay();
                updatePreview();
                applyRealTimePreview();
            });
            colorContainer.addView(colorButton);
        }
    }

    private void setupPositionButtons() {
        positionContainer.removeAllViews();
        for (String position : positions) {
            Button positionButton = new Button(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
            );
            params.setMargins(3, 3, 3, 3);
            positionButton.setLayoutParams(params);
            positionButton.setText(position);
            positionButton.setTextColor(Color.WHITE);
            positionButton.setBackgroundResource(R.drawable.edit_button_bg);
            
            positionButton.setOnClickListener(v -> {
                textPosition = position;
                updatePreview();
                applyRealTimePreview();
            });
            
            positionContainer.addView(positionButton);
        }
    }

    private void updatePreview() {
        String previewText = inputText.isEmpty() ? "Sample Text" : inputText;
        tvPreview.setText(previewText);
        tvPreview.setTextColor(textColor);
        tvPreview.setTextSize(textSize);
    }

    private void updateTextSizeDisplay() {
        tvTextSize.setText("Text Size: " + textSize + "px");
    }

    private void updateTextColorDisplay() {
        String colorName = getColorName(textColor);
        tvTextColor.setText("Color: " + colorName);
    }

    private String getColorName(int color) {
        if (color == Color.WHITE) return "White";
        if (color == Color.BLACK) return "Black";
        if (color == Color.RED) return "Red";
        if (color == Color.GREEN) return "Green";
        if (color == Color.BLUE) return "Blue";
        if (color == Color.YELLOW) return "Yellow";
        if (color == Color.CYAN) return "Cyan";
        if (color == Color.MAGENTA) return "Magenta";
        return "Custom";
    }

    private void resetText() {
        inputText = "";
        textSize = 24;
        textColor = Color.WHITE;
        textPosition = "Center";
        
        etTextInput.setText("");
        seekBarTextSize.setProgress(textSize);
        updateTextSizeDisplay();
        updateTextColorDisplay();
        updatePreview();
        applyRealTimePreview();
    }

    private void applyRealTimePreview() {
        String previewText = inputText.isEmpty() ? "Sample Text" : inputText;
        Toast.makeText(this, "Preview: Text '" + previewText + "' at " + textPosition, Toast.LENGTH_SHORT).show();
        // Actual implementation would overlay text on video using FFmpeg/OpenGL
    }

    @Override
    protected void applyChanges() {
        if (inputText.isEmpty()) {
            showToast("Please enter some text");
            return;
        }
        
        String outputPath = getExternalFilesDir(null) + "/texted_video_" + System.currentTimeMillis() + ".mp4";
        String yPosition = textPosition.equals("Top") ? "10" : textPosition.equals("Center") ? "(h-th)/2" : "h-th-10";
        String ffmpegCommand = String.format(
            "-i %s -vf drawtext=text='%s':fontcolor=%s:fontsize=%d:x=(w-tw)/2:y=%s %s",
            videoPath, inputText, String.format("#%06X", (0xFFFFFF & textColor)), textSize, yPosition, outputPath
        );

        // Placeholder for FFmpeg execution
        showToast("Adding text: '" + inputText + "' at " + textPosition);

        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, outputPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}