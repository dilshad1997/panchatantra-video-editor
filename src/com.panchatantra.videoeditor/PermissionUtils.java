package com.panchatantra.videoeditor;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.List;

public class PermissionUtils {
    
    public static final String[] VIDEO_EDITING_PERMISSIONS = {
        android.Manifest.permission.READ_EXTERNAL_STORAGE,
        android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
        android.Manifest.permission.RECORD_AUDIO
    };
    
    /**
     * Check if all required permissions are granted
     */
    public static boolean hasAllPermissions(Context context, String[] permissions) {
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }
    
    /**
     * Get list of missing permissions
     */
    public static List<String> getMissingPermissions(Context context, String[] permissions) {
        List<String> missingPermissions = new ArrayList<>();
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                missingPermissions.add(permission);
            }
        }
        return missingPermissions;
    }
    
    /**
     * Check if permission is permanently denied
     */
    public static boolean isPermissionPermanentlyDenied(Activity activity, String permission) {
        return !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) 
               && ContextCompat.checkSelfPermission(activity, permission) != PackageManager.PERMISSION_GRANTED;
    }
    
    /**
     * Get user-friendly permission name
     */
    public static String getPermissionName(String permission) {
        switch (permission) {
            case android.Manifest.permission.READ_EXTERNAL_STORAGE:
                return "Storage Read";
            case android.Manifest.permission.WRITE_EXTERNAL_STORAGE:
                return "Storage Write";
            case android.Manifest.permission.RECORD_AUDIO:
                return "Microphone";
            case android.Manifest.permission.CAMERA:
                return "Camera";
            default:
                return permission.substring(permission.lastIndexOf('.') + 1);
        }
    }
    
    /**
     * Get permission description
     */
    public static String getPermissionDescription(String permission) {
        switch (permission) {
            case android.Manifest.permission.READ_EXTERNAL_STORAGE:
                return "Videos और Audio files access करने के लिए";
            case android.Manifest.permission.WRITE_EXTERNAL_STORAGE:
                return "Final video save करने के लिए";
            case android.Manifest.permission.RECORD_AUDIO:
                return "Voice-over recording के लिए";
            case android.Manifest.permission.CAMERA:
                return "Video recording के लिए";
            default:
                return "App functionality के लिए";
        }
    }
}
