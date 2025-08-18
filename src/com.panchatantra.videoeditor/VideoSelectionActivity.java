package com.panchatantra.videoeditor;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class VideoSelectionActivity extends AppCompatActivity {

    private static final int REQUEST_PERMISSION = 100;
    private static final int REQUEST_PICK_VIDEO = 101;
    private static final int REQUEST_PERMISSION_SETTING = 102;
    private static final int REQUEST_CAMERA_VIDEO = 103;
    private static final String TAG = "VideoSelectionActivity";
    private boolean permissionRequested = false;
    
    private RecyclerView recyclerView;
    private VideoAdapter videoAdapter;
    private List<VideoItem> videoList;
    private ImageButton btnGallery, btnCamera;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_selection);
        
        Log.d(TAG, "VideoSelectionActivity created");
        initViews();
        setupClickListeners();
        checkPermissions();
    }

    private void initViews() {
        recyclerView = findViewById(R.id.recyclerViewVideos);
        btnGallery = findViewById(R.id.btnGallery);
        btnCamera = findViewById(R.id.btnCamera);
        
        videoList = new ArrayList<>();
        videoAdapter = new VideoAdapter(videoList, this::onVideoSelected);
        
        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));
        recyclerView.setAdapter(videoAdapter);
    }

    private void setupClickListeners() {
        btnGallery.setOnClickListener(v -> {
            Log.d(TAG, "Gallery button clicked");
            openGallery();
        });
        
        btnCamera.setOnClickListener(v -> {
            Log.d(TAG, "Camera button clicked");
            openCamera();
        });
    }

    // FIXED: Better permission checking
    private void checkPermissions() {
        String[] permissions;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions = new String[]{
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.CAMERA
            };
        } else {
            permissions = new String[]{
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.CAMERA
            };
        }

        boolean allPermissionsGranted = true;
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                allPermissionsGranted = false;
                Log.d(TAG, "Permission not granted: " + permission);
                break;
            }
        }

        if (!allPermissionsGranted) {
            if (!permissionRequested) {
                permissionRequested = true;
                Log.d(TAG, "Requesting permissions");
                Toast.makeText(this, "Permissions required to access videos and camera.", Toast.LENGTH_LONG).show();
                ActivityCompat.requestPermissions(this, permissions, REQUEST_PERMISSION);
            } else {
                openPermissionSettings();
            }
        } else {
            Log.d(TAG, "All permissions granted, loading videos");
            loadVideos();
        }
    }

    private void openPermissionSettings() {
        Toast.makeText(this, "Please enable permissions in app settings to access videos.", Toast.LENGTH_LONG).show();
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:" + getPackageName()));
        startActivityForResult(intent, REQUEST_PERMISSION_SETTING);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == REQUEST_PERMISSION) {
            permissionRequested = false;
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (allGranted) {
                Log.d(TAG, "All permissions granted");
                loadVideos();
            } else {
                Log.d(TAG, "Some permissions denied");
                openPermissionSettings();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        Log.d(TAG, "onActivityResult - requestCode: " + requestCode + ", resultCode: " + resultCode);
        
        if (requestCode == REQUEST_PICK_VIDEO && resultCode == RESULT_OK && data != null) {
            Uri videoUri = data.getData();
            if (videoUri != null) {
                handleSelectedVideoUri(videoUri);
            }
        } else if (requestCode == REQUEST_CAMERA_VIDEO && resultCode == RESULT_OK && data != null) {
            Uri videoUri = data.getData();
            if (videoUri != null) {
                handleSelectedVideoUri(videoUri);
            }
        } else if (requestCode == REQUEST_PERMISSION_SETTING) {
            permissionRequested = false;
            checkPermissions();
        }
    }

    // FIXED: Better video URI handling
    private void handleSelectedVideoUri(Uri videoUri) {
        try {
            Log.d(TAG, "Handling selected video URI: " + videoUri);
            
            // Take persistable permission for content URIs
            getContentResolver().takePersistableUriPermission(videoUri, 
                Intent.FLAG_GRANT_READ_URI_PERMISSION);
            
            String videoPath = videoUri.toString();
            Log.d(TAG, "Video path to pass: " + videoPath);
            
            // Validate the URI before proceeding
            if (validateVideoUri(videoUri)) {
                openMainActivity(videoPath);
            } else {
                Toast.makeText(this, "Invalid video file selected", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error handling selected video: " + e.getMessage(), e);
            Toast.makeText(this, "Failed to load video: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // FIXED: Add video URI validation
    private boolean validateVideoUri(Uri videoUri) {
        try {
            getContentResolver().openInputStream(videoUri).close();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Video URI validation failed: " + e.getMessage());
            return false;
        }
    }

    // FIXED: Better video loading from MediaStore
    private void loadVideos() {
        Log.d(TAG, "Loading videos from MediaStore");
        videoList.clear();
        
        String[] projection = {
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATA
        };
        
        String selection = MediaStore.Video.Media.DURATION + " >= ?";
        String[] selectionArgs = new String[]{"1000"}; // Videos longer than 1 second
        String sortOrder = MediaStore.Video.Media.DATE_ADDED + " DESC";
        
        try (Cursor cursor = getContentResolver().query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder)) {
            
            if (cursor != null) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
                int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);
                int dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA);
                
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idColumn);
                    String name = cursor.getString(nameColumn);
                    long duration = cursor.getLong(durationColumn);
                    long size = cursor.getLong(sizeColumn);
                    String path = cursor.getString(dataColumn);
                    
                    Uri contentUri = Uri.withAppendedPath(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            String.valueOf(id));
                    
                    VideoItem videoItem = new VideoItem(id, name, contentUri.toString(), 
                                                      path, duration, size);
                    videoList.add(videoItem);
                }
                Log.d(TAG, "Loaded " + videoList.size() + " videos");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading videos: " + e.getMessage(), e);
            Toast.makeText(this, "Error loading videos: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        
        videoAdapter.notifyDataSetChanged();
        findViewById(R.id.emptyState).setVisibility(videoList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openGallery() {
        Log.d(TAG, "Opening gallery picker");
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, REQUEST_PICK_VIDEO);
    }

    private void openCamera() {
        Log.d(TAG, "Opening camera for video recording");
        Intent intent = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_DURATION_LIMIT, 60); // 60 seconds max
        intent.putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1); // High quality
        
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(intent, REQUEST_CAMERA_VIDEO);
        } else {
            Toast.makeText(this, "No camera app found", Toast.LENGTH_SHORT).show();
        }
    }

    private void onVideoSelected(VideoItem videoItem) {
        Log.d(TAG, "Video selected from list: " + videoItem.getName());
        openMainActivity(videoItem.getContentUri());
    }

    // FIXED: Better MainActivity opening with proper extras
    private void openMainActivity(String videoPath) {
        Log.d(TAG, "Opening MainActivity with video path: " + videoPath);
        
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_VIDEO_PATH, videoPath);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "VideoSelectionActivity destroyed");
    }
}