package com.panchatantra.videoeditor;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    
    private static final int PERMISSION_REQUEST_CODE = 100;
    private Button btnStartEditing;
    
    private final String[] REQUIRED_PERMISSIONS = {
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
        Manifest.permission.RECORD_AUDIO
    };
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        initViews();
        checkPermissions();
    }
    
    private void initViews() {
        btnStartEditing = findViewById(R.id.btnStartEditing);
        btnStartEditing.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleStartEditingClick();
            }
        });
    }
    
    private void checkPermissions() {
        if (hasAllPermissions()) {
            setupButtonState(true);
        } else {
            setupButtonState(false);
        }
    }
    
    private void handleStartEditingClick() {
        if (hasAllPermissions()) {
            startVideoEditor();
        } else {
            showPermissionDialog();
        }
    }
    
    private boolean hasAllPermissions() {
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }
    
    private void showPermissionDialog() {
        new AlertDialog.Builder(this)
            .setTitle("🔐 Permissions Required")
            .setMessage("Video editing के लिए निम्न permissions चाहिए:\n\n" +
                       "📁 Storage - Videos access करने के लिए\n" +
                       "🎤 Microphone - Voice recording के लिए\n\n" +
                       "क्या आप permissions देना चाहते हैं?")
            .setPositiveButton("हाँ", (dialog, which) -> requestPermissions())
            .setNegativeButton("नहीं", (dialog, which) -> {
                Toast.makeText(this, "Permissions के बिना app काम नहीं करेगा", Toast.LENGTH_LONG).show();
            })
            .show();
    }
    
    private void requestPermissions() {
        ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, PERMISSION_REQUEST_CODE);
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == PERMISSION_REQUEST_CODE) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            
            if (allGranted) {
                Toast.makeText(this, "✅ सभी permissions मिल गईं!", Toast.LENGTH_SHORT).show();
                setupButtonState(true);
                startVideoEditor();
            } else {
                Toast.makeText(this, "❌ Permissions deny हो गईं", Toast.LENGTH_SHORT).show();
                setupButtonState(false);
            }
        }
    }
    
    private void setupButtonState(boolean hasPermissions) {
        if (hasPermissions) {
            btnStartEditing.setText("🚀 Start Video Editing");
            btnStartEditing.setEnabled(true);
            btnStartEditing.setAlpha(1.0f);
        } else {
            btnStartEditing.setText("🔐 Grant Permissions First");
            btnStartEditing.setEnabled(true);
            btnStartEditing.setAlpha(0.7f);
        }
    }
    
    private void startVideoEditor() {
        Intent intent = new Intent(this, VideoEditorActivity.class);
        startActivity(intent);
        finish();
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        checkPermissions();
    }
}
