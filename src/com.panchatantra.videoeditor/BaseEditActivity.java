package com.panchatantra.videoeditor.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.appcompat.app.AppCompatActivity;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

public abstract class BaseEditActivity extends AppCompatActivity {

    protected VideoView videoView;
    protected ImageButton btnBack, btnPlayPause;
    protected String videoPath;
    protected boolean isPlaying = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(getLayoutResId());
        
        initBaseViews();
        getVideoPath();
        setupVideo();
        setupBaseClickListeners();
        initSpecificViews();
        setupSpecificListeners();
    }

    protected abstract int getLayoutResId();
    protected abstract void initSpecificViews();
    protected abstract void setupSpecificListeners();
    protected abstract void applyChanges();

    private void initBaseViews() {
        videoView = findViewById(R.id.videoView);
        btnBack = findViewById(R.id.btnBack);
        btnPlayPause = findViewById(R.id.btnPlayPause);
    }

    private void getVideoPath() {
        Intent intent = getIntent();
        videoPath = intent.getStringExtra(MainActivity.EXTRA_VIDEO_PATH);
        
        if (videoPath == null) {
            Toast.makeText(this, "No video selected", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    protected void setupVideo() {
        if (videoPath != null) {
            Uri videoUri = Uri.parse(videoPath);
            videoView.setVideoURI(videoUri);
            
            videoView.setOnPreparedListener(mp -> {
                onVideoPrepared();
            });
            
            videoView.setOnCompletionListener(mp -> {
                isPlaying = false;
                btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
            });
        }
    }

    protected void onVideoPrepared() {
        // Override in child classes if needed
    }

    private void setupBaseClickListeners() {
        btnBack.setOnClickListener(v -> onBackPressed());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
    }

    protected void togglePlayPause() {
        if (isPlaying) {
            videoView.pause();
            btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
        } else {
            videoView.start();
            btnPlayPause.setImageResource(R.drawable.ic_pause);
        }
        isPlaying = !isPlaying;
    }

    protected void returnResult() {
        Intent resultIntent = new Intent();
        resultIntent.putExtra(MainActivity.EXTRA_VIDEO_PATH, videoPath);
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    protected void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}