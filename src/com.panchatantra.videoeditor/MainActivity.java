package com.panchatantra.videoeditor;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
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
    
    private static final String TAG = "MainActivity";
    private static final int PERMISSION_REQUEST_CODE = 100;
    private static final int SETTINGS_REQUEST_CODE = 101;
    
    private Button btnStartEditing;
    
    // Complete permissions list for all Android versions
    private final String[] REQUIRED_PERMISSIONS = getRequiredPermissions();
    
    private boolean isReturningFromSettings = false;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        initViews();
        logAndroidVersionInfo();
        
        // Initial check
        checkPermissionsAndUpdateUI();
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
    
    private void logAndroidVersionInfo() {
        Log.d(TAG, "Android Version: " + Build.VERSION.RELEASE);
        Log.d(TAG, "API Level: " + Build.VERSION.SDK_INT);
        Log.d(TAG, "Required Permissions: " + REQUIRED_PERMISSIONS.length);
        
        for (String permission : REQUIRED_PERMISSIONS) {
            Log.d(TAG, "Permission: " + permission);
        }
    }
    
    /**
     * Get required permissions based on Android version
     */
    private String[] getRequiredPermissions() {
        List<String> permissions = new ArrayList<>();
        
        // Always required permissions
        permissions.add(Manifest.permission.RECORD_AUDIO);
        
        // Storage permissions based on Android version
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // Android 13+
            permissions.add(Manifest.permission.READ_MEDIA_IMAGES);
            permissions.add(Manifest.permission.READ_MEDIA_VIDEO);
            permissions.add(Manifest.permission.READ_MEDIA_AUDIO);
        } else {
            permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) { // Android 10 and below
                permissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            }
        }
        
        return permissions.toArray(new String[0]);
    }
    
    private void checkPermissionsAndUpdateUI() {
        Log.d(TAG, "Checking permissions...");
        
        List<String> missingPermissions = getMissingPermissions();
        
        Log.d(TAG, "Missing permissions: " + missingPermissions.size());
        for (String permission : missingPermissions) {
            Log.d(TAG, "Missing: " + permission);
        }
        
        if (missingPermissions.isEmpty()) {
            Log.d(TAG, "All permissions granted!");
            setupPermissionsGrantedState();
            
            // Auto-start if returning from settings
            if (isReturningFromSettings) {
                isReturningFromSettings = false;
                Toast.makeText(this, "✅ सभी permissions मिल गईं! Starting video editor...", Toast.LENGTH_LONG).show();
                startVideoEditor();
            }
        } else {
            Log.d(TAG, "Some permissions missing");
            setupPermissionRequiredState();
        }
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
    
    private void setupPermissionsGrantedState() {
        btnStartEditing.setText("🚀 Start Video Editing");
        btnStartEditing.setEnabled(true);
        btnStartEditing.setAlpha(1.0f);
        btnStartEditing.setBackgroundResource(R.drawable.button_gradient);
    }
    
    private void setupPermissionRequiredState() {
        btnStartEditing.setText("🔐 Grant All Permissions First");
        btnStartEditing.setEnabled(true);
        btnStartEditing.setAlpha(0.8f);
        btnStartEditing.setBackgroundResource(R.drawable.button_gray_gradient);
    }
    
    private void handleStartEditingClick() {
        Log.d(TAG, "Start editing button clicked");
        
        // Force re-check permissions
        List<String> missingPermissions = getMissingPermissions();
        
        if (missingPermissions.isEmpty()) {
            Log.d(TAG, "All permissions available, starting video editor");
            startVideoEditor();
        } else {
            Log.d(TAG, "Missing permissions, showing dialog");
            showDetailedPermissionDialog(missingPermissions);
        }
    }
    
    private void showDetailedPermissionDialog(List<String> missingPermissions) {
        StringBuilder message = new StringBuilder();
        message.append("Video editing के लिए निम्न permissions की जरूरत है:\n\n");
        
        for (String permission : missingPermissions) {
            switch (permission) {
                case Manifest.permission.RECORD_AUDIO:
                    message.append("🎤 Microphone Permission\n");
                    message.append("   • Voice-over recording के लिए\n");
                    message.append("   • Story narration के लिए\n\n");
                    break;
                case Manifest.permission.READ_EXTERNAL_STORAGE:
                    message.append("📁 Storage Read Permission\n");
                    message.append("   • Videos और Audio files access करने के लिए\n\n");
                    break;
                case Manifest.permission.WRITE_EXTERNAL_STORAGE:
                    message.append("💾 Storage Write Permission\n");
                    message.append("   • Final video save करने के लिए\n\n");
                    break;
                case Manifest.permission.READ_MEDIA_IMAGES:
                    message.append("📷 Photos Permission\n");
                    message.append("   • Image files access करने के लिए\n\n");
                    break;
                case Manifest.permission.READ_MEDIA_VIDEO:
                    message.append("🎥 Video Permission\n");
                    message.append("   • Video files access करने के लिए\n\n");
                    break;
                case Manifest.permission.READ_MEDIA_AUDIO:
                    message.append("🎵 Audio Permission\n");
                    message.append("   • Audio files access करने के लिए\n\n");
                    break;
            }
        }
        
        message.append("कृपया Settings में जाकर सभी permissions enable करें।");
        
        new AlertDialog.Builder(this)
            .setTitle("🔐 Permissions Required")
            .setMessage(message.toString())
            .setPositiveButton("Settings खोलें", (dialog, which) -> {
                openAppSettings();
            })
            .setNegativeButton("Manual Check करें", (dialog, which) -> {
                // Force manual check
                checkPermissionsAndUpdateUI();
                Toast.makeText(this, "Permissions re-checked", Toast.LENGTH_SHORT).show();
            })
            .setCancelable(false)
            .show();
    }
    
    private void openAppSettings() {
        Log.d(TAG, "Opening app settings");
        isReturningFromSettings = true;
        
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            Uri uri = Uri.fromParts("package", getPackageName(), null);
            intent.setData(uri);
            
            startActivityForResult(intent, SETTINGS_REQUEST_CODE);
            
            Toast.makeText(this, "सभी permissions enable करके वापस आएं", Toast.LENGTH_LONG).show();
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to open settings: " + e.getMessage());
            Toast.makeText(this, "Settings खोलने में error", Toast.LENGTH_SHORT).show();
            isReturningFromSettings = false;
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        Log.d(TAG, "onActivityResult: requestCode=" + requestCode);
        
        if (requestCode == SETTINGS_REQUEST_CODE) {
            Log.d(TAG, "Returned from settings");
            
            // Small delay to ensure system updates permissions
            btnStartEditing.postDelayed(() -> {
                checkPermissionsAndUpdateUI();
            }, 1000);
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        Log.d(TAG, "onResume called");
        
        // Always check permissions when app resumes
        checkPermissionsAndUpdateUI();
    }
    
    @Override
    protected void onRestart() {
        super.onRestart();
        Log.d(TAG, "onRestart called");
        
        // Check permissions when app restarts
        checkPermissionsAndUpdateUI();
    }
    
    @Override
    protected void onStart() {
        super.onStart();
        Log.d(TAG, "onStart called");
        
        // Check permissions when app starts
        if (!isReturningFromSettings) {
            checkPermissionsAndUpdateUI();
        }
    }
    
    private void startVideoEditor() {
        Log.d(TAG, "Starting VideoEditorActivity");
        
        // Final verification
        List<String> missingPermissions = getMissingPermissions();
        
        if (missingPermissions.isEmpty()) {
            Toast.makeText(this, "🎬 Video editor शुरू हो रहा है...", Toast.LENGTH_SHORT).show();
            
            try {
                Intent intent = new Intent(this, VideoEditorActivity.class);
                startActivity(intent);
                
                Log.d(TAG, "VideoEditorActivity started successfully");
            } catch (Exception e) {
                Log.e(TAG, "Failed to start VideoEditorActivity: " + e.getMessage());
                Toast.makeText(this, "Video editor शुरू करने में error", Toast.LENGTH_LONG).show();
            }
            
        } else {
            Log.e(TAG, "Still missing permissions, cannot start video editor");
            Toast.makeText(this, "अभी भी कुछ permissions missing हैं", Toast.LENGTH_LONG).show();
            showDetailedPermissionDialog(missingPermissions);
        }
    }
    
    /**
     * Debug method to show current permission status
     */
    public void showPermissionStatus(View view) {
        StringBuilder status = new StringBuilder("Permission Status:\n\n");
        
        for (String permission : REQUIRED_PERMISSIONS) {
            boolean granted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
            String permissionName = getPermissionDisplayName(permission);
            status.append("• ").append(permissionName).append(": ").append(granted ? "✅ Granted" : "❌ Denied").append("\n");
        }
        
        new AlertDialog.Builder(this)
            .setTitle("Debug: Permission Status")
            .setMessage(status.toString())
            .setPositiveButton("Refresh", (dialog, which) -> {
                checkPermissionsAndUpdateUI();
            })
            .setNegativeButton("OK", null)
            .show();
    }
    
    private String getPermissionDisplayName(String permission) {
        switch (permission) {
            case Manifest.permission.RECORD_AUDIO:
                return "Microphone";
            case Manifest.permission.READ_EXTERNAL_STORAGE:
                return "Storage Read";
            case Manifest.permission.WRITE_EXTERNAL_STORAGE:
                return "Storage Write";
            case Manifest.permission.READ_MEDIA_IMAGES:
                return "Photos";
            case Manifest.permission.READ_MEDIA_VIDEO:
                return "Videos";
            case Manifest.permission.READ_MEDIA_AUDIO:
                return "Audio";
            default:
                return permission.substring(permission.lastIndexOf('.') + 1);
        }
    }
}
