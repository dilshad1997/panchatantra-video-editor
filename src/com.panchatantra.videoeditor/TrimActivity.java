package com.panchatantra.videoeditor;

import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import androidx.appcompat.app.AppCompatActivity;
import com.jakewharton.rangeseekbar.RangeSeekBar;

public class TrimActivity extends AppCompatActivity {

    private VideoView videoPreview;
    private RangeSeekBar rangeSeekBar;
    private TextView tvStartTime, tvEndTime;
    private Button btnApply, btnCancel;
    private String videoPath;
    private String tempDir;
    private MediaPlayer mediaPlayer;
    private long videoDuration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trim);

        videoPath = getIntent().getStringExtra("video_path");
        tempDir = getIntent().getStringExtra("temp_dir");

        initViews();
        setupVideoPreview();
    }

    private void initViews() {
        videoPreview = findViewById(R.id.videoPreview);
        rangeSeekBar = findViewById(R.id.rangeSeekBar);
        tvStartTime = findViewById(R.id.tvStartTime);
        tvEndTime = findViewById(R.id.tvEndTime);
        btnApply = findViewById(R.id.btnApply);
        btnCancel = findViewById(R.id.btnCancel);

        btnApply.setOnClickListener(v -> applyTrim());
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
    }

    private void setupVideoPreview() {
        videoPreview.setVideoPath(videoPath);
        videoPreview.setOnPreparedListener(mp -> {
            mediaPlayer = mp;
            videoDuration = mp.getDuration();
            rangeSeekBar.setRangeValues(0, videoDuration);
            rangeSeekBar.setSelectedMinValue(0);
            rangeSeekBar.setSelectedMaxValue(videoDuration);
            tvStartTime.setText(formatDuration(0));
            tvEndTime.setText(formatDuration(videoDuration));

            rangeSeekBar.setOnRangeSeekBarChangeListener((bar, minValue, maxValue) -> {
                tvStartTime.setText(formatDuration(minValue.longValue()));
                tvEndTime.setText(formatDuration(maxValue.longValue()));
                mediaPlayer.seekTo(minValue.intValue());
            });
        });
    }

    private String formatDuration(long milliseconds) {
        long seconds = milliseconds / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void applyTrim() {
        long startTimeMs = rangeSeekBar.getSelectedMinValue().longValue();
        long endTimeMs = rangeSeekBar.getSelectedMaxValue().longValue();
        if (startTimeMs >= endTimeMs) {
            Toast.makeText(this, "End time must be greater than start time", Toast.LENGTH_SHORT).show();
            return;
        }

        String startTime = formatDuration(startTimeMs);
        String endTime = formatDuration(endTimeMs);
        Intent result = new Intent();
        result.putExtra("start_time", startTime);
        result.putExtra("end_time", endTime);
        setResult(RESULT_OK, result);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            mediaPlayer.release();
        }
    }
}