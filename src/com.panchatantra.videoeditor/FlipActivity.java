package com.panchatantra.videoeditor.fragments;


import com.arthenica.mobileffmpeg.FFmpeg;

import android.content.Intent;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import android.os.AsyncTask;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.io.File;

public class FlipActivity extends BaseEditActivity {
    private Button btnFlipHorizontal, btnFlipVertical, btnApply, btnReset;
    private TextView tvFlipStatus;
    private boolean horizontalFlip = false, verticalFlip = false;
    private boolean isProcessing = false;

    @Override
    protected int getLayoutResId() { 
        return R.layout.activity_flip; 
    }

    @Override
    protected void initSpecificViews() {
        btnFlipHorizontal = findViewById(R.id.btnFlipHorizontal);
        btnFlipVertical = findViewById(R.id.btnFlipVertical);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        tvFlipStatus = findViewById(R.id.tvFlipStatus);
        updateFlipStatus();
    }

    @Override
    protected void setupSpecificListeners() {
        btnFlipHorizontal.setOnClickListener(v -> { 
            if (!isProcessing) {
                horizontalFlip = !horizontalFlip; 
                updateFlipStatus(); 
                applyRealTimePreview(); 
            }
        });
        
        btnFlipVertical.setOnClickListener(v -> { 
            if (!isProcessing) {
                verticalFlip = !verticalFlip; 
                updateFlipStatus(); 
                applyRealTimePreview(); 
            }
        });
        
        btnApply.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });
        
        btnReset.setOnClickListener(v -> { 
            if (!isProcessing) {
                horizontalFlip = verticalFlip = false; 
                updateFlipStatus(); 
                applyRealTimePreview(); 
            }
        });
    }

    private void updateFlipStatus() {
        String status = "Flip: ";
        if (horizontalFlip) status += "Horizontal ";
        if (verticalFlip) status += "Vertical ";
        if (!horizontalFlip && !verticalFlip) status += "None";
        tvFlipStatus.setText(status);
    }

    @Override
    protected void applyRealTimePreview() {
        String status = horizontalFlip ? "Horizontal" : "";
        status += verticalFlip ? (status.isEmpty() ? "Vertical" : " + Vertical") : "";
        status = status.isEmpty() ? "None" : status;
        Toast.makeText(this, "Preview: Flip " + status, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            Toast.makeText(this, "Please wait, processing in progress...", Toast.LENGTH_SHORT).show();
            return;
        }

        // If no flip selected, return current video
        if (!horizontalFlip && !verticalFlip) {
            Log.d(TAG, "No flip changes selected, returning current video");
            returnResult(videoPath);
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);
        Toast.makeText(this, "Applying flip transformations...", Toast.LENGTH_SHORT).show();

        // Execute flip operation in background
        new FlipVideoTask().execute();
    }

    private void setButtonsEnabled(boolean enabled) {
        btnFlipHorizontal.setEnabled(enabled);
        btnFlipVertical.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnBack.setEnabled(enabled);
    }

    private class FlipVideoTask extends AsyncTask<Void, Void, String> {
        @Override
        protected String doInBackground(Void... voids) {
            try {
                // Generate output path
                String outputPath = generateOutputPath("flipped");
                
                // Ensure output directory exists
                File outputFile = new File(outputPath);
                if (!outputFile.getParentFile().exists()) {
                    outputFile.getParentFile().mkdirs();
                }

                // Build FFmpeg filter command
                StringBuilder filterCommand = new StringBuilder();
                if (horizontalFlip) {
                    filterCommand.append("hflip");
                }
                if (verticalFlip) {
                    if (filterCommand.length() > 0) {
                        filterCommand.append(",");
                    }
                    filterCommand.append("vflip");
                }

                // Prepare input path for FFmpeg
                String inputPath = videoPath;
                if (videoPath.startsWith("content://")) {
                    // Copy content URI to temp file first
                    inputPath = copyVideoToInternalStorage(videoPath);
                    if (inputPath == null) {
                        return null;
                    }
                }
                
                
                
                

                // Build complete FFmpeg command
                String ffmpegCommand = String.format(
                    "-i \"%s\" -vf \"%s\" -c:a copy \"%s\"",
                    inputPath, filterCommand.toString(), outputPath
                );
                
                
                
                int result = FFmpeg.execute(ffmpegCommand);
if (result == 0) {
    return outputPath;
} else {
    return null;
}






                Log.d(TAG, "FFmpeg command: " + ffmpegCommand);

                // In real implementation, execute FFmpeg here
                // For now, we'll simulate processing
                Thread.sleep(2000);

                // Create a dummy output file for simulation
                if (!outputFile.exists()) {
                    // Copy input to output as simulation
                    if (inputPath.equals(videoPath) && videoPath.startsWith("content://")) {
                        inputPath = copyVideoToInternalStorage(videoPath);
                    }
                    if (inputPath != null) {
                        copyFile(new File(inputPath), outputFile);
                    }
                }

                if (outputFile.exists() && outputFile.length() > 0) {
                    Log.d(TAG, "Flip processing completed: " + outputPath);
                    return outputPath;
                } else {
                    Log.e(TAG, "Output file was not created properly");
                    return null;
                }

            } catch (Exception e) {
                Log.e(TAG, "Error in flip processing: " + e.getMessage(), e);
                return null;
            }
        }

        @Override
        protected void onPostExecute(String result) {
            isProcessing = false;
            setButtonsEnabled(true);

            if (result != null) {
                Log.d(TAG, "Flip applied successfully, returning: " + result);
                Toast.makeText(FlipActivity.this, "Flip applied successfully!", Toast.LENGTH_SHORT).show();
                
                // Return the edited video path
                returnResult(result);
            } else {
                Log.e(TAG, "Flip processing failed");
                Toast.makeText(FlipActivity.this, "Failed to apply flip. Please try again.", Toast.LENGTH_LONG).show();
                
                // Return current video path on failure
                returnResult(videoPath);
            }
        }
    }

    // Helper method to copy files
    private void copyFile(File source, File dest) throws Exception {
        try (java.io.FileInputStream inStream = new java.io.FileInputStream(source);
             java.io.FileOutputStream outStream = new java.io.FileOutputStream(dest)) {
            
            java.nio.channels.FileChannel inChannel = inStream.getChannel();
            java.nio.channels.FileChannel outChannel = outStream.getChannel();
            inChannel.transferTo(0, inChannel.size(), outChannel);
        }
    }
}