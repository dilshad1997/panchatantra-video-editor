package com.panchatantra.videoeditor.fragments;

import android.animation.ObjectAnimator;
import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextWatcher;
import android.text.Editable;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Switch;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TextActivity extends BaseEditActivity {

    private static final String TAG = "TextActivity";

    // UI Components
    private EditText etTextInput;
    private TextView tvPreview, tvTextSize, tvTextColor, tvTextFont, tvTextOpacity, tvTextStroke, tvTextShadow;
    private SeekBar seekBarTextSize, seekBarOpacity, seekBarStroke, seekBarShadow, seekBarRotation;
    private LinearLayout colorContainer, positionContainer, fontContainer, styleContainer;
    private Switch switchBold, switchItalic, switchUnderline, switchShadow, switchStroke, switchAnimation;
    private Button btnApply, btnReset, btnPreview;
    private RelativeLayout textPreviewContainer;

    // Text properties
    private String inputText = "";
    private int textSize = 32;
    private int textColor = Color.WHITE;
    private int backgroundColor = Color.TRANSPARENT;
    private int strokeColor = Color.BLACK;
    private String textPosition = "Center";
    private String fontFamily = "Default";
    private float textOpacity = 1.0f;
    private float strokeWidth = 0f;
    private float shadowRadius = 0f;
    private float textRotation = 0f;
    private boolean isBold = false;
    private boolean isItalic = false;
    private boolean isUnderline = false;
    private boolean hasShadow = false;
    private boolean hasStroke = false;
    private boolean hasAnimation = false;

    // 🔧 NEW: Processing variables like FlipActivity
    private boolean isProcessing = false;
    private ProgressDialog progressDialog;
    private String previewPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // Animation and preview
    private Handler previewHandler;
    private ObjectAnimator textAnimator;

    // Color palettes
    private int[] textColors = {
            Color.WHITE, Color.BLACK, Color.RED, Color.GREEN,
            Color.BLUE, Color.YELLOW, Color.CYAN, Color.MAGENTA,
            Color.parseColor("#FF6B35"), Color.parseColor("#4ECDC4"),
            Color.parseColor("#45B7D1"), Color.parseColor("#96CEB4"),
            Color.parseColor("#FECA57"), Color.parseColor("#FF9FF3"),
            Color.parseColor("#54A0FF"), Color.parseColor("#5F27CD")
    };

    private int[] backgroundColors = {
            Color.TRANSPARENT, Color.parseColor("#80000000"), Color.parseColor("#80FFFFFF"),
            Color.parseColor("#80FF0000"), Color.parseColor("#8000FF00"), Color.parseColor("#800000FF"),
            Color.parseColor("#80FFFF00"), Color.parseColor("#8000FFFF"), Color.parseColor("#80FF00FF")
    };

    private String[] fontFamilies = {"Default", "Serif", "Sans-Serif", "Monospace"};
    private String[] positions = {"Top-Left", "Top-Center", "Top-Right", "Center-Left",
            "Center", "Center-Right", "Bottom-Left", "Bottom-Center", "Bottom-Right"};

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_text;
    }

    @Override
    protected void initSpecificViews() {
        Log.d(TAG, "Initializing TextActivity with video: " + videoPath);
        
        initTextControls();
        initSeekBars();
        initContainers();
        initSwitches();
        setupTextPreview();
        setupColorPalettes();
        setupFontOptions();
        setupPositionButtons();
        updateAllDisplays();
        previewHandler = new Handler(Looper.getMainLooper());
    }

    private void initTextControls() {
        etTextInput = findViewById(R.id.etTextInput);
        tvPreview = findViewById(R.id.tvPreview);
        tvTextSize = findViewById(R.id.tvTextSize);
        tvTextColor = findViewById(R.id.tvTextColor);
        tvTextFont = findViewById(R.id.tvTextFont);
        tvTextOpacity = findViewById(R.id.tvTextOpacity);
        tvTextStroke = findViewById(R.id.tvTextStroke);
        tvTextShadow = findViewById(R.id.tvTextShadow);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnPreview = findViewById(R.id.btnPreview);
        textPreviewContainer = findViewById(R.id.textPreviewContainer);

        // 🔧 VALIDATION: Check if all required views are found
        if (etTextInput == null || tvPreview == null || btnApply == null || 
            btnReset == null || textPreviewContainer == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }
    }

    private void initSeekBars() {
        seekBarTextSize = findViewById(R.id.seekBarTextSize);
        seekBarOpacity = findViewById(R.id.seekBarOpacity);
        seekBarStroke = findViewById(R.id.seekBarStroke);
        seekBarShadow = findViewById(R.id.seekBarShadow);
        seekBarRotation = findViewById(R.id.seekBarRotation);

        // Set ranges
        seekBarTextSize.setMax(72);
        seekBarTextSize.setProgress(textSize);
        seekBarOpacity.setMax(100);
        seekBarOpacity.setProgress(100);
        seekBarStroke.setMax(10);
        seekBarShadow.setMax(20);
        seekBarRotation.setMax(360);
        seekBarRotation.setProgress(180); // 0 degrees at center
    }

    private void initContainers() {
        colorContainer = findViewById(R.id.colorContainer);
        positionContainer = findViewById(R.id.positionContainer);
        fontContainer = findViewById(R.id.fontContainer);
        styleContainer = findViewById(R.id.styleContainer);
    }

    private void initSwitches() {
        switchBold = findViewById(R.id.switchBold);
        switchItalic = findViewById(R.id.switchItalic);
        switchUnderline = findViewById(R.id.switchUnderline);
        switchShadow = findViewById(R.id.switchShadow);
        switchStroke = findViewById(R.id.switchStroke);
        switchAnimation = findViewById(R.id.switchAnimation);
    }

    @Override
    protected void setupSpecificListeners() {
        // 🔧 FIXED: Add processing state checks like FlipActivity
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetAllText();
            }
        });
        
        btnPreview.setOnClickListener(v -> {
            if (!isProcessing) {
                togglePreviewAnimation();
            }
        });

        // Text input listener
        etTextInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!isProcessing) {
                    inputText = s.toString();
                    updateTextPreview();
                    debouncedRealTimePreview();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // SeekBar listeners
        setupSeekBarListeners();
        // Switch listeners
        setupSwitchListeners();
    }

    private void setupSeekBarListeners() {
        seekBarTextSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    textSize = Math.max(12, progress); // Minimum size 12
                    updateTextSizeDisplay();
                    updateTextPreview();
                    debouncedRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekBarOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    textOpacity = progress / 100.0f;
                    updateOpacityDisplay();
                    updateTextPreview();
                    debouncedRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekBarStroke.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    strokeWidth = progress;
                    updateStrokeDisplay();
                    updateTextPreview();
                    debouncedRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekBarShadow.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    shadowRadius = progress;
                    updateShadowDisplay();
                    updateTextPreview();
                    debouncedRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekBarRotation.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    textRotation = progress - 180; // -180 to +180 degrees
                    updateTextPreview();
                    debouncedRealTimePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void setupSwitchListeners() {
        switchBold.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isProcessing) {
                isBold = isChecked;
                updateTextPreview();
                debouncedRealTimePreview();
            }
        });

        switchItalic.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isProcessing) {
                isItalic = isChecked;
                updateTextPreview();
                debouncedRealTimePreview();
            }
        });

        switchUnderline.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isProcessing) {
                isUnderline = isChecked;
                updateTextPreview();
                debouncedRealTimePreview();
            }
        });

        switchShadow.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isProcessing) {
                hasShadow = isChecked;
                findViewById(R.id.shadowControls).setVisibility(isChecked ? View.VISIBLE : View.GONE);
                updateTextPreview();
                debouncedRealTimePreview();
            }
        });

        switchStroke.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isProcessing) {
                hasStroke = isChecked;
                findViewById(R.id.strokeControls).setVisibility(isChecked ? View.VISIBLE : View.GONE);
                updateTextPreview();
                debouncedRealTimePreview();
            }
        });

        switchAnimation.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isProcessing) {
                hasAnimation = isChecked;
                if (isChecked) {
                    startTextAnimation();
                } else {
                    stopTextAnimation();
                }
            }
        });
    }

    // 🔧 NEW: Real-time preview like FlipActivity
    @Override
    protected void applyRealTimePreview() {
        if (!isVideoReady || isProcessing) {
            showToast("Video not ready for preview");
            return;
        }

        if (inputText.isEmpty()) {
            // Reset to original video if no text
            videoView.stopPlayback();
            videoView.setVideoPath(videoPath);
            videoView.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            showToast("Preview: No text overlay");
            return;
        }

        // Generate preview path
        previewPath = generateOutputPath("text_preview");
        
        // Prepare input path
        String inputPath = videoPath;
        if (videoPath.startsWith("content://")) {
            inputPath = copyVideoToInternalStorage(videoPath);
            if (inputPath == null) {
                showToast("Failed to prepare video for preview");
                return;
            }
        }

        final String finalInputPath = inputPath;
        final String finalPreviewPath = previewPath;
        
        // Build FFmpeg command for text overlay
        String ffmpegCmd = buildTextOverlayCommand(finalInputPath, finalPreviewPath, true);
        Log.d(TAG, "Preview FFmpeg command: " + ffmpegCmd);

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating text preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        // Execute FFmpeg command
        FFmpegKit.executeAsync(ffmpegCmd, session -> {
            uiHandler.post(() -> {
                progressDialog.dismiss();
                isProcessing = false;
                setButtonsEnabled(true);
                
                if (ReturnCode.isSuccess(session.getReturnCode())) {
                    File previewFile = new File(finalPreviewPath);
                    if (previewFile.exists() && previewFile.length() > 0) {
                        Log.d(TAG, "✅ Text preview generated successfully");
                        videoView.stopPlayback();
                        videoView.setVideoPath(finalPreviewPath);
                        videoView.start();
                        isPlaying = true;
                        btnPlayPause.setImageResource(R.drawable.ic_pause);
                        showToast("Preview: Text overlay applied");
                    } else {
                        Log.e(TAG, "❌ Preview file not created properly");
                        showToast("Preview file creation failed");
                    }
                } else {
                    Log.e(TAG, "❌ FFmpeg failed: " + session.getFailStackTrace());
                    showToast("Preview generation failed");
                }
                
                // Cleanup
                if (!finalInputPath.equals(videoPath)) {
                    new File(finalInputPath).delete();
                }
            });
        });
    }

    // 🔧 COMPLETELY REWRITTEN: Real FFmpeg processing like FlipActivity
    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        if (inputText.isEmpty()) {
            showToast("Please enter some text");
            return;
        }

        Log.d(TAG, "Applying text changes - Input: " + inputText + ", Original video: " + videoPath);

        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Applying text overlay...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("texted_video");
                String tempInputPath = videoPath;
                
                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) throw new Exception("Failed to prepare video");
                }

                final String finalTempInputPath = tempInputPath;
                final String finalOutputPath = outputPath;
                
                // Build final FFmpeg command
                String ffmpegCmd = buildTextOverlayCommand(finalTempInputPath, finalOutputPath, false);
                Log.d(TAG, "Final FFmpeg command: " + ffmpegCmd);

                FFmpegKit.executeAsync(ffmpegCmd, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);
                        
                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(finalOutputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Text overlay applied successfully");
                                showToast("Text overlay applied successfully!");
                                returnResult(finalOutputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Processing failed");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg processing failed: " + session.getFailStackTrace());
                            showToast("Failed to apply text overlay");
                            returnResult(videoPath);
                        }
                        
                        // Cleanup
                        if (!finalTempInputPath.equals(videoPath)) {
                            new File(finalTempInputPath).delete();
                        }
                        
                        if (previewPath != null) {
                            new File(previewPath).delete();
                        }
                    });
                });
                
            } catch (Exception e) {
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Error: " + e.getMessage());
                    Log.e(TAG, "Exception in applyChanges: " + e.getMessage(), e);
                });
            }
        });
    }

    // 🔧 NEW: Build FFmpeg command for text overlay
    private String buildTextOverlayCommand(String inputPath, String outputPath, boolean isPreview) {
        // Build text style parameters
        String fontPath = "/system/fonts/Roboto-Regular.ttf"; // Android default font
        String fontColor = String.format("0x%06X", (0xFFFFFF & textColor));
        String xPos = getXPositionForFFmpeg();
        String yPos = getYPositionForFFmpeg();
        
        // Build text filter
        StringBuilder textFilter = new StringBuilder();
        textFilter.append("drawtext=");
        textFilter.append("fontfile='").append(fontPath).append("':");
        textFilter.append("text='").append(inputText.replace("'", "\\'")).append("':");
        textFilter.append("fontcolor=").append(fontColor).append(":");
        textFilter.append("fontsize=").append(textSize).append(":");
        textFilter.append("x=").append(xPos).append(":");
        textFilter.append("y=").append(yPos).append(":");
        textFilter.append("alpha=").append(String.format("%.2f", textOpacity));
        
        // Add bold/italic support
        if (isBold || isItalic) {
            // Note: FFmpeg text styling is limited, but we can try different fonts
            if (isBold && isItalic) {
                textFilter.append(":fontfile='/system/fonts/Roboto-BoldItalic.ttf'");
            } else if (isBold) {
                textFilter.append(":fontfile='/system/fonts/Roboto-Bold.ttf'");
            } else if (isItalic) {
                textFilter.append(":fontfile='/system/fonts/Roboto-Italic.ttf'");
            }
        }
        
        // Add shadow if enabled
        if (hasShadow && shadowRadius > 0) {
            textFilter.append(":shadowx=2:shadowy=2:shadowcolor=black");
        }
        
        // Build final command
        String timeLimit = isPreview ? "-t 3" : "";
        
        return String.format("-y -i %s -vf \"%s\" %s -c:a copy %s",
                inputPath, textFilter.toString(), timeLimit, outputPath);
    }

    private String getXPositionForFFmpeg() {
        String[] parts = textPosition.split("-");
        String horizontal = parts.length > 1 ? parts[1] : "Center";
        
        switch (horizontal) {
            case "Left": return "10";
            case "Center": return "(w-text_w)/2";
            case "Right": return "w-text_w-10";
            default: return "(w-text_w)/2";
        }
    }

    private String getYPositionForFFmpeg() {
        String[] parts = textPosition.split("-");
        String vertical = parts[0];
        
        switch (vertical) {
            case "Top": return "10";
            case "Center": return "(h-text_h)/2";
            case "Bottom": return "h-text_h-10";
            default: return "(h-text_h)/2";
        }
    }

    // 🔧 NEW: Enable/disable buttons during processing
    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnPreview.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        etTextInput.setEnabled(enabled);
        
        // Disable seekbars and switches
        seekBarTextSize.setEnabled(enabled);
        seekBarOpacity.setEnabled(enabled);
        seekBarStroke.setEnabled(enabled);
        seekBarShadow.setEnabled(enabled);
        seekBarRotation.setEnabled(enabled);
        
        switchBold.setEnabled(enabled);
        switchItalic.setEnabled(enabled);
        switchUnderline.setEnabled(enabled);
        switchShadow.setEnabled(enabled);
        switchStroke.setEnabled(enabled);
        switchAnimation.setEnabled(enabled);
    }

    // Rest of the methods remain the same...
    private void setupTextPreview() {
        updateTextPreview();
    }

    private void setupColorPalettes() {
        // Text colors
        colorContainer.removeAllViews();
        for (int color : textColors) {
            Button colorButton = createColorButton(color, true);
            colorContainer.addView(colorButton);
        }

        // Background colors
        LinearLayout bgColorContainer = findViewById(R.id.bgColorContainer);
        if (bgColorContainer != null) {
            bgColorContainer.removeAllViews();
            for (int color : backgroundColors) {
                Button colorButton = createColorButton(color, false);
                bgColorContainer.addView(colorButton);
            }
        }
    }

    private Button createColorButton(int color, boolean isTextColor) {
        Button colorButton = new Button(this);
        colorButton.setBackgroundColor(color);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(60, 60);
        params.setMargins(5, 5, 5, 5);
        colorButton.setLayoutParams(params);
        
        colorButton.setOnClickListener(v -> {
            if (!isProcessing) {
                if (isTextColor) {
                    textColor = color;
                    updateTextColorDisplay();
                } else {
                    backgroundColor = color;
                }
                
                updateTextPreview();
                debouncedRealTimePreview();
                
                // Visual feedback
                ObjectAnimator.ofFloat(colorButton, "scaleX", 1.0f, 1.2f, 1.0f).setDuration(200).start();
                ObjectAnimator.ofFloat(colorButton, "scaleY", 1.0f, 1.2f, 1.0f).setDuration(200).start();
            }
        });
        
        return colorButton;
    }

    private void setupFontOptions() {
        fontContainer.removeAllViews();
        for (String font : fontFamilies) {
            Button fontButton = new Button(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
            );
            params.setMargins(3, 3, 3, 3);
            fontButton.setLayoutParams(params);
            fontButton.setText(font);
            fontButton.setTextColor(Color.WHITE);
            fontButton.setBackgroundResource(R.drawable.edit_button_bg);
            
            fontButton.setOnClickListener(v -> {
                if (!isProcessing) {
                    fontFamily = font;
                    updateTextPreview();
                    updateFontDisplay();
                    debouncedRealTimePreview();
                    showToast("Font: " + font);
                }
            });
            
            fontContainer.addView(fontButton);
        }
    }

    private void setupPositionButtons() {
        positionContainer.removeAllViews();
        // Create 3x3 grid for positions
        for (int i = 0; i < 3; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            ));
            
            for (int j = 0; j < 3; j++) {
                int index = i * 3 + j;
                if (index < positions.length) {
                    Button positionButton = new Button(this);
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                            0, 80, 1.0f
                    );
                    params.setMargins(2, 2, 2, 2);
                    positionButton.setLayoutParams(params);
                    positionButton.setText(positions[index].replace("-", "\n"));
                    positionButton.setTextSize(10);
                    positionButton.setTextColor(Color.WHITE);
                    positionButton.setBackgroundResource(R.drawable.edit_button_bg);
                    
                    positionButton.setOnClickListener(v -> {
                        if (!isProcessing) {
                            textPosition = positions[index];
                            updateTextPreview();
                            debouncedRealTimePreview();
                            showToast("Position: " + textPosition);
                        }
                    });
                    
                    row.addView(positionButton);
                }
            }
            positionContainer.addView(row);
        }
    }

    private void updateTextPreview() {
        String previewText = inputText.isEmpty() ? "Sample Text" : inputText;
        tvPreview.setText(previewText);
        tvPreview.setTextColor(applyOpacity(textColor, textOpacity));
        tvPreview.setTextSize(textSize);
        tvPreview.setRotation(textRotation);

        // Apply font family
        Typeface typeface = getTypefaceForFamily(fontFamily);
        if (typeface != null) {
            tvPreview.setTypeface(typeface, getTextStyle());
        }

        // Apply position
        updateTextPosition();
        
        // Apply background
        tvPreview.setBackgroundColor(backgroundColor);
        
        // Apply shadow
        if (hasShadow && shadowRadius > 0) {
            tvPreview.setShadowLayer(shadowRadius, 2, 2, Color.BLACK);
        } else {
            tvPreview.setShadowLayer(0, 0, 0, Color.TRANSPARENT);
        }
    }

    private int applyOpacity(int color, float opacity) {
        int alpha = (int) (Color.alpha(color) * opacity);
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private Typeface getTypefaceForFamily(String family) {
        switch (family) {
            case "Serif": return Typeface.SERIF;
            case "Sans-Serif": return Typeface.SANS_SERIF;
            case "Monospace": return Typeface.MONOSPACE;
            default: return Typeface.DEFAULT;
        }
    }

    private int getTextStyle() {
        int style = Typeface.NORMAL;
        if (isBold) style |= Typeface.BOLD;
        if (isItalic) style |= Typeface.ITALIC;
        return style;
    }

    private void updateTextPosition() {
        RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams) tvPreview.getLayoutParams();
        
        // Clear all rules
        params.removeRule(RelativeLayout.ALIGN_PARENT_TOP);
        params.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        params.removeRule(RelativeLayout.ALIGN_PARENT_LEFT);
        params.removeRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        params.removeRule(RelativeLayout.CENTER_IN_PARENT);
        params.removeRule(RelativeLayout.CENTER_HORIZONTAL);
        params.removeRule(RelativeLayout.CENTER_VERTICAL);

        switch (textPosition) {
            case "Top-Left":
                params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
                params.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
                break;
            case "Top-Center":
                params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
                params.addRule(RelativeLayout.CENTER_HORIZONTAL);
                break;
            case "Top-Right":
                params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
                params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
                break;
            case "Center-Left":
                params.addRule(RelativeLayout.CENTER_VERTICAL);
                params.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
                break;
            case "Center":
                params.addRule(RelativeLayout.CENTER_IN_PARENT);
                break;
            case "Center-Right":
                params.addRule(RelativeLayout.CENTER_VERTICAL);
                params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
                break;
            case "Bottom-Left":
                params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
                params.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
                break;
            case "Bottom-Center":
                params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
                params.addRule(RelativeLayout.CENTER_HORIZONTAL);
                break;
            case "Bottom-Right":
                params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
                params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
                break;
        }

        tvPreview.setLayoutParams(params);
    }

    private void updateAllDisplays() {
        updateTextSizeDisplay();
        updateTextColorDisplay();
        updateFontDisplay();
        updateOpacityDisplay();
        updateStrokeDisplay();
        updateShadowDisplay();
    }

    private void updateTextSizeDisplay() {
        if (tvTextSize != null) {
            tvTextSize.setText("Size: " + textSize + "px");
        }
    }

    private void updateTextColorDisplay() {
        if (tvTextColor != null) {
            tvTextColor.setText("Color: " + getColorName(textColor));
        }
    }

    private void updateFontDisplay() {
        if (tvTextFont != null) {
            tvTextFont.setText("Font: " + fontFamily);
        }
    }

    private void updateOpacityDisplay() {
        if (tvTextOpacity != null) {
            tvTextOpacity.setText("Opacity: " + (int)(textOpacity * 100) + "%");
        }
    }

    private void updateStrokeDisplay() {
        if (tvTextStroke != null) {
            tvTextStroke.setText("Stroke: " + strokeWidth + "px");
        }
    }

    private void updateShadowDisplay() {
        if (tvTextShadow != null) {
            tvTextShadow.setText("Shadow: " + shadowRadius + "px");
        }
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

    private void debouncedRealTimePreview() {
        if (previewHandler != null && !isProcessing) {
            previewHandler.removeCallbacksAndMessages(null);
            previewHandler.postDelayed(() -> applyRealTimePreview(), 500);
        }
    }

    private void togglePreviewAnimation() {
        if (hasAnimation) {
            startTextAnimation();
        } else {
            stopTextAnimation();
        }
    }

    private void startTextAnimation() {
        if (textAnimator != null) {
            textAnimator.cancel();
        }

        textAnimator = ObjectAnimator.ofFloat(tvPreview, "alpha", 0.3f, 1.0f, 0.3f);
        textAnimator.setDuration(1500);
        textAnimator.setRepeatCount(ObjectAnimator.INFINITE);
        textAnimator.start();
    }

    private void stopTextAnimation() {
        if (textAnimator != null && textAnimator.isRunning()) {
            textAnimator.cancel();
            tvPreview.setAlpha(1.0f);
        }
    }

    private void resetAllText() {
        inputText = "";
        textSize = 32;
        textColor = Color.WHITE;
        backgroundColor = Color.TRANSPARENT;
        textPosition = "Center";
        fontFamily = "Default";
        textOpacity = 1.0f;
        strokeWidth = 0f;
        shadowRadius = 0f;
        textRotation = 0f;
        isBold = false;
        isItalic = false;
        isUnderline = false;
        hasShadow = false;
        hasStroke = false;
        hasAnimation = false;

        // Reset UI
        etTextInput.setText("");
        seekBarTextSize.setProgress(textSize);
        seekBarOpacity.setProgress(100);
        seekBarStroke.setProgress(0);
        seekBarShadow.setProgress(0);
        seekBarRotation.setProgress(180);
        
        switchBold.setChecked(false);
        switchItalic.setChecked(false);
        switchUnderline.setChecked(false);
        switchShadow.setChecked(false);
        switchStroke.setChecked(false);
        switchAnimation.setChecked(false);

        updateAllDisplays();
        updateTextPreview();
        showToast("Text settings reset");
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
        stopTextAnimation();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Clean up progress dialog
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        // Clean up preview file
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "Cleaned up preview file on destroy: " + previewPath);
            }
        }
        
        // Clean up handlers and animations
        if (previewHandler != null) {
            previewHandler.removeCallbacksAndMessages(null);
        }
        stopTextAnimation();
        
        // Shutdown executor
        executor.shutdownNow();
        
        Log.d(TAG, "TextActivity destroyed");
    }
}
