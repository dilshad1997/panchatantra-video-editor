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
    
    private boolean isFromSettings = false;
    private int permissionAttempts = 0;
    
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
            requestPermissionsWithRationale();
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
    
    private void requestPermissionsWithRationale() {
        List<String> missingPermissions = getMissingPermissions();
        List<String> rationalePermissions = new ArrayList<>();
        List<String> directRequestPermissions = new ArrayList<>();
        
        // Check which permissions need rationale
        for (String permission : missingPermissions) {
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                rationalePermissions.add(permission);
            } else {
                directRequestPermissions.add(permission);
            }
        }
        
        if (!rationalePermissions.isEmpty()) {
            // Show rationale first
            showPermissionRationale(missingPermissions);
        } else if (!directRequestPermissions.isEmpty()) {
            if (permissionAttempts >= 2) {
                // User has denied multiple times, might be permanently denied
                showPermanentDenialDialog();
            } else {
                // First time or direct request
                requestPermissions(missingPermissions);
            }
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
    
    private void showPermissionRationale(List<String> permissions) {
        StringBuilder message = new StringBuilder();
        message.append("Panchatantra Video Editor को निम्नलिखित permissions की जरूरत है:\n\n");
        
        for (String permission : permissions) {
            switch (permission) {
                case Manifest.permission.READ_EXTERNAL_STORAGE:
                case Manifest.permission.WRITE_EXTERNAL_STORAGE:
                    message.append("📁 Storage Permission:\n");
                    message.append("• Videos और Audio files access करने के लिए\n");
                    message.append("• Final video save करने के लिए\n\n");
                    break;
                case Manifest.permission.RECORD_AUDIO:
                    message.append("🎤 Microphone Permission:\n");
                    message.append("• Voice-over recording के लिए\n");
                    message.append("• Story narration करने के लिए\n\n");
                    break;
            }
        }
        
        message.append("ये permissions आपकी privacy safe रखते हुए app functionality के लिए जरूरी हैं।");
        
        new AlertDialog.Builder(this)
            .setTitle("🔐 Permissions की जानकारी")
            .setMessage(message.toString())
            .setPositiveButton("समझ गया, Permissions दें", (dialog, which) -> {
                requestPermissions(permissions);
            })
            .setNegativeButton("बाद में", (dialog, which) -> {
                Toast.makeText(this, "App का पूरा फायदा उठाने के लिए permissions जरूरी हैं", Toast.LENGTH_LONG).show();
                setupButtonState(false);
            })
            .setCancelable(false)
            .show();
    }
    
    private void requestPermissions(List<String> permissions) {
        permissionAttempts++;
        ActivityCompat.requestPermissions(
            this, 
            permissions.toArray(new String[0]), 
            PERMISSION_REQUEST_CODE
        );
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == PERMISSION_REQUEST_CODE) {
            handlePermissionResult(permissions, grantResults);
        }
    }
    
    private void handlePermissionResult(String[] permissions, int[] grantResults) {
        List<String> grantedPermissions = new ArrayList<>();
        List<String> deniedPermissions = new ArrayList<>();
        List<String> permanentlyDeniedPermissions = new ArrayList<>();
        
        for (int i = 0; i < permissions.length; i++) {
            if (grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                grantedPermissions.add(permissions[i]);
            } else {
                deniedPermissions.add(permissions[i]);
                
                // Check if permanently denied
                if (!ActivityCompat.shouldShowRequestPermissionRationale(this, permissions[i])) {
                    permanentlyDeniedPermissions.add(permissions[i]);
                }
            }
        }
        
        if (grantedPermissions.size() == permissions.length) {
            // All permissions granted
            Toast.makeText(this, "✅ सभी permissions मिल गईं! अब video editing शुरू करें।", Toast.LENGTH_LONG).show();
            setupButtonState(true);
            startVideoEditor();
        } else if (!permanentlyDeniedPermissions.isEmpty()) {
            // Some permissions permanently denied
            showPermanentDenialDialog();
        } else if (!deniedPermissions.isEmpty()) {
            // Some permissions denied but not permanently
            showPartialDenialDialog(deniedPermissions);
        }
    }
    
    private void showPartialDenialDialog(List<String> deniedPermissions) {
        StringBuilder message = new StringBuilder();
        message.append("निम्नलिखित permissions deny हो गई हैं:\n\n");
        
        for (String permission : deniedPermissions) {
            switch (permission) {
                case Manifest.permission.READ_EXTERNAL_STORAGE:
                case Manifest.permission.WRITE_EXTERNAL_STORAGE:
                    message.append("📁 Storage Permission - Videos के लिए जरूरी\n");
                    break;
                case Manifest.permission.RECORD_AUDIO:
                    message.append("🎤 Microphone Permission - Voice recording के लिए जरूरी\n");
                    break;
            }
        }
        
        message.append("\nVideo editing के लिए ये permissions आवश्यक हैं।");
        
        new AlertDialog.Builder(this)
            .setTitle("❌ Permissions Denied")
            .setMessage(message.toString())
            .setPositiveButton("फिर से कोशिश करें", (dialog, which) -> {
                if (permissionAttempts < 3) {
                    requestPermissionsWithRationale();
                } else {
                    showPermanentDenialDialog();
                }
            })
            .setNegativeButton("बाद में", (dialog, which) -> {
                setupButtonState(false);
                Toast.makeText(this, "Limited functionality के साथ app use कर सकते हैं", Toast.LENGTH_LONG).show();
            })
            .show();
    }
    
    private void showPermanentDenialDialog() {
        new AlertDialog.Builder(this)
            .setTitle("🚫 Permissions Permanently Denied")
            .setMessage("ऐसा लगता है कि कुछ permissions permanently deny हो गई हैं।\n\n" +
                       "Video editing के लिए ये permissions जरूरी हैं:\n" +
                       "📁 Storage - Videos access करने के लिए\n" +
                       "🎤 Microphone - Voice recording के लिए\n\n" +
                       "कृपया Settings में जाकर manually permissions enable करें।")
            .setPositiveButton("Settings खोलें", (dialog, which) -> {
                openAppSettings();
            })
            .setNegativeButton("बाद में करूंगा", (dialog, which) -> {
                setupButtonState(false);
                Toast.makeText(this, "Settings से permissions enable कर सकते हैं", Toast.LENGTH_LONG).show();
            })
            .setNeutralButton("Limited Mode में Continue", (dialog, which) -> {
                // Show what functionality will be limited
                showLimitedModeDialog();
            })
            .setCancelable(false)
            .show();
    }
    
    private void showLimitedModeDialog() {
        new AlertDialog.Builder(this)
            .setTitle("⚠️ Limited Mode")
            .setMessage("Permissions के बिना निम्नलिखित features available नहीं होंगे:\n\n" +
                       "❌ External videos access नहीं कर सकते\n" +
                       "❌ Voice-over record नहीं कर सकते\n" +
                       "❌ Final video save नहीं कर सकते\n\n" +
                       "क्या आप फिर भी continue करना चाहते हैं?")
            .setPositiveButton("हाँ, Continue करें", (dialog, which) -> {
                // Start with limited functionality
                setupButtonState(false);
                Toast.makeText(this, "Limited mode में app चला रहे हैं", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Settings खोलें", (dialog, which) -> {
                openAppSettings();
            })
            .show();
    }
    
    private void openAppSettings() {
        isFromSettings = true;
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        Uri uri = Uri.fromParts("package", getPackageName(), null);
        intent.setData(uri);
        
        try {
            startActivityForResult(intent, SETTINGS_REQUEST_CODE);
        } catch (Exception e) {
            Toast.makeText(this, "Settings नहीं खुल सके", Toast.LENGTH_SHORT).show();
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == SETTINGS_REQUEST_CODE) {
            // User returned from settings
            if (hasAllPermissions()) {
                Toast.makeText(this, "🎉 धन्यवाद! अब सभी permissions मिल गई हैं।", Toast.LENGTH_LONG).show();
                setupButtonState(true);
                startVideoEditor();
            } else {
                Toast.makeText(this, "अभी भी कुछ permissions missing हैं", Toast.LENGTH_LONG).show();
                setupButtonState(false);
            }
        }
    }
    
    private void setupButtonState(boolean hasPermissions) {
        if (hasPermissions) {
            btnStartEditing.setText("🚀 Start Video Editing");
            btnStartEditing.setEnabled(true);
            btnStartEditing.setAlpha(1.0f);
            btnStartEditing.setBackgroundResource(R.drawable.button_gradient);
        } else {
            btnStartEditing.setText("🔐 Grant Permissions to Continue");
            btnStartEditing.setEnabled(true);
            btnStartEditing.setAlpha(0.8f);
            btnStartEditing.setBackgroundResource(R.drawable.button_gray_gradient);
        }
    }
    
    private void startVideoEditor() {
        // Double check permissions before starting
        if (hasAllPermissions()) {
            Intent intent = new Intent(this, VideoEditorActivity.class);
            startActivity(intent);
        } else {
            Toast.makeText(this, "Permissions check failed", Toast.LENGTH_SHORT).show();
            checkPermissions();
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        
        // If coming back from settings, check permissions
        if (isFromSettings) {
            isFromSettings = false;
            checkPermissions();
        } else {
            // Normal resume, just check permissions
            checkPermissions();
        }
    }
    
    @Override
    protected void onRestart() {
        super.onRestart();
        // Check permissions when app restarts
        checkPermissions();
    }
    
    // Helper method to check Android version
    private boolean isAndroid11OrHigher() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R;
    }
    
    // Helper method to check if permission was denied permanently
    private boolean isPermissionPermanentlyDenied(String permission) {
        return !ActivityCompat.shouldShowRequestPermissionRationale(this, permission) 
               && ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED;
    }
    
    // Method to reset permission attempts (useful for testing)
    public void resetPermissionAttempts() {
        permissionAttempts = 0;
    }
}
