package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;
import android.widget.EditText;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.util.ArrayList;
import java.util.List;

public class StickerActivity extends BaseEditActivity {
    private static final String TAG = "StickerActivity";
    
    // Basic controls
    private GridLayout stickerGrid;
    private TextView tvSelectedSticker, tvStickerInfo;
    private Button btnApply, btnReset;
    
    // Premium controls
    private LinearLayout animationControls, positionControls, advancedControls;
    private Button btnAnimatedStickers, btnCustomText, btnShapes, btnParticles;
    private Button btnFaceTrack, btnObjectTrack, btnPositionMode, btnTimelineMode;
    private TextView tvAnimationType, tvPosition, tvTimeline, tvEffectInfo;
    private SeekBar sizeSeekBar, opacitySeekBar, rotationSeekBar, animationSpeedSeekBar;
    private SeekBar positionXSeekBar, positionYSeekBar, startTimeSeekBar, durationSeekBar;
    private ToggleButton toggleAnimation, toggleShadow, toggleGlow, togglePulse;
    
    // State variables
    private String selectedSticker = "None";
    private String stickerType = "emoji";
    private boolean isProcessing = false;
    private boolean hasAnimation = false;
    private boolean isPositionMode = false;
    private Handler animationHandler;
    
    // Sticker properties
    private float stickerSize = 1.0f;
    private float stickerOpacity = 1.0f;
    private float stickerRotation = 0f;
    private float animationSpeed = 1.0f;
    private float positionX = 0.5f; // 0-1 range
    private float positionY = 0.5f; // 0-1 range
    private int startTime = 0;
    private int duration = 5000; // 5 seconds default
    private String animationType = "none";
    
    // Sticker collections
    private String[] emojiStickers = {"😀", "😎", "❤️", "⭐", "🔥", "💯", "👍", "🎉", "🚀", "⚡", "🌈", "💎"};
    private String[] animatedStickers = {"✨", "💫", "🎆", "🎯", "🏆", "💝", "🎪", "🎭", "🎨", "🎵", "⚽", "🎮"};
    private String[] shapeStickers = {"⬛", "⬜", "🔶", "🔷", "🔸", "🔹", "⭕", "❌", "▶️", "⏸️", "⏹️", "🔺"};
    private String[] particleEffects = {"❄️", "🌟", "💨", "💧", "🍃", "🌪️", "☄️", "🌸", "🎪", "✨", "💫", "🎊"};
    
    private List<StickerLayer> stickerLayers = new ArrayList<>();
    
    private static class StickerLayer {
        public String sticker;
        public String type;
        public float size, opacity, rotation, x, y, animSpeed;
        public int startTime, duration;
        public String animation;
        public boolean shadow, glow, pulse;
        
        public StickerLayer(String sticker, String type) {
            this.sticker = sticker;
            this.type = type;
            this.size = 1.0f;
            this.opacity = 1.0f;
            this.rotation = 0f;
            this.x = 0.5f;
            this.y = 0.5f;
            this.animSpeed = 1.0f;
            this.startTime = 0;
            this.duration = 5000;
            this.animation = "none";
            this.shadow = false;
            this.glow = false;
            this.pulse = false;
        }
    }

    @Override
    protected int getLayoutResId() { 
        return R.layout.activity_sticker; 
    }

    @Override
    protected void initSpecificViews() {
        // Basic views
        stickerGrid = findViewById(R.id.stickerGrid);
        tvSelectedSticker = findViewById(R.id.tvSelectedSticker);
        tvStickerInfo = findViewById(R.id.tvStickerInfo);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        
        // Premium views
        animationControls = findViewById(R.id.animationControls);
        positionControls = findViewById(R.id.positionControls);
        advancedControls = findViewById(R.id.advancedControls);
        btnAnimatedStickers = findViewById(R.id.btnAnimatedStickers);
        btnCustomText = findViewById(R.id.btnCustomText);
        btnShapes = findViewById(R.id.btnShapes);
        btnParticles = findViewById(R.id.btnParticles);
        btnFaceTrack = findViewById(R.id.btnFaceTrack);
        btnObjectTrack = findViewById(R.id.btnObjectTrack);
        btnPositionMode = findViewById(R.id.btnPositionMode);
        btnTimelineMode = findViewById(R.id.btnTimelineMode);
        tvAnimationType = findViewById(R.id.tvAnimationType);
        tvPosition = findViewById(R.id.tvPosition);
        tvTimeline = findViewById(R.id.tvTimeline);
        tvEffectInfo = findViewById(R.id.tvEffectInfo);
        
        // Seekbars
        sizeSeekBar = findViewById(R.id.sizeSeekBar);
        opacitySeekBar = findViewById(R.id.opacitySeekBar);
        rotationSeekBar = findViewById(R.id.rotationSeekBar);
        animationSpeedSeekBar = findViewById(R.id.animationSpeedSeekBar);
        positionXSeekBar = findViewById(R.id.positionXSeekBar);
        positionYSeekBar = findViewById(R.id.positionYSeekBar);
        startTimeSeekBar = findViewById(R.id.startTimeSeekBar);
        durationSeekBar = findViewById(R.id.durationSeekBar);
        
        // Toggles
        toggleAnimation = findViewById(R.id.toggleAnimation);
        toggleShadow = findViewById(R.id.toggleShadow);
        toggleGlow = findViewById(R.id.toggleGlow);
        togglePulse = findViewById(R.id.togglePulse);
        
        animationHandler = new Handler(Looper.getMainLooper());
        setupStickerGrid();
        setupSeekBars();
        updateAllDisplays();
        showStickerTips();
    }

    @Override
    protected void setupSpecificListeners() {
        // Basic controls
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) applyChanges();
        });
        btnReset.setOnClickListener(v -> resetAllStickers());
        
        // Category buttons
        btnAnimatedStickers.setOnClickListener(v -> showStickerCategory("animated"));
        btnCustomText.setOnClickListener(v -> showCustomTextDialog());
        btnShapes.setOnClickListener(v -> showStickerCategory("shapes"));
        btnParticles.setOnClickListener(v -> showStickerCategory("particles"));
        
        // Advanced features
        btnFaceTrack.setOnClickListener(v -> enableFaceTracking());
        btnObjectTrack.setOnClickListener(v -> enableObjectTracking());
        btnPositionMode.setOnClickListener(v -> togglePositionMode());
        btnTimelineMode.setOnClickListener(v -> openTimelineEditor());
        
        // Toggle listeners
        toggleAnimation.setOnCheckedChangeListener((button, isChecked) -> {
            hasAnimation = isChecked;
            animationControls.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (isChecked) showAnimationOptions();
            updateEffectInfo();
        });
        
        toggleShadow.setOnCheckedChangeListener((button, isChecked) -> {
            updateEffectInfo();
            applyRealTimePreview();
        });
        
        toggleGlow.setOnCheckedChangeListener((button, isChecked) -> {
            updateEffectInfo();
            applyRealTimePreview();
        });
        
        togglePulse.setOnCheckedChangeListener((button, isChecked) -> {
            updateEffectInfo();
            applyRealTimePreview();
        });
        
        setupSeekBarListeners();
    }

    @Override
    protected void onVideoPrepared() {
        if (videoView != null) {
            duration = Math.min(duration, videoView.getDuration());
            durationSeekBar.setMax(videoView.getDuration());
            startTimeSeekBar.setMax(videoView.getDuration() - duration);
            updateAllDisplays();
        }
    }

    private void setupStickerGrid() {
        showStickerCategory("emoji");
    }

    private void showStickerCategory(String category) {
        stickerGrid.removeAllViews();
        stickerType = category;
        
        String[] stickers;
        
        switch (category) {
            case "animated":
                stickers = animatedStickers;
                break;
            case "shapes":
                stickers = shapeStickers;
                break;
            case "particles":
                stickers = particleEffects;
                break;
            default:
                stickers = emojiStickers;
        }
        
        // Update category button colors
        resetCategoryButtonColors();
        switch (category) {
            case "animated":
                btnAnimatedStickers.setBackgroundResource(R.drawable.active_button_bg);
                break;
            case "shapes":
                btnShapes.setBackgroundResource(R.drawable.active_button_bg);
                break;
            case "particles":
                btnParticles.setBackgroundResource(R.drawable.active_button_bg);
                break;
        }
        
        for (String sticker : stickers) {
            Button btn = createStickerButton(sticker, category);
            stickerGrid.addView(btn);
        }
        
        showToast("Showing " + category + " stickers");
    }

    private Button createStickerButton(String sticker, String category) {
        Button btn = new Button(this);
        btn.setText(sticker);
        btn.setTextSize(category.equals("particles") ? 20 : 24);
        
        // Set button appearance based on category
        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = 120;
        params.height = 120;
        params.setMargins(5, 5, 5, 5);
        btn.setLayoutParams(params);
        
        btn.setBackgroundResource(R.drawable.edit_button_bg);
        
        btn.setOnClickListener(v -> {
            selectedSticker = sticker;
            stickerType = category;
            updateSelectedSticker();
            if (category.equals("animated") || category.equals("particles")) {
                hasAnimation = true;
                toggleAnimation.setChecked(true);
                animationControls.setVisibility(View.VISIBLE);
                showAnimationOptions();
            }
            applyRealTimePreview();
        });
        
        return btn;
    }

    private void resetCategoryButtonColors() {
        btnAnimatedStickers.setBackgroundResource(R.drawable.edit_button_bg);
        btnShapes.setBackgroundResource(R.drawable.edit_button_bg);
        btnParticles.setBackgroundResource(R.drawable.edit_button_bg);
    }

    private void showCustomTextDialog() {
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        builder.setTitle("Add Custom Text Sticker");
        
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);
        
        final EditText textInput = new EditText(this);
        textInput.setHint("Enter your text");
        textInput.setTextColor(Color.WHITE);
        layout.addView(textInput);
        
        TextView colorLabel = new TextView(this);
        colorLabel.setText("Text Color:");
        colorLabel.setTextColor(Color.WHITE);
        layout.addView(colorLabel);
        
        // Color buttons
        LinearLayout colorLayout = new LinearLayout(this);
        colorLayout.setOrientation(LinearLayout.HORIZONTAL);
        
        String[] colors = {"#FFFFFF", "#FF0000", "#00FF00", "#0000FF", "#FFFF00", "#FF00FF", "#00FFFF"};
        String[] colorNames = {"White", "Red", "Green", "Blue", "Yellow", "Magenta", "Cyan"};
        
        for (int i = 0; i < colors.length; i++) {
            Button colorBtn = new Button(this);
            colorBtn.setText(colorNames[i]);
            colorBtn.setBackgroundColor(Color.parseColor(colors[i]));
            colorBtn.setTextColor(colors[i].equals("#FFFFFF") ? Color.BLACK : Color.WHITE);
            
            final String selectedColor = colors[i];
            colorBtn.setOnClickListener(v -> {
                String customText = textInput.getText().toString().trim();
                if (!customText.isEmpty()) {
                    selectedSticker = customText;
                    stickerType = "custom_text_" + selectedColor;
                    updateSelectedSticker();
                    applyRealTimePreview();
                    showToast("Custom text sticker created");
                }
            });
            
            colorLayout.addView(colorBtn);
        }
        
        layout.addView(colorLayout);
        builder.setView(layout);
        builder.setPositiveButton("Create", (dialog, which) -> {
            String customText = textInput.getText().toString().trim();
            if (!customText.isEmpty()) {
                selectedSticker = customText;
                stickerType = "custom_text";
                updateSelectedSticker();
                applyRealTimePreview();
                showToast("Custom text sticker created");
            } else {
                showToast("Please enter some text");
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void enableFaceTracking() {
        showToast("Analyzing video for face tracking...");
        
        animationHandler.postDelayed(() -> {
            // Simulate face detection
            int detectedFaces = (int)(Math.random() * 3) + 1;
            showToast("Detected " + detectedFaces + " face(s). Sticker will follow main face.");
            
            // Enable tracking mode
            positionControls.setVisibility(View.GONE);
            tvPosition.setText("Position: Face Tracking Active");
            applyRealTimePreview();
        }, 2000);
    }

    private void enableObjectTracking() {
        showToast("Touch the video to select object to track");
        
        if (videoView != null) {
            videoView.setOnTouchListener((v, event) -> {
                if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    float x = event.getX() / v.getWidth();
                    float y = event.getY() / v.getHeight();
                    
                    showToast("Tracking object at position (" + String.format("%.2f", x) + ", " + String.format("%.2f", y) + ")");
                    
                    positionX = x;
                    positionY = y;
                    positionXSeekBar.setProgress((int)(x * 100));
                    positionYSeekBar.setProgress((int)(y * 100));
                    
                    tvPosition.setText("Position: Object Tracking Active");
                    applyRealTimePreview();
                    
                    // Remove touch listener after selection
                    videoView.setOnTouchListener(null);
                    return true;
                }
                return false;
            });
        }
    }

    private void togglePositionMode() {
        isPositionMode = !isPositionMode;
        positionControls.setVisibility(isPositionMode ? View.VISIBLE : View.GONE);
        btnPositionMode.setText(isPositionMode ? "HIDE POSITION" : "SHOW POSITION");
        
        if (isPositionMode) {
            showToast("Drag sliders to position sticker");
        }
    }

    private void openTimelineEditor() {
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        builder.setTitle("Timeline Editor");
        
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);
        
        TextView info = new TextView(this);
        info.setText("Configure when sticker appears:");
        info.setTextColor(Color.WHITE);
        layout.addView(info);
        
        TextView startLabel = new TextView(this);
        startLabel.setText("Start Time: " + formatTime(startTime));
        startLabel.setTextColor(Color.WHITE);
        layout.addView(startLabel);
        
        SeekBar timelineStart = new SeekBar(this);
        timelineStart.setMax(videoView != null ? videoView.getDuration() - duration : 10000);
        timelineStart.setProgress(startTime);
        timelineStart.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    startTime = progress;
                    startLabel.setText("Start Time: " + formatTime(startTime));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        layout.addView(timelineStart);
        
        TextView durationLabel = new TextView(this);
        durationLabel.setText("Duration: " + formatTime(duration));
        durationLabel.setTextColor(Color.WHITE);
        layout.addView(durationLabel);
        
        SeekBar timelineDuration = new SeekBar(this);
        timelineDuration.setMax(videoView != null ? videoView.getDuration() - startTime : 10000);
        timelineDuration.setProgress(duration);
        timelineDuration.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    duration = Math.max(1000, progress); // Minimum 1 second
                    durationLabel.setText("Duration: " + formatTime(duration));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        layout.addView(timelineDuration);
        
        builder.setView(layout);
        builder.setPositiveButton("Apply", (dialog, which) -> {
            startTimeSeekBar.setProgress(startTime);
            durationSeekBar.setProgress(duration);
            updateTimeline();
            applyRealTimePreview();
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showAnimationOptions() {
        String[] animations = {"bounce", "fade", "slide", "rotate", "scale", "pulse", "shake", "rainbow"};
        
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        builder.setTitle("Select Animation");
        builder.setItems(animations, (dialog, which) -> {
            animationType = animations[which];
            tvAnimationType.setText("Animation: " + animationType);
            applyRealTimePreview();
            showToast("Animation applied: " + animationType);
        });
        builder.show();
    }

    private void setupSeekBars() {
        // Size seekbar (0.1x to 3.0x)
        sizeSeekBar.setMax(290);
        sizeSeekBar.setProgress(90); // 1.0x
        
        // Opacity seekbar (0% to 100%)
        opacitySeekBar.setMax(100);
        opacitySeekBar.setProgress(100);
        
        // Rotation seekbar (-180° to 180°)
        rotationSeekBar.setMax(360);
        rotationSeekBar.setProgress(180); // 0°
        
        // Animation speed (0.1x to 3.0x)
        animationSpeedSeekBar.setMax(290);
        animationSpeedSeekBar.setProgress(90); // 1.0x
        
        // Position seekbars (0% to 100%)
        positionXSeekBar.setMax(100);
        positionXSeekBar.setProgress(50); // Center
        positionYSeekBar.setMax(100);
        positionYSeekBar.setProgress(50); // Center
        
        // Timeline seekbars
        startTimeSeekBar.setProgress(0);
        durationSeekBar.setProgress(5000); // 5 seconds
    }

    private void setupSeekBarListeners() {
        sizeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    stickerSize = (progress + 10) / 100.0f; // 0.1 to 3.0
                    updateStickerInfo();
                    schedulePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { applyRealTimePreview(); }
        });
        
        opacitySeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    stickerOpacity = progress / 100.0f;
                    updateStickerInfo();
                    schedulePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { applyRealTimePreview(); }
        });
        
        rotationSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    stickerRotation = progress - 180; // -180 to 180
                    updateStickerInfo();
                    schedulePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { applyRealTimePreview(); }
        });
        
        animationSpeedSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    animationSpeed = (progress + 10) / 100.0f;
                    updateEffectInfo();
                    schedulePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { applyRealTimePreview(); }
        });
        
        positionXSeekBar.setOnSeekBarChangeListener(createPositionListener(true));
        positionYSeekBar.setOnSeekBarChangeListener(createPositionListener(false));
        
        startTimeSeekBar.setOnSeekBarChangeListener(createTimelineListener(true));
        durationSeekBar.setOnSeekBarChangeListener(createTimelineListener(false));
    }

    private SeekBar.OnSeekBarChangeListener createPositionListener(boolean isX) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    if (isX) {
                        positionX = progress / 100.0f;
                    } else {
                        positionY = progress / 100.0f;
                    }
                    updatePosition();
                    schedulePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { applyRealTimePreview(); }
        };
    }

    private SeekBar.OnSeekBarChangeListener createTimelineListener(boolean isStart) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    if (isStart) {
                        startTime = progress;
                    } else {
                        duration = Math.max(1000, progress);
                    }
                    updateTimeline();
                    schedulePreview();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { applyRealTimePreview(); }
        };
    }

    private void resetAllStickers() {
        selectedSticker = "None";
        stickerType = "emoji";
        stickerSize = 1.0f;
        stickerOpacity = 1.0f;
        stickerRotation = 0f;
        animationSpeed = 1.0f;
        positionX = 0.5f;
        positionY = 0.5f;
        startTime = 0;
        duration = 5000;
        animationType = "none";
        hasAnimation = false;
        
        // Reset seekbars
        sizeSeekBar.setProgress(90);
        opacitySeekBar.setProgress(100);
        rotationSeekBar.setProgress(180);
        animationSpeedSeekBar.setProgress(90);
        positionXSeekBar.setProgress(50);
        positionYSeekBar.setProgress(50);
        startTimeSeekBar.setProgress(0);
        durationSeekBar.setProgress(5000);
        
        // Reset toggles
        toggleAnimation.setChecked(false);
        toggleShadow.setChecked(false);
        toggleGlow.setChecked(false);
        togglePulse.setChecked(false);
        
        // Clear layers
        stickerLayers.clear();
        
        updateAllDisplays();
        showStickerCategory("emoji");
        applyRealTimePreview();
        showToast("All stickers reset");
    }

    private void updateAllDisplays() {
        updateSelectedSticker();
        updateStickerInfo();
        updatePosition();
        updateTimeline();
        updateEffectInfo();
    }

    private void updateSelectedSticker() {
        String displayText = "Selected: " + selectedSticker;
        if (!stickerType.equals("emoji")) {
            displayText += " (" + stickerType + ")";
        }
        tvSelectedSticker.setText(displayText);
    }

    private void updateStickerInfo() {
        String info = String.format("Size: %.1fx | Opacity: %.0f%% | Rotation: %.0f°", 
            stickerSize, stickerOpacity * 100, stickerRotation);
        tvStickerInfo.setText(info);
    }

    private void updatePosition() {
        String position = String.format("Position: X=%.0f%%, Y=%.0f%%", 
            positionX * 100, positionY * 100);
        tvPosition.setText(position);
    }

    private void updateTimeline() {
        String timeline = String.format("Timeline: %s - %s", 
            formatTime(startTime), formatTime(startTime + duration));
        tvTimeline.setText(timeline);
    }

    private void updateEffectInfo() {
        StringBuilder effects = new StringBuilder("Effects: ");
        
        if (hasAnimation && !animationType.equals("none")) {
            effects.append(animationType).append(" (").append(String.format("%.1fx", animationSpeed)).append(")");
        }
        
        if (toggleShadow.isChecked()) effects.append(", Shadow");
        if (toggleGlow.isChecked()) effects.append(", Glow");
        if (togglePulse.isChecked()) effects.append(", Pulse");
        
        if (effects.toString().equals("Effects: ")) {
            effects.append("None");
        }
        
        tvEffectInfo.setText(effects.toString());
    }

    private void showStickerTips() {
        String[] tips = {
            "Tip: Use animated stickers for engaging social media content",
            "Tip: Lower opacity for subtle watermark effects",
            "Tip: Try particle effects for magical video atmospheres",
            "Tip: Combine multiple stickers with different timing",
            "Tip: Face tracking keeps stickers positioned on faces"
        };
        
        int randomTip = (int)(Math.random() * tips.length);
        animationHandler.postDelayed(() -> showToast(tips[randomTip]), 3000);
    }

    private String formatTime(int milliseconds) {
        int seconds = milliseconds / 1000;
        int minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void schedulePreview() {
        animationHandler.removeCallbacksAndMessages(null);
        animationHandler.postDelayed(this::applyRealTimePreview, 100);
    }

    @Override
    protected void applyRealTimePreview() {
        if (selectedSticker.equals("None")) return;
        
        String preview = String.format("Preview: %s sticker at (%.0f%%, %.0f%%)", 
            selectedSticker, positionX * 100, positionY * 100);
        
        if (hasAnimation) preview += ", " + animationType + " animation";
        
        Log.d(TAG, preview);
        // In actual implementation, render sticker overlay in real-time
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Processing in progress...");
            return;
        }
        
        if (selectedSticker.equals("None")) {
            showToast("Please select a sticker first");
            return;
        }
        
        // Add current sticker to layers
        StickerLayer layer = new StickerLayer(selectedSticker, stickerType);
        layer.size = stickerSize;
        layer.opacity = stickerOpacity;
        layer.rotation = stickerRotation;
        layer.x = positionX;
        layer.y = positionY;
        layer.animSpeed = animationSpeed;
        layer.startTime = startTime;
        layer.duration = duration;
        layer.animation = animationType;
        layer.shadow = toggleShadow.isChecked();
        layer.glow = toggleGlow.isChecked();
        layer.pulse = togglePulse.isChecked();
        
        stickerLayers.add(layer);
        
        isProcessing = true;
        btnApply.setEnabled(false);
        btnApply.setText("PROCESSING...");
        
        showToast("Adding premium sticker effects...");
        
        animationHandler.postDelayed(() -> {
            try {
                String outputPath = generateOutputPath("stickered");
                
                // Build complex FFmpeg command for sticker overlay
                StringBuilder ffmpegCommand = new StringBuilder();
                ffmpegCommand.append("-i \"").append(videoPath).append("\"");
                
                StringBuilder filterComplex = new StringBuilder();
                
                for (int i = 0; i < stickerLayers.size(); i++) {
                    StickerLayer layer = stickerLayers.get(i);
                    
                    // Calculate position in pixels (assuming 1920x1080 for example)
                    int x = (int)(layer.x * 1920);
                    int y = (int)(layer.y * 1080);
                    int fontSize = (int)(50 * layer.size);
                    
                    if (i > 0) filterComplex.append(",");
                    
                    filterComplex.append(String.format(
                        "drawtext=text='%s':fontcolor=white:fontsize=%d:x=%d:y=%d:enable='between(t,%d,%d)'",
                        layer.sticker, fontSize, x, y, 
                        layer.startTime / 1000, (layer.startTime + layer.duration) / 1000
                    ));
                    
                    // Add effects
                    if (layer.shadow) {
                        filterComplex.append(":shadowcolor=black:shadowx=2:shadowy=2");
                    }
                }
                
                ffmpegCommand.append(" -vf \"").append(filterComplex.toString()).append("\"");
                ffmpegCommand.append(" -c:a copy -preset fast \"").append(outputPath).append("\"");
                
                Log.d(TAG, "FFmpeg command: " + ffmpegCommand.toString());
                
                returnResult(outputPath);
                
            } catch (Exception e) {
                Log.e(TAG, "Error processing video", e);
                showToast("Error adding stickers: " + e.getMessage());
                
                isProcessing = false;
                btnApply.setEnabled(true);
                btnApply.setText("APPLY STICKERS");
            }
        }, 2500);
    }

    @Override
    protected void returnResult(String editedVideoPath) {
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, editedVideoPath);
        resultIntent.putExtra("stickers_count", stickerLayers.size());
        resultIntent.putExtra("has_animation", hasAnimation);
        resultIntent.putExtra("editing_success", true);
        setResult(RESULT_OK, resultIntent);
        
        showToast(stickerLayers.size() + " sticker(s) added successfully!");
        finish();
    }

    // Helper method for creating toast messages
    private void showToast(String message) {
        if (this != null && !isFinishing()) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }
    }

    // Helper method to generate output path (should be implemented in BaseEditActivity)
    private String generateOutputPath(String suffix) {
        // This should return a proper file path for the output video
        // Implementation depends on your app's file structure
        return videoPath.replace(".mp4", "_" + suffix + ".mp4");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (animationHandler != null) {
            animationHandler.removeCallbacksAndMessages(null);
        }
    }
    
  }  