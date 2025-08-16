package com.panchatantra.videoeditor;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class TextOverlayActivity extends AppCompatActivity {
    
    private EditText editTextInput;
    private TextView previewText;
    private RelativeLayout previewArea;
    private SeekBar seekBarSize;
    private Button btnBold, btnItalic, btnColor, btnFont, btnApply, btnCancel;
    
    private boolean isBold = false;
    private boolean isItalic = false;
    private int textColor = Color.WHITE;
    private int textSize = 30;
    private float textX = 0.5f; // Center
    private float textY = 0.5f; // Center
    private String selectedFont = "default";
    
    private String videoPath;
    private String tempDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_text_overlay);
        
        // Get intent data
        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");
        
        initViews();
        setupClickListeners();
        updatePreview();
    }
    
    private void initViews() {
        editTextInput = findViewById(R.id.editTextInput);
        previewText = findViewById(R.id.previewText);
        previewArea = findViewById(R.id.previewArea);
        seekBarSize = findViewById(R.id.seekBarSize);
        btnBold = findViewById(R.id.btnBold);
        btnItalic = findViewById(R.id.btnItalic);
        btnColor = findViewById(R.id.btnColor);
        btnFont = findViewById(R.id.btnFont);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);
        
        // Set initial values
        seekBarSize.setProgress(textSize);
        seekBarSize.setMax(100);
    }
    
    private void setupClickListeners() {
        editTextInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                previewText.setText(s.toString());
            }
            
            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });
        
        seekBarSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                textSize = Math.max(10, progress);
                updatePreview();
            }
            
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        btnBold.setOnClickListener(v -> {
            isBold = !isBold;
            btnBold.setBackgroundColor(isBold ? Color.GREEN : Color.GRAY);
            updatePreview();
        });
        
        btnItalic.setOnClickListener(v -> {
            isItalic = !isItalic;
            btnItalic.setBackgroundColor(isItalic ? Color.GREEN : Color.GRAY);
            updatePreview();
        });
        
        btnColor.setOnClickListener(v -> showColorDialog());
        btnFont.setOnClickListener(v -> showFontDialog());
        
        btnApply.setOnClickListener(v -> applyTextOverlay());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        
        // Make text draggable
        previewText.setOnTouchListener(new View.OnTouchListener() {
            private float dX, dY;
            
            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        dX = view.getX() - event.getRawX();
                        dY = view.getY() - event.getRawY();
                        break;
                    case MotionEvent.ACTION_MOVE:
                        float newX = event.getRawX() + dX;
                        float newY = event.getRawY() + dY;
                        
                        // Keep within bounds
                        if (newX >= 0 && newX <= previewArea.getWidth() - view.getWidth()) {
                            view.setX(newX);
                            textX = newX / previewArea.getWidth();
                        }
                        if (newY >= 0 && newY <= previewArea.getHeight() - view.getHeight()) {
                            view.setY(newY);
                            textY = newY / previewArea.getHeight();
                        }
                        break;
                }
                return true;
            }
        });
    }
    
    private void updatePreview() {
        previewText.setTextSize(textSize);
        previewText.setTextColor(textColor);
        
        int style = Typeface.NORMAL;
        if (isBold && isItalic) {
            style = Typeface.BOLD_ITALIC;
        } else if (isBold) {
            style = Typeface.BOLD;
        } else if (isItalic) {
            style = Typeface.ITALIC;
        }
        
        previewText.setTypeface(Typeface.create(selectedFont, style));
        
        // Position text
        RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams) previewText.getLayoutParams();
        if (params == null) {
            params = new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            );
        }
        
        previewText.post(() -> {
            int x = (int) (textX * (previewArea.getWidth() - previewText.getWidth()));
            int y = (int) (textY * (previewArea.getHeight() - previewText.getHeight()));
            previewText.setX(Math.max(0, x));
            previewText.setY(Math.max(0, y));
        });
        
        previewText.setLayoutParams(params);
    }
    
    private void showColorDialog() {
        String[] colors = {"White", "Black", "Red", "Green", "Blue", "Yellow", "Purple", "Orange"};
        int[] colorValues = {Color.WHITE, Color.BLACK, Color.RED, Color.GREEN, 
                           Color.BLUE, Color.YELLOW, Color.MAGENTA, Color.rgb(255, 165, 0)};
        
        new AlertDialog.Builder(this)
            .setTitle("Select Text Color")
            .setItems(colors, (dialog, which) -> {
                textColor = colorValues[which];
                btnColor.setBackgroundColor(textColor);
                updatePreview();
            })
            .show();
    }
    
    private void showFontDialog() {
        String[] fonts = {"Default", "Serif", "Sans Serif", "Monospace"};
        String[] fontValues = {"default", "serif", "sans-serif", "monospace"};
        
        new AlertDialog.Builder(this)
            .setTitle("Select Font")
            .setItems(fonts, (dialog, which) -> {
                selectedFont = fontValues[which];
                updatePreview();
            })
            .show();
    }
    
    private void applyTextOverlay() {
        String text = editTextInput.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, "Please enter text", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Return result with text parameters
        Intent result = new Intent();
        result.putExtra("text", text);
        result.putExtra("size", textSize);
        result.putExtra("color", textColor);
        result.putExtra("bold", isBold);
        result.putExtra("italic", isItalic);
        result.putExtra("font", selectedFont);
        result.putExtra("x_position", textX);
        result.putExtra("y_position", textY);
        
        setResult(RESULT_OK, result);
        finish();
    }
}