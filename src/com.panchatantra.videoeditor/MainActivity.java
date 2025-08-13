package com.panchatantra.videoeditor;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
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
    private static final int SETTINGS_REQUEST_CODE = 101;
    
    private Button btnStartEditing;
    
    private final String[] REQUIRED_PERMISSIONS = {
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
        Manifest.permission.RECORD_AUDIO
    };
    
    private boolean isReturningFromSettings = false;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        initViews();
        
        // Initial permission check
        checkAndUpdatePermissionStatus();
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
    
    /**
     * Main method to check and update permission status
     */
    private void checkAndUpdatePermissionStatus() {
        if (hasAllRequiredPermissions()) {
            // All permissions granted
            setupSuccessState();
            
            // If returning from settings, auto-start video editor
            if (isReturningFromSettings) {
                isReturningFromSettings = false;
                startVideoEditor();
            }
        } else {
            // Missing permissions
            setupPermissionRequiredState();
        }
    }
    
    private boolean hasAllRequiredPermissions() {
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }
    
    private void handleStartEditingClick() {
        // Force re-check permissions on button click
        if (hasAllRequiredPermissions()) {
            startVideoEditor();
        } else {
            showPermissionDialog();
        }
    }
    
    private void setupSuccessState() {
        btnStartEditing.setText("🚀 Start Video Editing");
        btnStartEditing.setEnabled(true);
        btnStartEditing.setAlpha(1.0f);
        btnStartEditing.setBackgroundResource(R.drawable.button_gradient);
    }
    
    private void setupPermissionRequiredState() {
        btnStartEditing.setText("🔐 Grant Permissions to Continue");
        btnStartEditing.setEnabled(true);
        btnStartEditing.setAlpha(0.8f);
        btnStartEditing.setBackgroundResource(R.drawable.button_gray_gradient);
    }
    
    private void showPermissionDialog() {
        List<String> missingPermissions = getMissingPermissions();
        
        StringBuilder message = new StringBuilder();
        message.append("Video editing के लिए निम्न permissions चाहिए:\n\n");
        
        for (String permission : missingPermissions) {
            switch (permission) {
                case Manifest.permission.READ_EXTERNAL_STORAGE:
                case Manifest.permission.WRITE_EXTERNAL_STORAGE:
                    message.append("📁 Storage Permission - Videos access करने के लिए\n");
                    break;
                case Manifest.permission.RECORD_AUDIO:
                    message.append("🎤 Microphone Permission - Voice recording के लिए\n");
                    break;
            }
        }
        
        new AlertDialog.Builder(this)
            .setTitle("🔐 Permissions Required")
            .setMessage(message.toString())
            .setPositiveButton("Settings में जाएं", (dialog, which) -> {
                openAppSettings();
            })
            .setNegativeButton("फिर से Check करें", (dialog, which) -> {
                // Force permission re-check
                checkAndUpdatePermissionStatus();
            })
            .setNeutralButton("Cancel", null)
            .show();
    }
    
    private List<String> getMissingPermissions() {
        List<String> missingPermissions = new ArrayList<>();
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                missingPermissions.add(permission);
            }
        }
        return missingPermissions;
    }
    
    private void openAppSettings() {
        isReturningFromSettings = true;
        
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        Uri uri = Uri.fromParts("package", getPackageName(), null);
        intent.setData(uri);
        
        try {
            startActivityForResult(intent, SETTINGS_REQUEST_CODE);
            Toast.makeText(this, "Settings में सभी permissions enable करें", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Settings नहीं खुल सके", Toast.LENGTH_SHORT).show();
            isReturningFromSettings = false;
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == SETTINGS_REQUEST_CODE) {
            // User returned from settings
            Toast.makeText(this, "Permissions check कर रहे हैं...", Toast.LENGTH_SHORT).show();
            
            // Delay to allow system to update permissions
            btnStartEditing.postDelayed(() -> {
                checkAndUpdatePermissionStatus();
            }, 500);
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        
        // Always check permissions when app resumes
        checkAndUpdatePermissionStatus();
    }
    
    @Override
    protected void onRestart() {
        super.onRestart();
        
        // Check permissions when app restarts
        checkAndUpdatePermissionStatus();
    }
    
    @Override
    protected void onStart() {
        super.onStart();
        
        // Check permissions when app starts
        checkAndUpdatePermissionStatus();
    }
    
    private void startVideoEditor() {
        // Final permission verification before starting
        if (hasAllRequiredPermissions()) {
            Toast.makeText(this, "✅ सभी permissions मिल गईं! Starting...", Toast.LENGTH_SHORT).show();
            
            Intent intent = new Intent(this, VideoEditorActivity.class);
            startActivity(intent);
            
            // Optional: finish main activity
            // finish();
        } else {
            Toast.makeText(this, "❌ कुछ permissions अभी भी missing हैं", Toast.LENGTH_LONG).show();
            showPermissionDialog();
        }
    }
    
    /**
     * Debug method to log permission status
     */
    private void logPermissionStatus() {
        for (String permission : REQUIRED_PERMISSIONS) {
            boolean granted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
            android.util.Log.d("PermissionCheck", permission + ": " + (granted ? "GRANTED" : "DENIED"));
        }
    }
    
    /**
     * Method to manually refresh permissions (for debugging)
     */
    public void forcePermissionCheck(View view) {
        logPermissionStatus();
        checkAndUpdatePermissionStatus();
        Toast.makeText(this, "Permission status refreshed", Toast.LENGTH_SHORT).show();
    }
}
