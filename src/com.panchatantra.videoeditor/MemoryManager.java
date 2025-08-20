package com.panchatantra.videoeditor.utils;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.widget.ImageView;
import android.widget.LinearLayout;

public class MemoryManager {
    private static final String TAG = "MemoryManager";
    
    // 🔧 MEMORY: Clean up thumbnails safely
    public static void cleanupThumbnails(LinearLayout thumbnailContainer) {
        if (thumbnailContainer == null) return;
        
        try {
            for (int i = 0; i < thumbnailContainer.getChildCount(); i++) {
                android.view.View view = thumbnailContainer.getChildAt(i);
                if (view instanceof ImageView) {
                    ImageView imageView = (ImageView) view;
                    Drawable drawable = imageView.getDrawable();
                    
                    if (drawable instanceof BitmapDrawable) {
                        Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
                        if (bitmap != null && !bitmap.isRecycled()) {
                            bitmap.recycle();
                            Log.d(TAG, "Recycled thumbnail bitmap");
                        }
                    }
                    imageView.setImageDrawable(null);
                }
            }
            thumbnailContainer.removeAllViews();
            Log.d(TAG, "Thumbnails cleanup completed");
        } catch (Exception e) {
            Log.e(TAG, "Error cleaning up thumbnails: " + e.getMessage(), e);
        }
    }
    
    // 🔧 MEMORY: Get memory info
    public static void logMemoryStatus(Context context) {
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            
            long availableMB = mi.availMem / (1024 * 1024);
            long totalMB = mi.totalMem / (1024 * 1024);
            long usedMB = totalMB - availableMB;
            
            Log.d(TAG, String.format("Memory Status - Used: %d MB, Available: %d MB, Total: %d MB", 
                usedMB, availableMB, totalMB));
            
            if (mi.lowMemory) {
                Log.w(TAG, "⚠️ LOW MEMORY WARNING - Available: " + availableMB + " MB");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting memory status: " + e.getMessage(), e);
        }
    }
    
    // 🔧 MEMORY: Force garbage collection if needed
    public static void requestGarbageCollection() {
        try {
            System.gc();
            Log.d(TAG, "Garbage collection requested");
        } catch (Exception e) {
            Log.e(TAG, "Error requesting garbage collection: " + e.getMessage(), e);
        }
    }
}
