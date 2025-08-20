package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ScrollView;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MergerActivity extends BaseEditActivity {

    private static final String TAG = "MergerActivity";
    private static final int REQUEST_ADD_FILES = 200;

    // UI Components
    private Button btnAddFiles, btnMerge, btnReset, btnClearAll;
    private TextView tvMergeStatus, tvFileCount;
    private LinearLayout fileListContainer;
    private ScrollView scrollView;

    // Merge data
    private List<String> selectedFiles = new ArrayList<>();
    private String mergeType = "video"; // "video", "photo", "mixed"
    private int photoFrameDuration = 3; // seconds per photo

    private boolean isProcessing = false;
    private ProgressDialog progressDialog;
    private String previewPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_merger;
    }

    @Override
    protected void initSpecificViews() {
        btnAddFiles = findViewById(R.id.btnAddFiles);
        btnMerge = findViewById(R.id.btnMerge);
        btnReset = findViewById(R.id.btnReset);
        btnClearAll = findViewById(R.id.btnClearAll);
        tvMergeStatus = findViewById(R.id.tvMergeStatus);
        tvFileCount = findViewById(R.id.tvFileCount);
        fileListContainer = findViewById(R.id.fileListContainer);
        scrollView = findViewById(R.id.scrollView);

        if (btnAddFiles == null || btnMerge == null || btnReset == null || 
            tvMergeStatus == null || fileListContainer == null) {
            Log.e(TAG, "Required views not found in layout");
            showToast("Error: Invalid layout configuration");
            finish();
            return;
        }

        updateMergeStatus();
        updateFileCount();
    }

    @Override
    protected void setupSpecificListeners() {
        btnAddFiles.setOnClickListener(v -> {
            if (!isProcessing) {
                openFileSelector();
            }
        });

        btnMerge.setOnClickListener(v -> {
            if (!isProcessing) {
                applyChanges();
            }
        });

        btnReset.setOnClickListener(v -> {
            if (!isProcessing) {
                resetMerger();
            }
        });

        btnClearAll.setOnClickListener(v -> {
            if (!isProcessing) {
                clearAllFiles();
            }
        });
    }

    private void openFileSelector() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        String[] mimeTypes = {"video/*", "image/*"};
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, REQUEST_ADD_FILES);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == REQUEST_ADD_FILES && resultCode == RESULT_OK && data != null) {
            handleSelectedFiles(data);
        }
    }

    private void handleSelectedFiles(Intent data) {
        if (data.getClipData() != null) {
            // Multiple files selected
            int count = data.getClipData().getItemCount();
            for (int i = 0; i < count; i++) {
                Uri fileUri = data.getClipData().getItemAt(i).getUri();
                addFileToList(fileUri);
            }
            showToast(count + " files added");
        } else if (data.getData() != null) {
            // Single file selected
            Uri fileUri = data.getData();
            addFileToList(fileUri);
            showToast("1 file added");
        }
    }

    private void addFileToList(Uri fileUri) {
        try {
            getContentResolver().takePersistableUriPermission(fileUri, 
                Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            String filePath = fileUri.toString();
            if (!selectedFiles.contains(filePath)) {
                selectedFiles.add(filePath);
                addFileToUI(filePath);
                updateFileCount();
                updateMergeStatus();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error adding file: " + e.getMessage(), e);
            showToast("Error adding file");
        }
    }

    private void addFileToUI(String filePath) {
        // Create file item view
        LinearLayout fileItem = new LinearLayout(this);
        fileItem.setOrientation(LinearLayout.HORIZONTAL);
        fileItem.setPadding(10, 5, 10, 5);

        TextView tvFileName = new TextView(this);
        String fileName = getFileNameFromPath(filePath);
        tvFileName.setText(fileName);
        tvFileName.setTextColor(0xFFFFFFFF);
        tvFileName.setTextSize(14);
        tvFileName.setLayoutParams(new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));

        Button btnRemove = new Button(this);
        btnRemove.setText("✖");
        btnRemove.setTextColor(0xFFFF0000);
        btnRemove.setBackgroundColor(0x44FF0000);
        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(80, 80);
        removeParams.setMargins(10, 0, 0, 0);
        btnRemove.setLayoutParams(removeParams);

        btnRemove.setOnClickListener(v -> {
            selectedFiles.remove(filePath);
            fileListContainer.removeView(fileItem);
            updateFileCount();
            updateMergeStatus();
            showToast("File removed");
        });

        fileItem.addView(tvFileName);
        fileItem.addView(btnRemove);
        fileListContainer.addView(fileItem);
    }

    private String getFileNameFromPath(String path) {
        try {
            String[] parts = path.split("/");
            String fileName = parts[parts.length - 1];
            if (fileName.contains("%")) {
                fileName = Uri.decode(fileName);
            }
            return fileName.length() > 30 ? fileName.substring(0, 27) + "..." : fileName;
        } catch (Exception e) {
            return "Unknown file";
        }
    }

    private void updateFileCount() {
        tvFileCount.setText("Files selected: " + selectedFiles.size());
    }

    private void updateMergeStatus() {
        if (selectedFiles.isEmpty()) {
            tvMergeStatus.setText("Add files to start merging");
            detectMergeType();
        } else {
            detectMergeType();
            String status = String.format("Ready to merge %d files (%s)", 
                selectedFiles.size(), mergeType);
            tvMergeStatus.setText(status);
        }
    }

    private void detectMergeType() {
        if (selectedFiles.isEmpty()) {
            mergeType = "none";
            return;
        }

        boolean hasVideo = false;
        boolean hasPhoto = false;

        for (String filePath : selectedFiles) {
            if (isVideoFile(filePath)) {
                hasVideo = true;
            } else if (isImageFile(filePath)) {
                hasPhoto = true;
            }
        }

        if (hasVideo && hasPhoto) {
            mergeType = "mixed";
        } else if (hasVideo) {
            mergeType = "video";
        } else if (hasPhoto) {
            mergeType = "photo";
        } else {
            mergeType = "unknown";
        }
    }

    private boolean isVideoFile(String filePath) {
        return filePath.toLowerCase().contains("video") || 
               filePath.toLowerCase().matches(".*\\.(mp4|avi|mov|mkv|webm|3gp).*");
    }

    private boolean isImageFile(String filePath) {
        return filePath.toLowerCase().contains("image") || 
               filePath.toLowerCase().matches(".*\\.(jpg|jpeg|png|bmp|gif).*");
    }

    private void resetMerger() {
        selectedFiles.clear();
        fileListContainer.removeAllViews();
        updateFileCount();
        updateMergeStatus();
        showToast("Merge list reset");
    }

    private void clearAllFiles() {
        resetMerger();
    }

    @Override
    protected void applyRealTimePreview() {
        if (selectedFiles.size() < 2) {
            showToast("Add at least 2 files to preview");
            return;
        }

        generatePreview();
    }

    private void generatePreview() {
        // Generate a short preview (first 5 seconds of merged content)
        previewPath = generateOutputPath("merge_preview");
        
        isProcessing = true;
        setButtonsEnabled(false);
        
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Generating merge preview...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String previewCommand = buildMergeCommand(previewPath, true);
                
                FFmpegKit.executeAsync(previewCommand, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File previewFile = new File(previewPath);
                            if (previewFile.exists() && previewFile.length() > 0) {
                                Log.d(TAG, "✅ Preview generated successfully");
                                videoView.stopPlayback();
                                videoView.setVideoPath(previewPath);
                                videoView.start();
                                isPlaying = true;
                                btnPlayPause.setImageResource(R.drawable.ic_pause);
                                showToast("Preview: Merged content");
                            } else {
                                showToast("Preview generation failed");
                            }
                        } else {
                            Log.e(TAG, "❌ FFmpeg preview failed: " + session.getFailStackTrace());
                            showToast("Preview generation failed");
                        }
                    });
                });

            } catch (Exception e) {
                uiHandler.post(() -> {
                    progressDialog.dismiss();
                    isProcessing = false;
                    setButtonsEnabled(true);
                    showToast("Error generating preview: " + e.getMessage());
                });
            }
        });
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait, processing in progress...");
            return;
        }

        if (selectedFiles.isEmpty()) {
            showToast("Please add files first");
            return;
        }

        if (selectedFiles.size() < 2) {
            showToast("Add at least 2 files to merge");
            return;
        }

        isProcessing = true;
        setButtonsEnabled(false);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Merging files...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        executor.execute(() -> {
            try {
                String outputPath = generateOutputPath("merged");
                String mergeCommand = buildMergeCommand(outputPath, false);

                Log.d(TAG, "Final merge command: " + mergeCommand);

                FFmpegKit.executeAsync(mergeCommand, session -> {
                    uiHandler.post(() -> {
                        progressDialog.dismiss();
                        isProcessing = false;
                        setButtonsEnabled(true);

                        if (ReturnCode.isSuccess(session.getReturnCode())) {
                            File outputFile = new File(outputPath);
                            if (outputFile.exists() && outputFile.length() > 0) {
                                Log.d(TAG, "✅ Merge completed successfully");
                                showToast("Files merged successfully!");
                                returnResult(outputPath);
                            } else {
                                Log.e(TAG, "Output file creation failed");
                                showToast("Merge failed - output file not created");
                                returnResult(videoPath);
                            }
                        } else {
                            Log.e(TAG, "FFmpeg merge failed: " + session.getFailStackTrace());
                            showToast("Merge failed");
                            returnResult(videoPath);
                        }

                        // Cleanup preview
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
                    returnResult(videoPath);
                });
            }
        });
    }

    private String buildMergeCommand(String outputPath, boolean isPreview) throws IOException {
        String command = "";
        
        switch (mergeType) {
            case "video":
                command = buildVideoMergeCommand(outputPath, isPreview);
                break;
            case "photo":
                command = buildPhotoMergeCommand(outputPath, isPreview);
                break;
            case "mixed":
                command = buildMixedMergeCommand(outputPath, isPreview);
                break;
            default:
                throw new IOException("Unsupported merge type: " + mergeType);
        }
        
        return command;
    }

    // 🔧 VIDEO MERGE: Concatenate multiple videos
    private String buildVideoMergeCommand(String outputPath, boolean isPreview) throws IOException {
        // Create concat file list
        File concatFile = new File(getCacheDir(), "video_concat_list.txt");
        
        try (FileWriter writer = new FileWriter(concatFile)) {
            for (String filePath : selectedFiles) {
                if (isVideoFile(filePath)) {
                    String actualPath = getActualFilePath(filePath);
                    writer.write("file '" + actualPath + "'\n");
                }
            }
        }

        String timeLimit = isPreview ? " -t 10" : "";
        return String.format("-f concat -safe 0 -i %s%s -c copy %s",
                concatFile.getAbsolutePath(), timeLimit, outputPath);
    }

    // 🔧 PHOTO MERGE: Convert photos to video slideshow
    private String buildPhotoMergeCommand(String outputPath, boolean isPreview) throws IOException {
        File concatFile = new File(getCacheDir(), "photo_concat_list.txt");
        
        try (FileWriter writer = new FileWriter(concatFile)) {
            for (String filePath : selectedFiles) {
                if (isImageFile(filePath)) {
                    String actualPath = getActualFilePath(filePath);
                    writer.write("file '" + actualPath + "'\n");
                    writer.write("duration " + (isPreview ? 2 : photoFrameDuration) + "\n");
                }
            }
            // Add last image again for proper duration
            if (!selectedFiles.isEmpty()) {
                String lastPath = getActualFilePath(selectedFiles.get(selectedFiles.size() - 1));
                writer.write("file '" + lastPath + "'\n");
            }
        }

        return String.format("-f concat -safe 0 -i %s -vsync vfr -pix_fmt yuv420p %s",
                concatFile.getAbsolutePath(), outputPath);
    }

    // 🔧 MIXED MERGE: Combine videos and photos
    private String buildMixedMergeCommand(String outputPath, boolean isPreview) throws IOException {
        // First convert all photos to videos, then merge everything
        StringBuilder inputsBuilder = new StringBuilder();
        StringBuilder filterComplexBuilder = new StringBuilder();
        
        int inputIndex = 0;
        int videoDuration = isPreview ? 2 : photoFrameDuration;
        
        for (String filePath : selectedFiles) {
            String actualPath = getActualFilePath(filePath);
            
            if (isImageFile(filePath)) {
                inputsBuilder.append(String.format("-loop 1 -t %d -i %s ", 
                    videoDuration, actualPath));
            } else {
                inputsBuilder.append(String.format("-i %s ", actualPath));
            }
            
            filterComplexBuilder.append(String.format("[%d:v][%d:a]", inputIndex, inputIndex));
            inputIndex++;
        }
        
        filterComplexBuilder.append(String.format("concat=n=%d:v=1:a=1[outv][outa]", inputIndex));
        
        return String.format("%s -filter_complex \"%s\" -map \"[outv]\" -map \"[outa]\" %s",
                inputsBuilder.toString(), filterComplexBuilder.toString(), outputPath);
    }

    private String getActualFilePath(String uriPath) {
        if (uriPath.startsWith("content://")) {
            // Copy content URI to temp file for FFmpeg processing
            return copyVideoToInternalStorage(uriPath);
        }
        return uriPath.startsWith("file://") ? uriPath.substring(7) : uriPath;
    }

    private void setButtonsEnabled(boolean enabled) {
        btnAddFiles.setEnabled(enabled);
        btnMerge.setEnabled(enabled);
        btnReset.setEnabled(enabled);
        btnClearAll.setEnabled(enabled);
        btnBack.setEnabled(enabled);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }

        // Cleanup temp files
        if (previewPath != null) {
            File previewFile = new File(previewPath);
            if (previewFile.exists() && previewFile.delete()) {
                Log.d(TAG, "Cleaned up preview file on destroy: " + previewPath);
            }
        }

        // Cleanup concat files
        try {
            new File(getCacheDir(), "video_concat_list.txt").delete();
            new File(getCacheDir(), "photo_concat_list.txt").delete();
        } catch (Exception e) {
            Log.w(TAG, "Error cleaning up concat files: " + e.getMessage());
        }

        executor.shutdownNow();
        Log.d(TAG, "MergerActivity destroyed and resources cleaned up");
    }
}
