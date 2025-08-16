package com.panchatantra.videoeditor;

import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback;
import com.arthenica.ffmpegkit.Statistics;
import com.arthenica.ffmpegkit.StatisticsCallback;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class VideoEditorActivity extends AppCompatActivity {

    private static final String TAG = "VideoEditorActivity";

    private static final int PICK_VIDEOS_REQUEST = 1;
    private static final int PICK_AUDIO_REQUEST = 2;
    private static final int REQUEST_TEXT_OVERLAY = 100;
    private static final int REQUEST_CROP = 101;
    private static final int REQUEST_MERGE = 102;
    private static final int REQUEST_TRIM = 103;
    private static final int REQUEST_FILTER = 104;
    private static final int REQUEST_SPEED = 105;
    private static final int REQUEST_ROTATE = 106;
    private static final int REQUEST_VOICE_OVER = 107;

    private RecyclerView recyclerViewVideos;
    private Button btnSelectVideos, btnSelectAudio, btnMergeVideos, btnAddVoiceOver;
    private Button btnAddFilters, btnAddText, btnSpeedControl, btnRotateFlip, btnExportOptions, btnSaveProject;
    private Button btnTrimCrop;
    private ImageView btnPlayPreview, btnPlayPause, btnPrevVideo, btnNextVideo;
    private TextView tvStatus, tvProgress, tvVideoCount, tvCurrentTime, tvTotalTime;
    private TextView tvProgressTitle, tvProgressDetail;
    private ProgressBar progressBar;
    private VideoView videoPreview;
    private ImageView ivVideoPreview;
    private LinearLayout progressSection;
    private SeekBar seekBarVideo;

    private VideoAdapter videoAdapter;
    private List<String> selectedVideos = new ArrayList<>();
    private String selectedAudio = "";
    private String currentEditingVideo = "";
    private String tempDir;
    private String outputDir;
    private int currentVideoIndex = -1;
    private MediaPlayer mediaPlayer;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable updateSeekBarRunnable;
    private MediaMetadataRetriever retriever;
    private long totalDuration = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_editor);

        initViews();
        setupRecyclerView();
        setupDirectories();
        setupVideoPlayerControls();
        updateButtonStates();
    }

    private void initViews() {
        videoPreview = findViewById(R.id.videoPreview);
        ivVideoPreview = findViewById(R.id.ivVideoPreview);
        btnPlayPreview = findViewById(R.id.btnPlayPreview);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnPrevVideo = findViewById(R.id.btnPrevVideo);
        btnNextVideo = findViewById(R.id.btnNextVideo);
        seekBarVideo = findViewById(R.id.seekBarVideo);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvTotalTime = findViewById(R.id.tvTotalTime);
        tvVideoCount = findViewById(R.id.tvVideoCount);
        tvStatus = findViewById(R.id.tvStatus);

        recyclerViewVideos = findViewById(R.id.recyclerViewVideos);

        progressSection = findViewById(R.id.progressSection);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);
        tvProgressTitle = findViewById(R.id.tvProgressTitle);
        tvProgressDetail = findViewById(R.id.tvProgressDetail);

        btnSelectVideos = findViewById(R.id.btnSelectVideos);
        btnSelectAudio = findViewById(R.id.btnSelectAudio);
        btnMergeVideos = findViewById(R.id.btnMergeVideos);
        btnAddVoiceOver = findViewById(R.id.btnAddVoiceOver);
        btnAddFilters = findViewById(R.id.btnAddFilters);
        btnAddText = findViewById(R.id.btnAddText);
        btnSpeedControl = findViewById(R.id.btnSpeedControl);
        btnRotateFlip = findViewById(R.id.btnRotateFlip);
        btnExportOptions = findViewById(R.id.btnExportOptions);
        btnSaveProject = findViewById(R.id.btnSaveProject);
        btnTrimCrop = findViewById(R.id.btnTrimCrop);

        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> startMergeActivity());
        btnTrimCrop.setOnClickListener(v -> startTrimCropActivity());
        btnAddFilters.setOnClickListener(v -> startFilterActivity());
        btnAddText.setOnClickListener(v -> startTextOverlayActivity());
        btnSpeedControl.setOnClickListener(v -> startSpeedControlActivity());
        btnRotateFlip.setOnClickListener(v -> startRotateActivity());
        btnAddVoiceOver.setOnClickListener(v -> startVoiceOverActivity());
        btnExportOptions.setOnClickListener(v -> exportVideo());
        btnSaveProject.setOnClickListener(v -> saveProject());
        btnPlayPreview.setOnClickListener(v -> playPreview());
    }

    private void setupRecyclerView() {
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        videoAdapter = new VideoAdapter(selectedVideos, position -> {
            currentVideoIndex = position;
            currentEditingVideo = selectedVideos.get(position);
            updatePreview();
        });
        recyclerViewVideos.setAdapter(videoAdapter);
    }

    private void setupDirectories() {
        tempDir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) + "/Temp/";
        outputDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES) + "/PanchatantraEditor/";
        File temp = new File(tempDir);
        File output = new File(outputDir);
        if (!temp.exists()) temp.mkdirs();
        if (!output.exists()) output.mkdirs();
    }

    private void setupVideoPlayerControls() {
        updateSeekBarRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                        int currentPosition = mediaPlayer.getCurrentPosition();
                        seekBarVideo.setProgress(currentPosition);
                        tvCurrentTime.setText(formatDuration(currentPosition));
                    }
                } catch (IllegalStateException e) {
                    Log.e(TAG, "MediaPlayer state error in seek bar update: " + e.getMessage());
                }
                handler.postDelayed(this, 1000);
            }
        };

        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnPrevVideo.setOnClickListener(v -> playPreviousVideo());
        btnNextVideo.setOnClickListener(v -> playNextVideo());
        seekBarVideo.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && mediaPlayer != null) {
                    try {
                        mediaPlayer.seekTo(progress);
                    } catch (IllegalStateException e) {
                        Log.e(TAG, "MediaPlayer state error in seek: " + e.getMessage());
                    }
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        handler.postDelayed(updateSeekBarRunnable, 1000);
    }

    private void togglePlayPause() {
        if (mediaPlayer == null) return;
        try {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.pause();
                btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
            } else {
                mediaPlayer.start();
                btnPlayPause.setImageResource(android.R.drawable.ic_media_pause);
            }
        } catch (IllegalStateException e) {
            Log.e(TAG, "MediaPlayer state error in togglePlayPause: " + e.getMessage());
            updatePreview();
        }
    }

    private void playPreviousVideo() {
        if (currentVideoIndex > 0) {
            currentVideoIndex--;
            currentEditingVideo = selectedVideos.get(currentVideoIndex);
            updatePreview();
        }
    }

    private void playNextVideo() {
        if (currentVideoIndex < selectedVideos.size() - 1) {
            currentVideoIndex++;
            currentEditingVideo = selectedVideos.get(currentVideoIndex);
            updatePreview();
        }
    }

    private void updatePreview() {
        if (currentEditingVideo.isEmpty()) {
            tvStatus.setText("No video selected");
            videoPreview.setVisibility(View.GONE);
            ivVideoPreview.setVisibility(View.VISIBLE);
            if (mediaPlayer != null) {
                mediaPlayer.release();
                mediaPlayer = null;
            }
            return;
        }

        videoPreview.setVideoPath(currentEditingVideo);
        videoPreview.setOnPreparedListener(mp -> {
            if (mediaPlayer != null) {
                mediaPlayer.release();
            }
            mediaPlayer = mp;
            seekBarVideo.setMax(mp.getDuration());
            tvTotalTime.setText("/ " + formatDuration(mp.getDuration()));
            btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
            ivVideoPreview.setVisibility(View.GONE);
            videoPreview.setVisibility(View.VISIBLE);
            totalDuration = mp.getDuration(); // Update total duration
        });
        videoPreview.setOnCompletionListener(mp -> {
            btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
            try {
                mediaPlayer.seekTo(0);
                seekBarVideo.setProgress(0);
            } catch (IllegalStateException e) {
                Log.e(TAG, "MediaPlayer state error in onCompletion: " + e.getMessage());
            }
        });
        videoPreview.setOnErrorListener((mp, what, extra) -> {
            Log.e(TAG, "MediaPlayer error: what=" + what + ", extra=" + extra);
            Toast.makeText(this, "Error playing video", Toast.LENGTH_SHORT).show();
            return true;
        });
        videoAdapter.notifyDataSetChanged();
    }

    private void selectVideos() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, PICK_VIDEOS_REQUEST);
    }

    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, PICK_AUDIO_REQUEST);
    }

    private void startMergeActivity() {
        if (selectedVideos.isEmpty()) {
            Toast.makeText(this, "Please select videos first", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, MergeActivity.class);
        intent.putStringArrayListExtra("video_paths", new ArrayList<>(selectedVideos));
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_MERGE);
    }

    private void startTrimCropActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, CropActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_CROP);
    }

    private void startFilterActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, FilterActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_FILTER);
    }

    private void startTextOverlayActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, TextOverlayActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_TEXT_OVERLAY);
    }

    private void startSpeedControlActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, SpeedControlActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_SPEED);
    }

    private void startRotateActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, RotateActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_ROTATE);
    }

    private void startVoiceOverActivity() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video to edit", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, VoiceOverActivity.class);
        intent.putExtra("video_path", currentEditingVideo);
        intent.putExtra("temp_dir", tempDir);
        startActivityForResult(intent, REQUEST_VOICE_OVER);
    }

    private void exportVideo() {
        if (selectedVideos.isEmpty()) {
            Toast.makeText(this, "No videos to export", Toast.LENGTH_SHORT).show();
            return;
        }
        String outputPath = outputDir + "Panchatantra_" + System.currentTimeMillis() + ".mp4";
        showProgress("Exporting Video", "Processing...");
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = mergeVideosForExport(outputPath);
            runOnUiThread(() -> {
                hideProgress();
                if (success) {
                    updateGallery(outputPath);
                    Toast.makeText(this, "Video exported to " + outputPath, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean mergeVideosForExport(String outputPath) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-y ");
            for (String video : selectedVideos) {
                command.append("-i \"").append(video).append("\" ");
            }
            command.append("-filter_complex \"");
            for (int i = 0; i < selectedVideos.size(); i++) {
                command.append("[").append(i).append(":v:0][").append(i).append(":a:0]");
            }
            command.append("concat=n=").append(selectedVideos.size()).append(":v=1:a=1[v][a]\" ");
            command.append("-map \"[v]\" -map \"[a]\" -c:v libx264 -c:a aac -b:a 192k \"").append(outputPath).append("\"");

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                    new FFmpegSessionCompleteCallback() {
                        @Override
                        public void apply(FFmpegSession session) {
                            runOnUiThread(() -> {
                                if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                    Log.e(TAG, "Crop failed: " + session.getFailStackTrace());
                                }
                            });
                        }
                    },
                    null,
                    new StatisticsCallback() {
                        @Override
                        public void apply(Statistics statistics) {
                            runOnUiThread(() -> {
                                if (statistics != null && statistics.getTime() > 0) {
                                    int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                                    progressBar.setProgress(Math.min(progress, 100));
                                    tvProgress.setText(Math.min(progress, 100) + "%");
                                }
                            });
                        }
                    });
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Crop failed: " + e.getMessage());
            return false;
        }
    }

    private void applyMerge(Intent data) {
        String outputPath = data.getStringExtra("output_path");
        if (outputPath != null) {
            selectedVideos.clear();
            selectedVideos.add(outputPath);
            videoAdapter.notifyDataSetChanged();
            currentVideoIndex = 0;
            currentEditingVideo = outputPath;
            updatePreview();
            Toast.makeText(this, "Videos merged", Toast.LENGTH_SHORT).show();
        }
    }

    private void applyTrim(Intent data) {
        String startTime = data.getStringExtra("start_time");
        String endTime = data.getStringExtra("end_time");
        String trimPreset = data.getStringExtra("trim_preset");

        String outputPath = tempDir + "trim_" + System.currentTimeMillis() + ".mp4";
        showProgress("Applying Trim", "Processing...");
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = applyTrimFFmpeg(currentEditingVideo, outputPath, startTime, endTime, trimPreset);
            runOnUiThread(() -> {
                hideProgress();
                if (success) {
                    selectedVideos.set(currentVideoIndex, outputPath);
                    videoAdapter.notifyItemChanged(currentVideoIndex);
                    updatePreview();
                    Toast.makeText(this, "Trim applied", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Trim failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean applyTrimFFmpeg(String inputPath, String outputPath, String startTime, String endTime, String trimPreset) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-i \"").append(inputPath).append("\" -y ");
            if (trimPreset != null && !trimPreset.isEmpty()) {
                switch (trimPreset.toLowerCase()) {
                    case "start10": command.append("-ss 00:00:10 "); break;
                    case "end10": command.append("-t 00:00:10 "); break;
                }
            } else if (startTime != null && !startTime.isEmpty() && endTime != null && !endTime.isEmpty()) {
                command.append("-ss ").append(startTime).append(" -to ").append(endTime).append(" ");
            }
            command.append("-c:v libx264 -c:a copy \"").append(outputPath).append("\"");

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                    new FFmpegSessionCompleteCallback() {
                        @Override
                        public void apply(FFmpegSession session) {
                            runOnUiThread(() -> {
                                if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                    Log.e(TAG, "Trim failed: " + session.getFailStackTrace());
                                }
                            });
                        }
                    },
                    null,
                    new StatisticsCallback() {
                        @Override
                        public void apply(Statistics statistics) {
                            runOnUiThread(() -> {
                                if (statistics != null && statistics.getTime() > 0) {
                                    int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                                    progressBar.setProgress(Math.min(progress, 100));
                                    tvProgress.setText(Math.min(progress, 100) + "%");
                                }
                            });
                        }
                    });
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Trim failed: " + e.getMessage());
            return false;
        }
    }

    private void applyFilter(Intent data) {
        String filter = data.getStringExtra("filter");
        String filterPreset = data.getStringExtra("filter_preset");

        String outputPath = tempDir + "filter_" + System.currentTimeMillis() + ".mp4";
        showProgress("Applying Filter", "Processing...");
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = applyFilterFFmpeg(currentEditingVideo, outputPath, filter, filterPreset);
            runOnUiThread(() -> {
                hideProgress();
                if (success) {
                    selectedVideos.set(currentVideoIndex, outputPath);
                    videoAdapter.notifyItemChanged(currentVideoIndex);
                    updatePreview();
                    Toast.makeText(this, "Filter applied", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Filter failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean applyFilterFFmpeg(String inputPath, String outputPath, String filter, String filterPreset) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-i \"").append(inputPath).append("\" -y ");
            if (filterPreset != null && !filterPreset.isEmpty()) {
                switch (filterPreset.toLowerCase()) {
                    case "sepia": filter = "colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131"; break;
                    case "grayscale": filter = "lutyuv=y=val:u=128:v=128"; break;
                }
            }
            if (filter != null && !filter.isEmpty()) {
                command.append("-vf \"").append(filter).append("\" ");
            }
            command.append("-c:v libx264 -c:a copy \"").append(outputPath).append("\"");

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                    new FFmpegSessionCompleteCallback() {
                        @Override
                        public void apply(FFmpegSession session) {
                            runOnUiThread(() -> {
                                if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                    Log.e(TAG, "Filter failed: " + session.getFailStackTrace());
                                }
                            });
                        }
                    },
                    null,
                    new StatisticsCallback() {
                        @Override
                        public void apply(Statistics statistics) {
                            runOnUiThread(() -> {
                                if (statistics != null && statistics.getTime() > 0) {
                                    int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                                    progressBar.setProgress(Math.min(progress, 100));
                                    tvProgress.setText(Math.min(progress, 100) + "%");
                                }
                            });
                        }
                    });
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Filter failed: " + e.getMessage());
            return false;
        }
    }

    private void applySpeed(Intent data) {
        float speed = data.getFloatExtra("speed", 1.0f);
        String speedPreset = data.getStringExtra("speed_preset");

        String outputPath = tempDir + "speed_" + System.currentTimeMillis() + ".mp4";
        showProgress("Applying Speed", "Processing...");
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = applySpeedFFmpeg(currentEditingVideo, outputPath, speed, speedPreset);
            runOnUiThread(() -> {
                hideProgress();
                if (success) {
                    selectedVideos.set(currentVideoIndex, outputPath);
                    videoAdapter.notifyItemChanged(currentVideoIndex);
                    updatePreview();
                    Toast.makeText(this, "Speed applied", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Speed change failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean applySpeedFFmpeg(String inputPath, String outputPath, float speed, String speedPreset) {
        try {
            float videoSpeed = 1.0f;
            if (speedPreset != null && !speedPreset.isEmpty()) {
                switch (speedPreset.toLowerCase()) {
                    case "fast": videoSpeed = 2.0f; break;
                    case "slow": videoSpeed = 0.5f; break;
                }
            } else {
                videoSpeed = 1.0f / speed;
            }
            float audioSpeed = 1.0f / videoSpeed;
            String command = String.format("-i \"%s\" -filter_complex \"[0:v]setpts=%f*PTS[v];[0:a]atempo=%f[a]\" -map \"[v]\" -map \"[a]\" -c:v libx264 -c:a aac -y \"%s\"",
                    inputPath, videoSpeed, audioSpeed, outputPath);

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                    new FFmpegSessionCompleteCallback() {
                        @Override
                        public void apply(FFmpegSession session) {
                            runOnUiThread(() -> {
                                if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                    Log.e(TAG, "Speed failed: " + session.getFailStackTrace());
                                }
                            });
                        }
                    },
                    null,
                    new StatisticsCallback() {
                        @Override
                        public void apply(Statistics statistics) {
                            runOnUiThread(() -> {
                                if (statistics != null && statistics.getTime() > 0) {
                                    int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                                    progressBar.setProgress(Math.min(progress, 100));
                                    tvProgress.setText(Math.min(progress, 100) + "%");
                                }
                            });
                        }
                    });
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Speed failed: " + e.getMessage());
            return false;
        }
    }

    private void applyRotate(Intent data) {
        String rotation = data.getStringExtra("rotation");
        String rotatePreset = data.getStringExtra("rotate_preset");

        String outputPath = tempDir + "rotate_" + System.currentTimeMillis() + ".mp4";
        showProgress("Applying Rotation", "Processing...");
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = applyRotateFFmpeg(currentEditingVideo, outputPath, rotation, rotatePreset);
            runOnUiThread(() -> {
                hideProgress();
                if (success) {
                    selectedVideos.set(currentVideoIndex, outputPath);
                    videoAdapter.notifyItemChanged(currentVideoIndex);
                    updatePreview();
                    Toast.makeText(this, "Rotation applied", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Rotation failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean applyRotateFFmpeg(String inputPath, String outputPath, String rotation, String rotatePreset) {
        try {
            String rotateFilter = "";
            if (rotatePreset != null && !rotatePreset.isEmpty()) {
                switch (rotatePreset.toLowerCase()) {
                    case "90cw": rotateFilter = "rotate=90*PI/180"; break;
                    case "180": rotateFilter = "rotate=180*PI/180"; break;
                }
            } else if (rotation != null) {
                switch (rotation.toLowerCase()) {
                    case "90": rotateFilter = "rotate=90*PI/180"; break;
                    case "180": rotateFilter = "rotate=180*PI/180"; break;
                    case "270": rotateFilter = "rotate=270*PI/180"; break;
                    case "flip_horizontal": rotateFilter = "hflip"; break;
                    case "flip_vertical": rotateFilter = "vflip"; break;
                }
            }
            if (rotateFilter.isEmpty()) return false;

            String command = String.format("-i \"%s\" -vf \"%s\" -c:v libx264 -c:a copy -y \"%s\"",
                    inputPath, rotateFilter, outputPath);

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                    new FFmpegSessionCompleteCallback() {
                        @Override
                        public void apply(FFmpegSession session) {
                            runOnUiThread(() -> {
                                if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                    Log.e(TAG, "Rotate failed: " + session.getFailStackTrace());
                                }
                            });
                        }
                    },
                    null,
                    new StatisticsCallback() {
                        @Override
                        public void apply(Statistics statistics) {
                            runOnUiThread(() -> {
                                if (statistics != null && statistics.getTime() > 0) {
                                    int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                                    progressBar.setProgress(Math.min(progress, 100));
                                    tvProgress.setText(Math.min(progress, 100) + "%");
                                }
                            });
                        }
                    });
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Rotate failed: " + e.getMessage());
            return false;
        }
    }

    private void applyVoiceOver(Intent data) {
        String voiceOverPath = data.getStringExtra("voice_over_path");
        String voiceEffect = data.getStringExtra("voice_effect");

        if (voiceOverPath != null) {
            String outputPath = tempDir + "voice_over_" + System.currentTimeMillis() + ".mp4";
            showProgress("Applying Voice Over", "Processing...");
            Executors.newSingleThreadExecutor().execute(() -> {
                boolean success = applyVoiceOverFFmpeg(currentEditingVideo, voiceOverPath, outputPath, voiceEffect);
                runOnUiThread(() -> {
                    hideProgress();
                    if (success) {
                        selectedVideos.set(currentVideoIndex, outputPath);
                        videoAdapter.notifyItemChanged(currentVideoIndex);
                        updatePreview();
                        Toast.makeText(this, "Voice over applied", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Voice over failed", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }
    }

    private boolean applyVoiceOverFFmpeg(String inputPath, String voiceOverPath, String outputPath, String voiceEffect) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-i \"").append(inputPath).append("\" -i \"").append(voiceOverPath).append("\" -y ");
            if (voiceEffect != null && !voiceEffect.isEmpty() && !voiceEffect.equalsIgnoreCase("none")) {
                switch (voiceEffect.toLowerCase()) {
                    case "echo": command.append("-af \"aecho=0.8:0.9:100:0.3\" "); break;
                    case "pitchup": command.append("-af \"asetrate=44100*1.25,aresample=44100\" "); break;
                }
            }
            command.append("-filter_complex \"[0:a][1:a]amix=inputs=2:duration=first:dropout_transition=2\" -c:v copy -c:a aac -b:a 192k \"").append(outputPath).append("\"");

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
                    new FFmpegSessionCompleteCallback() {
                        @Override
                        public void apply(FFmpegSession session) {
                            runOnUiThread(() -> {
                                if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                    Log.e(TAG, "Voice over failed: " + session.getFailStackTrace());
                                }
                            });
                        }
                    },
                    null,
                    new StatisticsCallback() {
                        @Override
                        public void apply(Statistics statistics) {
                            runOnUiThread(() -> {
                                if (statistics != null && statistics.getTime() > 0) {
                                    int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                                    progressBar.setProgress(Math.min(progress, 100));
                                    tvProgress.setText(Math.min(progress, 100) + "%");
                                }
                            });
                        }
                    });
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Voice over failed: " + e.getMessage());
            return false;
        }
    }

    private void showProgress(String title, String detail) {
        progressSection.setVisibility(View.VISIBLE);
        tvProgressTitle.setText(title);
        tvProgressDetail.setText(detail);
        progressBar.setProgress(0);
        tvProgress.setText("0%");
    }

    private void hideProgress() {
        progressSection.setVisibility(View.GONE);
    }

    private String formatDuration(long milliseconds) {
        long seconds = milliseconds / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private String getRealPathFromUri(Uri uri) {
        String path = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                path = copyUriToTempFile(uri);
            } else {
                String[] projection = {MediaStore.MediaColumns.DATA};
                Cursor cursor = getContentResolver().query(uri, projection, null, null, null);
                if (cursor != null) {
                    int columnIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA);
                    cursor.moveToFirst();
                    path = cursor.getString(columnIndex);
                    cursor.close();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting path from URI: " + e.getMessage(), e);
        }
        return path;
    }

    private String copyUriToTempFile(Uri uri) throws IOException {
        String fileName = "temp_" + System.currentTimeMillis();
        String mimeType = getContentResolver().getType(uri);
        if (mimeType != null) {
            if (mimeType.startsWith("video/")) {
                fileName += ".mp4";
            } else if (mimeType.startsWith("audio/")) {
                fileName += ".mp3";
            }
        } else {
            fileName += ".mp4";
        }
        File tempFile = new File(tempDir, fileName);
        try (FileOutputStream fos = new FileOutputStream(tempFile);
             FileInputStream fis = (FileInputStream) getContentResolver().openInputStream(uri)) {
            byte[] buffer = new byte[1024];
            int len;
            while ((len = fis.read(buffer)) != -1) {
                fos.write(buffer, 0, len);
            }
            return tempFile.getAbsolutePath();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateButtonStates();
        updateVideoCount();
        if (!selectedVideos.isEmpty()) {
            updateStatus(selectedVideos.size() + " video(s) loaded. Click any video to edit.");
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
        }
        handler.removeCallbacks(updateSeekBarRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (retriever != null) {
            try {
                retriever.release();
            } catch (IOException e) {
                Log.e(TAG, "Error releasing MediaMetadataRetriever: " + e.getMessage());
            }
        }
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
        handler.removeCallbacksAndMessages(null);
        cleanupTempFiles();
    }

    private void cleanupTempFiles() {
        try {
            File tempDirectory = new File(tempDir);
            if (tempDirectory.exists()) {
                File[] files = tempDirectory.listFiles();
                if (files != null) {
                    for (File file : files) {
                        if (file.isFile() && file.getName().startsWith("temp_")) {
                            if (file.delete()) {
                                Log.d(TAG, "Cleaned temp file: " + file.getName());
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error cleaning temp files: " + e.getMessage());
        }
    }

    private void updateButtonStates() {
        boolean hasVideos = !selectedVideos.isEmpty();
        btnMergeVideos.setEnabled(hasVideos);
        btnTrimCrop.setEnabled(hasVideos);
        btnAddFilters.setEnabled(hasVideos);
        btnAddText.setEnabled(hasVideos);
        btnSpeedControl.setEnabled(hasVideos);
        btnRotateFlip.setEnabled(hasVideos);
        btnAddVoiceOver.setEnabled(hasVideos);
        btnExportOptions.setEnabled(hasVideos);
    }

    private void updateVideoCount() {
        tvVideoCount.setText("(" + selectedVideos.size() + " videos)");
    }

    private void updateStatus(String message) {
        tvStatus.setText(message);
    }
} {
                        @Override
                        public void apply(FFmpegSession session) {
                            runOnUiThread(() -> {
                                if (!ReturnCode.isSuccess(session.getReturnCode())) {
                                    Log.e(TAG, "Export failed: " + session.getFailStackTrace());
                                }
                            });
                        }
                    },
                    null,
                    new StatisticsCallback() {
                        @Override
                        public void apply(Statistics statistics) {
                            runOnUiThread(() -> {
                                if (statistics != null && statistics.getTime() > 0) {
                                    int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                                    progressBar.setProgress(Math.min(progress, 100));
                                    tvProgress.setText(Math.min(progress, 100) + "%");
                                }
                            });
                        }
                    });
            return ReturnCode.isSuccess(session.getReturnCode());
        } catch (Exception e) {
            Log.e(TAG, "Export failed: " + e.getMessage());
            return false;
        }
    }

    private void updateGallery(String filePath) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DATA, filePath);
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, new File(filePath).getName());
        values.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
        values.put(MediaStore.MediaColumns.DATE_ADDED, System.currentTimeMillis() / 1000);
        values.put(MediaStore.MediaColumns.DATE_MODIFIED, System.currentTimeMillis() / 1000);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/PanchatantraEditor");
        }
        Uri uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
        if (uri != null) {
            Intent mediaScanIntent = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
            mediaScanIntent.setData(Uri.fromFile(new File(filePath)));
            sendBroadcast(mediaScanIntent);
        }
    }

    private void saveProject() {
        if (selectedVideos.isEmpty()) {
            Toast.makeText(this, "No videos to save", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            JSONObject project = new JSONObject();
            JSONArray videosArray = new JSONArray();
            for (String videoPath : selectedVideos) {
                JSONObject video = new JSONObject();
                video.put("path", videoPath);
                videosArray.put(video);
            }
            project.put("videos", videosArray);
            project.put("audio", selectedAudio);

            File projectDir = new File(getFilesDir(), "Projects");
            if (!projectDir.exists()) projectDir.mkdirs();
            File projectFile = new File(projectDir, "project_" + System.currentTimeMillis() + ".json");

            try (FileWriter writer = new FileWriter(projectFile)) {
                writer.write(project.toString(2));
            }

            Toast.makeText(this, "Project saved to " + projectFile.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Log.e(TAG, "Error saving project: " + e.getMessage());
            Toast.makeText(this, "Failed to save project", Toast.LENGTH_SHORT).show();
        }
    }

    private void playPreview() {
        if (currentEditingVideo.isEmpty()) {
            Toast.makeText(this, "Please select a video", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            videoPreview.start();
            btnPlayPause.setImageResource(android.R.drawable.ic_media_pause);
        } catch (IllegalStateException e) {
            Log.e(TAG, "MediaPlayer state error in playPreview: " + e.getMessage());
            updatePreview();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && data != null) {
            if (requestCode == PICK_VIDEOS_REQUEST) {
                selectedVideos.clear();
                if (data.getClipData() != null) {
                    for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                        Uri uri = data.getClipData().getItemAt(i).getUri();
                        String path = getRealPathFromUri(uri);
                        if (path != null) selectedVideos.add(path);
                    }
                } else if (data.getData() != null) {
                    String path = getRealPathFromUri(data.getData());
                    if (path != null) selectedVideos.add(path);
                }
                videoAdapter.notifyDataSetChanged();
                updateVideoCount();
                if (!selectedVideos.isEmpty()) {
                    currentVideoIndex = 0;
                    currentEditingVideo = selectedVideos.get(0);
                    updatePreview();
                }
            } else if (requestCode == PICK_AUDIO_REQUEST) {
                selectedAudio = getRealPathFromUri(data.getData());
                Toast.makeText(this, "Audio selected", Toast.LENGTH_SHORT).show();
            } else if (requestCode == REQUEST_TEXT_OVERLAY) {
                applyTextOverlay(data);
            } else if (requestCode == REQUEST_CROP) {
                applyCrop(data);
            } else if (requestCode == REQUEST_MERGE) {
                applyMerge(data);
            } else if (requestCode == REQUEST_TRIM) {
                applyTrim(data);
            } else if (requestCode == REQUEST_FILTER) {
                applyFilter(data);
            } else if (requestCode == REQUEST_SPEED) {
                applySpeed(data);
            } else if (requestCode == REQUEST_ROTATE) {
                applyRotate(data);
            } else if (requestCode == REQUEST_VOICE_OVER) {
                applyVoiceOver(data);
            }
        }
    }

    private void applyTextOverlay(Intent data) {
        String text = data.getStringExtra("text");
        int size = data.getIntExtra("size", 30);
        int color = data.getIntExtra("color", Color.WHITE);
        boolean bold = data.getBooleanExtra("bold", false);
        boolean italic = data.getBooleanExtra("italic", false);
        String font = data.getStringExtra("font");
        float xPosition = data.getFloatExtra("x_position", 0.5f);
        float yPosition = data.getFloatExtra("y_position", 0.5f);
        String animation = data.getStringExtra("animation");

        String outputPath = tempDir + "text_overlay_" + System.currentTimeMillis() + ".mp4";
        showProgress("Applying Text Overlay", "Processing...");
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = applyTextOverlayFFmpeg(currentEditingVideo, outputPath, text, size, color, bold, italic, font, xPosition, yPosition, animation);
            runOnUiThread(() -> {
                hideProgress();
                if (success) {
                    selectedVideos.set(currentVideoIndex, outputPath);
                    videoAdapter.notifyItemChanged(currentVideoIndex);
                    updatePreview();
                    Toast.makeText(this, "Text overlay applied", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Text overlay failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean applyTextOverlayFFmpeg(String inputPath, String outputPath, String text, int size, int color, boolean bold, boolean italic, String font, float xPos, float yPos, String animation) {
        try {
            String fontStyle = bold && italic ? "BoldItalic" : bold ? "Bold" : italic ? "Italic" : "Regular";
            String fontFile = font.equals("default") ? "/system/fonts/Roboto-Regular.ttf" : font;
            String hexColor = String.format("#%06X", (0xFFFFFF & color));
            StringBuilder command = new StringBuilder();
            command.append("-i \"").append(inputPath).append("\" -vf ");
            command.append("\"drawtext=fontfile=").append(fontFile).append(":font=").append(fontStyle)
                    .append(":fontsize=").append(size).append(":fontcolor=").append(hexColor)
                    .append(":text='").append(text.replace("'", "\\'")).append("'")
                    .append(":x=(w-text_w)*").append(xPos).append(":y=(h-text_h)*").append(yPos);

            if (animation != null && !animation.isEmpty()) {
                switch (animation.toLowerCase()) {
                    case "fadein": command.append(":enable='between(t,0,2)'"); break;
                    case "slideup": command.append(":y=(h-text_h)*").append(yPos).append("+if(lt(t,2),-50*(1-t/2),0)"); break;
                }
            }
            command.append("\" -c:v libx264 -c:a copy -y \"").append(outputPath).append("\"");

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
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
                                if (statistics != null && statistics.getTime() > 0) {
                                    int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                                    progressBar.setProgress(Math.min(progress, 100));
                                    tvProgress.setText(Math.min(progress, 100) + "%");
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

    private void applyCrop(Intent data) {
        String startTime = data.getStringExtra("start_time");
        String endTime = data.getStringExtra("end_time");
        String cropPreset = data.getStringExtra("crop_preset");

        String outputPath = tempDir + "crop_" + System.currentTimeMillis() + ".mp4";
        showProgress("Applying Crop", "Processing...");
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean success = applyCropFFmpeg(currentEditingVideo, outputPath, startTime, endTime, cropPreset);
            runOnUiThread(() -> {
                hideProgress();
                if (success) {
                    selectedVideos.set(currentVideoIndex, outputPath);
                    videoAdapter.notifyItemChanged(currentVideoIndex);
                    updatePreview();
                    Toast.makeText(this, "Crop applied", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Crop failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private boolean applyCropFFmpeg(String inputPath, String outputPath, String startTime, String endTime, String cropPreset) {
        try {
            StringBuilder command = new StringBuilder();
            command.append("-i \"").append(inputPath).append("\" -y ");
            if (startTime != null && !startTime.isEmpty() && endTime != null && !endTime.isEmpty()) {
                command.append("-ss ").append(startTime).append(" -to ").append(endTime).append(" ");
            }
            if (cropPreset != null && !cropPreset.isEmpty()) {
                switch (cropPreset.toLowerCase()) {
                    case "16:9": command.append("-vf \"crop=iw:iw*9/16\" "); break;
                    case "4:3": command.append("-vf \"crop=iw:iw*3/4\" "); break;
                    case "1:1": command.append("-vf \"crop=iw:iw\" "); break;
                }
            }
            command.append("-c:v libx264 -c:a copy \"").append(outputPath).append("\"");

            FFmpegSession session = FFmpegKit.executeAsync(command.toString(),
        new FFmpegSessionCompleteCallback() {
            @Override
            public void apply(FFmpegSession session) {
                runOnUiThread(() -> {
                    if (!ReturnCode.isSuccess(session.getReturnCode())) {
                        Log.e(TAG, "Crop failed: " + session.getFailStackTrace());
                    }
                });
            }
        },
        null,
        new StatisticsCallback() {
            @Override
            public void apply(Statistics statistics) {
                runOnUiThread(() -> {
                    if (statistics != null && statistics.getTime() > 0) {
                        int progress = (int) (statistics.getTime() / 1000.0 * 100 / (totalDuration / 1000));
                        progressBar.setProgress(Math.min(progress, 100));
                        tvProgress.setText(Math.min(progress, 100) + "%");
                    }
                });
            }
        });