package com.panchatantra.videoeditor;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback;
import com.arthenica.ffmpegkit.Statistics;
import com.arthenica.ffmpegkit.StatisticsCallback;
import java.io.File;
import java.util.concurrent.Executors;

public class TextOverlayActivity extends AppCompatActivity {
    private static final String TAG = "TextOverlayActivity";

    private EditText editTextInput;
    private TextView previewText;
    private RelativeLayout previewArea;
    private SeekBar seekBarSize;
    private Button btnBold, btnItalic, btnColor, btnFont, btnApply, btnCancel;
    private ProgressBar progressBar;
    private TextView tvProgress;

    private boolean isBold = false;
    private boolean isItalic = false;
    private int textColor = Color.WHITE;
    private int textSize = 30;
    private float textX = 0.5f;
    private float textY = 0.5f;
    private String selectedFont = "default";
    private String fontPath = "/system/fonts/DroidSans.ttf";
    
    private String videoPath;
    private String tempDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_text_overlay);
        
        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");
        
        if (videoPath == null || tempDir == null) {
            Toast.makeText(this, "Invalid video path", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        
        setupFontPath();
        initViews();
        setupClickListeners();
        updatePreview();
    }

    private void setupFontPath() {
        // Try to find system fonts
        String[] systemFonts = {
            "/system/fonts/DroidSans.ttf",
            "/system/fonts/Roboto-Regular.ttf",
            "/system/fonts/NotoSans-Regular.ttf"
        };
        
        for (String font : systemFonts) {
            if (new File(font).exists()) {
                fontPath = font;
                break;
            }
        }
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
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);

        seekBarSize.setProgress(textSize);
        seekBarSize.setMax(100);
        
        // Hide progress initially
        progressBar.setVisibility(android.view.View.GONE);
        tvProgress.setVisibility(android.view.View.GONE);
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

        setupTextDragging();
    }

    private void setupTextDragging() {
        previewText.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    float dX = v.getX() - event.getRawX();
                    float dY = v.getY() - event.getRawY();
                    v.setOnTouchListener((v1, event1) -> {
                        switch (event1.getAction()) {
                            case MotionEvent.ACTION_MOVE:
                                float newX = event1.getRawX() + dX;
                                float newY = event1.getRawY() + dY;
                                if (newX >= 0 && newX <= previewArea.getWidth() - v1.getWidth()) {
                                    v1.setX(newX);
                                    textX = newX / previewArea.getWidth();
                                }
                                if (newY >= 0 && newY <= previewArea.getHeight() - v1.getHeight()) {
                                    v1.setY(newY);
                                    textY = newY / previewArea.getHeight();
                                }
                                break;
                        }
                        return true;
                    });
                    break;
            }
            return true;
        });
    }

    private void updatePreview() {
        previewText.setTextSize(textSize);
        previewText.setTextColor(textColor);
        
        int style = Typeface.NORMAL;
        if (isBold && isItalic) style = Typeface.BOLD_ITALIC;
        else if (isBold) style = Typeface.BOLD;
        else if (isItalic) style = Typeface.ITALIC;
        
        previewText.setTypeface(Typeface.create(selectedFont, style));
    }

    private void showColorDialog() {
        String[] colors = {"White", "Black", "Red", "Green", "Blue", "Yellow", "Purple", "Orange"};
        int[] colorValues = {Color.WHITE, Color.BLACK, Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW, Color.MAGENTA, Color.rgb(255, 165, 0)};
        
        new AlertDialog.Builder(this)
                .setTitle("Select Text Color")
                .setItems(colors, (dialog, which) -> {
                    textColor = colorValues[which];
                    btnColor.setBackgroundColor(textColor);
                    updatePreview();
                }).show();
    }

    private void showFontDialog() {
        String[] fonts = {"Default", "Serif", "Sans Serif", "Monospace"};
        String[] fontValues = {"default", "serif", "sans-serif", "monospace"};
        
        new AlertDialog.Builder(this)
                .setTitle("Select Font")
                .setItems(fonts, (dialog, which) -> {
                    selectedFont = fontValues[which];
                    updatePreview();
                }).show();
    }

    private void applyTextOverlay() {
        String text = editTextInput.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, "Please enter text", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show progress
        progressBar.setVisibility(android.view.View.VISIBLE);
        tvProgress.setVisibility(android.view.View.VISIBLE);
        tvProgress.setText("Adding text overlay...");
        btnApply.setEnabled(false);

        String outputPath = tempDir + "text_overlay_" + System.currentTimeMillis() + ".mp4";

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = performTextOverlay(text, outputPath);
            
            runOnUiThread(() -> {
                progressBar.setVisibility(android.view.View.GONE);
                tvProgress.setVisibility(android.view.View.GONE);
                btnApply.setEnabled(true);
                
                if (success) {
                    Intent result = new Intent();
                    result.putExtra("output_path", outputPath);
                    result.putExtra("text", text);
                    result.putExtra("font_size", textSize);
                    result.putExtra("font_color", getColorName(textColor));
                    result.putExtra("x", (int)(textX * 100));
                    result.putExtra("y", (int)(textY * 100));
                    setResult(RESULT_OK, result);
                    finish();
                } else {
                    Toast.makeText(this, "Text overlay failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean performTextOverlay(String text, String outputPath) {
        try {
            // Clean text for FFmpeg
            String cleanText = text.replace("'", "\\'").replace("\"", "\\\"").replace(":", "\\:");
            String colorName = getColorName(textColor);

            // Build drawtext filter
            StringBuilder drawTextFilter = new StringBuilder();
            drawTextFilter.append("drawtext=");
            
            if (fontPath != null && new File(fontPath).exists()) {
                drawTextFilter.append("fontfile='").append(fontPath).append("':");
            }
            
            drawTextFilter.append("text='").append(cleanText).append("':");
            drawTextFilter.append("fontcolor=").append(colorName).append(":");
            drawTextFilter.append("fontsize=").append(textSize).append(":");
            
            // Position
            int x = (int)(textX * 100);
            int y = (int)(textY * 100);
            if (x == 50 && y == 50) {
                drawTextFilter.append("x=(w-text_w)/2:y=(h-text_h)/2");
            } else {
                drawTextFilter.append("x=").append(x).append(":y=").append(y);
            }

            String command = String.format(
                "-i \"%s\" -vf \"%s\" -c:a copy -y \"%s\"",
                videoPath, drawTextFilter.toString(), outputPath
            );

            Log.d(TAG, "Text overlay command: " + command);

            FFmpegSession session = FFmpegKit.executeAsync(command,
                new FFmpegSessionCompleteCallback() {
                    @Override
                    public void apply(FFmpegSession session) {
                        runOnUiThread(() -> {
                            if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                Log.e(TAG, "Text overlay failed: " + session.getFailStackTrace());
                            }
                        });
                    }
                },
                null,
                new StatisticsCallback() {
                    @Override
                    public void apply(Statistics statistics) {
                        runOnUiThread(() -> {
                            if (statistics != null) {
                                int progress = (int) (statistics.getTime() / 1000.0 * 2);
                                progressBar.setProgress(Math.min(progress, 100));
                                tvProgress.setText("Processing: " + Math.min(progress, 100) + "%");
                            }
                        });
                    }
                });

            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Text overlay failed: " + e.getMessage());
            return false;
        }
    }

    private String getColorName(int color) {
        if (color == Color.WHITE) return "white";
        if (color == Color.BLACK) return "black";
        if (color == Color.RED) return "red";
        if (color == Color.GREEN) return "green";
        if (color == Color.BLUE) return "blue";
        if (color == Color.YELLOW) return "yellow";
        return "white"; // default
    }
}
