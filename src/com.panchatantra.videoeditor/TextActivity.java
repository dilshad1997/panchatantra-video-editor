package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TextActivity extends BaseEditActivity {

    private static final String TAG = "TextActivity";

    // UI Components
    private EditText etTextInput;
    private TextView tvTextPreview;
    private SeekBar seekTextSize, seekTextOpacity, seekBgOpacity;
    private Button btnApply, btnReset;
    private LinearLayout textColorPalette, bgColorPalette, fontStyleContainer;
    private HorizontalScrollView fontScrollView, emojiScrollView;
    private RelativeLayout previewContainer;

    // Text Properties
    private String textContent = "";
    private int textSize = 40;
    private int textColor = Color.WHITE;
    private int bgColor = Color.TRANSPARENT;
    private float textOpacity = 1.0f;
    private float bgOpacity = 0.5f;
    private String selectedFont = "default";
    private float textX = 0.5f; // Center (0 to 1)
    private float textY = 0.5f; // Center (0 to 1)
    
    // Touch handling for dragging text
    private float lastTouchX, lastTouchY;
    private boolean isDragging = false;

    // Processing
    private boolean isProcessing = false;
    private ProgressDialog progressDialog;
    private String previewPath; // For preview file cleanup
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // Color Palettes
    private final int[] TEXT_COLORS = {
        Color.WHITE, Color.BLACK, 
        Color.parseColor("#FF5733"), // Red-Orange
        Color.parseColor("#FFC300"), // Yellow
        Color.parseColor("#00D9FF"), // Cyan
        Color.parseColor("#FF00FF"), // Magenta
        Color.parseColor("#00FF00"), // Lime
        Color.parseColor("#FF1493"), // Deep Pink
        Color.parseColor("#9B59B6"), // Purple
        Color.parseColor("#3498DB"), // Blue
        Color.parseColor("#E74C3C"), // Red
        Color.parseColor("#F39C12")  // Orange
    };

    private final int[] BG_COLORS = {
        Color.TRANSPARENT,
        Color.parseColor("#80000000"), // Semi-transparent Black
        Color.parseColor("#80FFFFFF"), // Semi-transparent White
        Color.parseColor("#80FF0000"), // Semi-transparent Red
        Color.parseColor("#800000FF"), // Semi-transparent Blue
        Color.parseColor("#8000FF00"), // Semi-transparent Green
        Color.parseColor("#80FFFF00"), // Semi-transparent Yellow
        Color.parseColor("#80FF00FF"), // Semi-transparent Magenta
        Color.parseColor("#8000FFFF")  // Semi-transparent Cyan
    };

    private final String[] FONT_STYLES = {
        "default", "serif", "sans-serif", "monospace", 
        "casual", "cursive", "bold", "italic"
    };

    private final String[] EMOJIS = {
        "😀", "😂", "❤️", "🔥", "✨", "⭐", "🎉", "🎊",
        "💯", "👍", "👏", "🙌", "💪", "🎯", "✅", "🚀"
    };

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_text;
    }

    @Override
    protected void initSpecificViews() {
        Log.d(TAG, "Initializing Fresh TextActivity with video: " + videoPath);
        
        // Initialize views
        etTextInput = findViewById(R.id.etTextInput);
        tvTextPreview = findViewById(R.id.tvTextPreview);
        seekTextSize = findViewById(R.id.seekTextSize);
        seekTextOpacity = findViewById(R.id.seekTextOpacity);
        seekBgOpacity = findViewById(R.id.seekBgOpacity);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        textColorPalette = findViewById(R.id.textColorPalette);
        bgColorPalette = findViewById(R.id.bgColorPalette);
        fontStyleContainer = findViewById(R.id.fontStyleContainer);
        fontScrollView = findViewById(R.id.fontScrollView);
        emojiScrollView = findViewById(R.id.emojiScrollView);
        previewContainer = findViewById(R.id.previewContainer);

        // Setup seekbars
        seekTextSize.setMax(100);
        seekTextSize.setProgress(40);
        seekTextOpacity.setMax(100);
        seekTextOpacity.setProgress(100);
        seekBgOpacity.setMax(100);
        seekBgOpacity.setProgress(50);

        // Build UI
        buildColorPalette();
        buildFontStyles();
        buildEmojiPalette();
        setupTextPreview();
    }

    @Override
    protected void setupSpecificListeners() {
        // Text input listener
        etTextInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!isProcessing) {
                    textContent = s.toString();
                    updatePreview();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Text size seekbar
        seekTextSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    textSize = Math.max(20, progress);
                    updatePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Text opacity seekbar
        seekTextOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    textOpacity = progress / 100.0f;
                    updatePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Background opacity seekbar
        seekBgOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isProcessing) {
                    bgOpacity = progress / 100.0f;
                    updatePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Apply button
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyTextToVideo();
            }
        });

        // Reset button
        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetToDefaults();
            }
        });

        // Touch listener for dragging text
        tvTextPreview.setOnTouchListener((v, event) -> {
            if (isProcessing) return false;
            
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    isDragging = true;
                    lastTouchX = event.getRawX();
                    lastTouchY = event.getRawY();
                    return true;
                    
                case MotionEvent.ACTION_MOVE:
                    if (isDragging) {
                        float deltaX = event.getRawX() - lastTouchX;
                        float deltaY = event.getRawY() - lastTouchY;
                        
                        v.setX(v.getX() + deltaX);
                        v.setY(v.getY() + deltaY);
                        
                        lastTouchX = event.getRawX();
                        lastTouchY = event.getRawY();
                        
                        // Calculate relative position (0 to 1)
                        textX = v.getX() / previewContainer.getWidth();
                        textY = v.getY() / previewContainer.getHeight();
                        
                        return true;
                    }
                    break;
                    
                case MotionEvent.ACTION_UP:
                    isDragging = false;
                    showToast("Text position updated");
                    return true;
            }
            return false;
        });
    }

    private void buildColorPalette() {
        // Text colors
        textColorPalette.removeAllViews();
        for (int color : TEXT_COLORS) {
            View colorBtn = createColorButton(color, true);
            textColorPalette.addView(colorBtn);
        }

        // Background colors
        bgColorPalette.removeAllViews();
        for (int color : BG_COLORS) {
            View colorBtn = createColorButton(color, false);
            bgColorPalette.addView(colorBtn);
        }
    }

    private View createColorButton(int color, boolean isTextColor) {
        View btn = new View(this);
        int size = 70;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
        params.setMargins(8, 8, 8, 8);
        btn.setLayoutParams(params);
        btn.setBackgroundColor(color);
        
        // Add border for transparent color
        if (color == Color.TRANSPARENT) {
            btn.setBackgroundResource(R.drawable.transparent_bg);
        }
        
        btn.setOnClickListener(v -> {
            if (!isProcessing) {
                if (isTextColor) {
                    textColor = color;
                } else {
                    bgColor = color;
                }
                updatePreview();
                
                // Visual feedback
                v.animate().scaleX(1.2f).scaleY(1.2f).setDuration(100)
                    .withEndAction(() -> v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100).start())
                    .start();
            }
        });
        
        return btn;
    }

    private void buildFontStyles() {
        fontStyleContainer.removeAllViews();
        for (String font : FONT_STYLES) {
            Button fontBtn = new Button(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            );
            params.setMargins(8, 8, 8, 8);
            fontBtn.setLayoutParams(params);
            fontBtn.setText(font.toUpperCase());
            fontBtn.setTextColor(Color.WHITE);
            fontBtn.setBackgroundResource(R.drawable.font_button_bg);
            fontBtn.setPadding(24, 12, 24, 12);
            
            fontBtn.setOnClickListener(v -> {
                if (!isProcessing) {
                    selectedFont = font;
                    updatePreview();
                    showToast("Font: " + font);
                }
            });
            
            fontStyleContainer.addView(fontBtn);
        }
    }

    private void buildEmojiPalette() {
        LinearLayout emojiContainer = findViewById(R.id.emojiContainer);
        if (emojiContainer == null) return;
        
        emojiContainer.removeAllViews();
        for (String emoji : EMOJIS) {
            Button emojiBtn = new Button(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(80, 80);
            params.setMargins(5, 5, 5, 5);
            emojiBtn.setLayoutParams(params);
            emojiBtn.setText(emoji);
            emojiBtn.setTextSize(24);
            emojiBtn.setBackgroundResource(R.drawable.emoji_button_bg);
            
            emojiBtn.setOnClickListener(v -> {
                if (!isProcessing) {
                    int cursorPos = etTextInput.getSelectionStart();
                    String currentText = etTextInput.getText().toString();
                    String newText = currentText.substring(0, cursorPos) + emoji + 
                                   currentText.substring(cursorPos);
                    etTextInput.setText(newText);
                    etTextInput.setSelection(cursorPos + emoji.length());
                }
            });
            
            emojiContainer.addView(emojiBtn);
        }
    }

    private void setupTextPreview() {
        tvTextPreview.setText("Sample Text");
        tvTextPreview.setTextSize(textSize);
        tvTextPreview.setTextColor(applyOpacity(textColor, textOpacity));
        
        // Center the text initially
        RelativeLayout.LayoutParams params = 
            (RelativeLayout.LayoutParams) tvTextPreview.getLayoutParams();
        params.addRule(RelativeLayout.CENTER_IN_PARENT);
        tvTextPreview.setLayoutParams(params);
    }

    private void updatePreview() {
        if (tvTextPreview == null) return;
        
        String displayText = textContent.isEmpty() ? "Sample Text" : textContent;
        tvTextPreview.setText(displayText);
        tvTextPreview.setTextSize(textSize);
        tvTextPreview.setTextColor(applyOpacity(textColor, textOpacity));
        tvTextPreview.setBackgroundColor(applyOpacity(bgColor, bgOpacity));
        tvTextPreview.setPadding(16, 8, 16, 8);
        
        // Apply font style
        Typeface typeface = getTypefaceForFont(selectedFont);
        tvTextPreview.setTypeface(typeface);
    }

    private Typeface getTypefaceForFont(String font) {
        switch (font) {
            case "serif": return Typeface.SERIF;
            case "sans-serif": return Typeface.SANS_SERIF;
            case "monospace": return Typeface.MONOSPACE;
            case "bold": return Typeface.DEFAULT_BOLD;
            case "italic": return Typeface.create(Typeface.DEFAULT, Typeface.ITALIC);
            case "cursive": return Typeface.create("cursive", Typeface.NORMAL);
            case "casual": return Typeface.create("casual", Typeface.NORMAL);
            default: return Typeface.DEFAULT;
        }
    }

    private int applyOpacity(int color, float opacity) {
        int alpha = (int) (255 * opacity);
        int red = Color.red(color);
        int green = Color.green(color);
        int blue = Color.blue(color);
        return Color.argb(alpha, red, green, blue);
    }

    private void applyTextToVideo() {
        if (textContent.isEmpty()) {
            showToast("Please enter text first!");
            return;
        }

        Log.d(TAG, "🎬 Starting text overlay processing...");
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Adding text to video... ⚡\nPlease wait...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            String tempInputPath = null;
            String finalOutputPath = null;
            String errorDetails = "";
            
            try {
                // Generate output path
                finalOutputPath = generateOutputPath("text_video");
                errorDetails += "Output: " + finalOutputPath + "\n";
                
                // Handle content URI
                tempInputPath = videoPath;
                if (videoPath.startsWith("content://")) {
                    tempInputPath = copyVideoToInternalStorage(videoPath);
                    if (tempInputPath == null) {
                        throw new Exception("Failed to copy video to storage");
                    }
                }
                errorDetails += "Input: " + tempInputPath + "\n";

                final String finalTempInputPath = tempInputPath;
                final String outputPath = finalOutputPath;
                
                // Build FFmpeg command
                String command = buildFFmpegCommand(finalTempInputPath, outputPath);
                errorDetails += "\nCommand: " + command + "\n\n";
                
                // Execute FFmpeg
                uiHandler.post(() -> progressDialog.setMessage("Processing...\nApplying text overlay..."));
                
                com.arthenica.ffmpegkit.FFmpegSession session = FFmpegKit.execute(command);
                com.arthenica.ffmpegkit.ReturnCode returnCode = session.getReturnCode();
                
                // Get output
                String ffmpegOutput = session.getOutput();
                errorDetails += "FFmpeg Output:\n" + (ffmpegOutput != null ? ffmpegOutput : "No output");
                
                // Check result
                final File outputFile = new File(outputPath);
                final boolean isSuccess = ReturnCode.isSuccess(returnCode);
                final String finalErrorDetails = errorDetails;
                
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    
                    if (isSuccess && outputFile.exists() && outputFile.length() > 0) {
                        showToast("Text added successfully! 🎉");
                        returnResult(outputPath);
                    } else {
                        // Show detailed error dialog
                        String errorMsg = "Processing failed!\n\n";
                        errorMsg += "Return Code: " + (isSuccess ? "Success" : "Failed") + "\n";
                        errorMsg += "File Exists: " + outputFile.exists() + "\n";
                        errorMsg += "File Size: " + (outputFile.exists() ? outputFile.length() : 0) + " bytes\n\n";
                        
                        if (!isSuccess) {
                            errorMsg += "FFmpeg Error:\n" + session.getFailStackTrace();
                        }
                        
                        showErrorDialog("Processing Failed", errorMsg + "\n\n" + finalErrorDetails);
                        returnResult(videoPath);
                    }
                    
                    // Cleanup
                    if (finalTempInputPath != null && !finalTempInputPath.equals(videoPath)) {
                        new File(finalTempInputPath).delete();
                    }
                    if (previewPath != null) {
                        new File(previewPath).delete();
                    }
                });
                
            } catch (Exception e) {
                final String error = e.getMessage();
                final String details = errorDetails;
                final String finalTempInputPath2 = tempInputPath;
                final String finalOutputPath2 = finalOutputPath;
                
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    
                    showErrorDialog("Error", "Exception: " + error + "\n\n" + details);
                    
                    if (finalTempInputPath2 != null && !finalTempInputPath2.equals(videoPath)) {
                        new File(finalTempInputPath2).delete();
                    }
                    if (finalOutputPath2 != null) {
                        new File(finalOutputPath2).delete();
                    }
                    
                    returnResult(videoPath);
                });
            }
        });
    }
    // Show error dialog with details - stays on screen, copy/share supported
private void showErrorDialog(String title, String message) {
    runOnUiThread(() -> {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("❌ " + title);
        builder.setCancelable(false); // Dialog खुद से बंद नहीं होगा

        // Create TextView for displaying message
        TextView textView = new TextView(this);
        textView.setText(message);
        textView.setPadding(50, 40, 50, 40);
        textView.setTextSize(16);
        textView.setTextColor(android.graphics.Color.WHITE);
        textView.setBackgroundColor(android.graphics.Color.BLACK);
        textView.setTextIsSelectable(true);
        textView.setLineSpacing(8, 1.0f);

        // Add TextView in ScrollView for long logs
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(textView);
        scrollView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        builder.setView(scrollView);

        // Close Button
        builder.setPositiveButton("CLOSE", (dialog, which) -> dialog.dismiss());

        // Copy Button
        builder.setNegativeButton("COPY ERROR", (dialog, which) -> {
            try {
                android.content.ClipboardManager clipboard =
                        (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText("FFmpeg Log", message);
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, "Copied to clipboard!", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Copy failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        // Share Button
        builder.setNeutralButton("SHARE", (dialog, which) -> {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, message);
            startActivity(Intent.createChooser(shareIntent, "Share FFmpeg Log via"));
        });

        // Create and show dialog
        android.app.AlertDialog dialog = builder.create();
        dialog.show();

        // Make buttons readable
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setTextSize(16);
        dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).setTextSize(16);
        dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setTextSize(16);
    });
}

}
            
            // Create scrollable text view with LARGE TEXT
            android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
            TextView textView = new TextView(this);
            textView.setText(message);
            textView.setPadding(50, 40, 50, 40);
            textView.setTextSize(16); // Larger text - 16sp
            textView.setTextColor(android.graphics.Color.BLACK);
            textView.setTextIsSelectable(true);
            textView.setLineSpacing(8, 1.0f); // More line spacing
            scrollView.addView(textView);
            
            // Set fixed height
            scrollView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 
                800 // Fixed height in pixels
            ));
            
            builder.setView(scrollView);
            
            // Big buttons
            builder.setPositiveButton("CLOSE", (dialog, which) -> {
                dialog.dismiss();
            });
            
            builder.setNegativeButton("COPY ERROR", (dialog, which) -> {
                android.content.ClipboardManager clipboard = 
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText("FFmpeg Error", message);
                clipboard.setPrimaryClip(clip);
                showToast("✅ Error copied to clipboard!");
                dialog.dismiss();
            });
            
            builder.setNeutralButton("SHARE", (dialog, which) -> {
                android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, message);
                shareIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, "TextActivity Error Log");
                startActivity(android.content.Intent.createChooser(shareIntent, "Share Error via"));
            });
            
            android.app.AlertDialog dialog = builder.create();
            dialog.show();
            
            // Make buttons bigger
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setTextSize(16);
            dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).setTextSize(16);
            dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setTextSize(16);
        });
    }

    private String buildFFmpegCommand(String input, String output) {
        // Escape text for FFmpeg (very important!)
        String escapedText = textContent
            .replace("\\", "\\\\")
            .replace("'", "'\\''")
            .replace(":", "\\:")
            .replace("%", "\\%");
        
        // Calculate position in pixels (relative to video dimensions)
        String xPos = String.format(Locale.US, "(w*%.2f)-(text_w/2)", textX);
        String yPos = String.format(Locale.US, "(h*%.2f)-(text_h/2)", textY);
        
        // Text color in hex (without alpha)
        String hexColor = String.format("%02X%02X%02X",
            Color.red(textColor),
            Color.green(textColor),
            Color.blue(textColor)
        );
        
        // Background color with alpha
        String bgHex = "0x00000000"; // transparent default
        if (bgColor != Color.TRANSPARENT) {
            bgHex = String.format("0x%02X%02X%02X%02X",
                (int)(bgOpacity * 255),
                Color.red(bgColor),
                Color.green(bgColor),
                Color.blue(bgColor)
            );
        }
        
        // Font file path - Android system fonts
        String fontFile = "/system/fonts/Roboto-Regular.ttf";
        if (selectedFont.equals("bold")) {
            fontFile = "/system/fonts/Roboto-Bold.ttf";
        } else if (selectedFont.equals("italic")) {
            fontFile = "/system/fonts/Roboto-Italic.ttf";
        } else if (selectedFont.equals("serif")) {
            fontFile = "/system/fonts/NotoSerif-Regular.ttf";
        } else if (selectedFont.equals("monospace")) {
            fontFile = "/system/fonts/DroidSansMono.ttf";
        }
        
        // Build drawtext filter
        StringBuilder filter = new StringBuilder();
        filter.append("drawtext=");
        filter.append("fontfile=").append(fontFile).append(":");
        filter.append("text='").append(escapedText).append("':");
        filter.append("fontcolor=0x").append(hexColor).append("@").append(String.format(Locale.US, "%.2f", textOpacity)).append(":");
        filter.append("fontsize=").append(textSize).append(":");
        filter.append("x=").append(xPos).append(":");
        filter.append("y=").append(yPos);
        
        // Add box (background) if not transparent
        if (bgColor != Color.TRANSPARENT) {
            filter.append(":box=1");
            filter.append(":boxcolor=").append(bgHex);
            filter.append(":boxborderw=10");
        }
        
        Log.d(TAG, "📝 Filter: " + filter.toString());
        
        // Final FFmpeg command with proper escaping
        // Using -y to overwrite, -codec:a copy to keep audio, proper video encoding
        return String.format(Locale.US, 
            "-i \"%s\" -vf \"%s\" -c:v libx264 -preset ultrafast -c:a copy -y \"%s\"",
            input, filter.toString(), output);
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
        etTextInput.setEnabled(enabled);
        seekTextSize.setEnabled(enabled);
        seekTextOpacity.setEnabled(enabled);
        seekBgOpacity.setEnabled(enabled);
    }

    private void resetToDefaults() {
        textContent = "";
        textSize = 40;
        textColor = Color.WHITE;
        bgColor = Color.TRANSPARENT;
        textOpacity = 1.0f;
        bgOpacity = 0.5f;
        selectedFont = "default";
        textX = 0.5f;
        textY = 0.5f;
        
        etTextInput.setText("");
        seekTextSize.setProgress(40);
        seekTextOpacity.setProgress(100);
        seekBgOpacity.setProgress(50);
        
        setupTextPreview();
        updatePreview();
        
        showToast("Reset to defaults");
    }

    @Override
    protected void applyRealTimePreview() {
        // Optional: Can implement preview generation here
        showToast("Use Apply button to add text");
    }

    @Override
    protected void applyChanges() {
        applyTextToVideo();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        
        executor.shutdownNow();
        
        Log.d(TAG, "TextActivity destroyed");
    }
}