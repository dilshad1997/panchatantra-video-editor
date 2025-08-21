package com.panchatantra.videoeditor.utils;

import android.content.Context;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.util.Log;
import java.io.File;

public class VideoUtils {

    private static final String TAG = "VideoUtils";

    // 🔧 FAST: Quick video info retrieval
    public static class VideoInfo {
        public long duration;
        public int width;
        public int height;
        public int rotation;
        public String format;
        public long fileSize;
        public boolean isValid;

        public VideoInfo() {
            isValid = false;
        }
    }

    public static VideoInfo getVideoInfo(Context context, String videoPath) {
        VideoInfo info = new VideoInfo();
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            if (videoPath.startsWith("content://")) {
                retriever.setDataSource(context, Uri.parse(videoPath));
            } else {
                String filePath = videoPath.startsWith("file://") ? 
                    videoPath.substring(7) : videoPath;
                retriever.setDataSource(filePath);
                // Get file size for file paths
                File file = new File(filePath);
                if (file.exists()) {
                    info.fileSize = file.length();
                }
            }

            // Extract metadata
            String durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            String widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            String heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            String rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            String mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE);

            if (durationStr != null) info.duration = Long.parseLong(durationStr);
            if (widthStr != null) info.width = Integer.parseInt(widthStr);
            if (heightStr != null) info.height = Integer.parseInt(heightStr);
            if (rotationStr != null) info.rotation = Integer.parseInt(rotationStr);
            info.format = mimeType;
            info.isValid = info.duration > 0 && info.width > 0 && info.height > 0;
        } catch (Exception e) {
            Log.e(TAG, "Error getting video info: " + e.getMessage(), e);
        } finally {
            try {
                retriever.release();
            } catch (Exception e) {
                Log.w(TAG, "Error releasing retriever: " + e.getMessage());
            }
        }
        return info;
    }

    // 🔧 FAST: Check if video needs rotation correction
    public static int getOptimalRotation(Context context, String videoPath) {
        try {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            if (videoPath.startsWith("content://")) {
                retriever.setDataSource(context, Uri.parse(videoPath));
            } else {
                String filePath = videoPath.startsWith("file://") ? 
                    videoPath.substring(7) : videoPath;
                retriever.setDataSource(filePath);
            }

            String rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            int rotation = 0;
            if (rotationStr != null) {
                rotation = Integer.parseInt(rotationStr);
                // Correct common rotation issues
                if (rotation == 270) rotation = -90;
            }

            retriever.release();
            return -rotation; // Return opposite to correct
        } catch (Exception e) {
            Log.e(TAG, "Error getting optimal rotation: " + e.getMessage(), e);
            return 0;
        }
    }

    // 🔧 UTILITY: Format time for display
    public static String formatTime(long milliseconds) {
        if (milliseconds <= 0) return "00:00";
        int totalSeconds = (int) (milliseconds / 1000);
        int hours = totalSeconds / 3600;
        int minutes = (totalSeconds % 3600) / 60;
        int seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format("%02d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format("%02d:%02d", minutes, seconds);
        }
    }

    // 🔧 UTILITY: Get human readable file size
    public static String formatFileSize(long bytes) {
        if (bytes <= 0) return "0 B";
        String[] units = {"B", "KB", "MB", "GB"};
        int digitGroups = (int) (Math.log10(bytes) / Math.log10(1024));
        return String.format("%.1f %s", 
            bytes / Math.pow(1024, digitGroups), 
            units[digitGroups]);
    }

    // 🔧 NEW: Check if video format is supported for chroma key
    public static boolean isVideoFormatSupported(Context context, String videoPath) {
        VideoInfo info = getVideoInfo(context, videoPath);
        if (!info.isValid) {
            Log.w(TAG, "Video is not valid: " + videoPath);
            return false;
        }
        
        // Check format support
        if (info.format != null) {
            String format = info.format.toLowerCase();
            boolean isSupported = format.contains("mp4") || 
                                format.contains("h264") || 
                                format.contains("avc") || 
                                format.contains("video/mp4") ||
                                format.contains("video/avc");
            
            Log.d(TAG, "Format check - Video: " + videoPath + ", Format: " + info.format + ", Supported: " + isSupported);
            return isSupported;
        }
        
        Log.w(TAG, "No format information available for: " + videoPath);
        return true; // Allow if no format info (assume supported)
    }

    // 🔧 NEW: Check if video has valid duration
    public static boolean hasValidDuration(Context context, String videoPath) {
        VideoInfo info = getVideoInfo(context, videoPath);
        boolean hasValidDuration = info.duration > 1000; // At least 1 second
        Log.d(TAG, "Duration check - Video: " + videoPath + ", Duration: " + info.duration + "ms, Valid: " + hasValidDuration);
        return hasValidDuration;
    }

    // 🔧 NEW: Comprehensive video validation for chroma key
    public static boolean validateVideoForChromaKey(Context context, String videoPath) {
        Log.d(TAG, "Validating video for chroma key: " + videoPath);
        
        if (videoPath == null || videoPath.isEmpty()) {
            Log.e(TAG, "Video path is null or empty");
            return false;
        }

        try {
            VideoInfo info = getVideoInfo(context, videoPath);
            
            // Basic validity check
            if (!info.isValid) {
                Log.e(TAG, "Video is not valid - Duration: " + info.duration + ", Width: " + info.width + ", Height: " + info.height);
                return false;
            }

            // Duration check (minimum 1 second)
            if (info.duration < 1000) {
                Log.e(TAG, "Video too short: " + info.duration + "ms");
                return false;
            }

            // Resolution check (minimum 144p)
            if (info.width < 256 || info.height < 144) {
                Log.e(TAG, "Video resolution too low: " + info.width + "x" + info.height);
                return false;
            }

            // Format support check
            if (info.format != null) {
                String format = info.format.toLowerCase();
                boolean formatSupported = format.contains("mp4") || 
                                        format.contains("h264") || 
                                        format.contains("avc") || 
                                        format.contains("video/mp4") ||
                                        format.contains("video/avc");
                
                if (!formatSupported) {
                    Log.e(TAG, "Unsupported video format: " + info.format);
                    return false;
                }
            }

            Log.d(TAG, "✅ Video validation successful - " + 
                "Duration: " + info.duration + "ms, " +
                "Resolution: " + info.width + "x" + info.height + ", " +
                "Format: " + info.format);
            
            return true;

        } catch (Exception e) {
            Log.e(TAG, "Error validating video: " + e.getMessage(), e);
            return false;
        }
    }

    // 🔧 NEW: Quick format check without full metadata retrieval
    public static boolean isMP4Format(String videoPath) {
        if (videoPath == null) return false;
        String path = videoPath.toLowerCase();
        return path.endsWith(".mp4") || path.contains("video/mp4") || path.contains("mp4");
    }

    // 🔧 NEW: Get video codec information
    public static String getVideoCodec(Context context, String videoPath) {
        try {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            if (videoPath.startsWith("content://")) {
                retriever.setDataSource(context, Uri.parse(videoPath));
            } else {
                String filePath = videoPath.startsWith("file://") ? 
                    videoPath.substring(7) : videoPath;
                retriever.setDataSource(filePath);
            }
            
            String mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE);
            retriever.release();
            return mimeType != null ? mimeType : "unknown";
            
        } catch (Exception e) {
            Log.e(TAG, "Error getting video codec: " + e.getMessage(), e);
            return "unknown";
        }
    }

    // 🔧 NEW: Check if both videos are compatible for chroma key
    public static boolean areVideosCompatibleForChromaKey(Context context, String mainVideoPath, String greenVideoPath) {
        Log.d(TAG, "Checking compatibility between videos for chroma key");
        
        VideoInfo mainInfo = getVideoInfo(context, mainVideoPath);
        VideoInfo greenInfo = getVideoInfo(context, greenVideoPath);
        
        if (!mainInfo.isValid || !greenInfo.isValid) {
            Log.e(TAG, "One or both videos are invalid");
            return false;
        }
        
        // Check if both have reasonable duration
        if (mainInfo.duration < 1000 || greenInfo.duration < 1000) {
            Log.e(TAG, "One or both videos are too short");
            return false;
        }
        
        // Check format compatibility
        boolean mainSupported = isVideoFormatSupported(context, mainVideoPath);
        boolean greenSupported = isVideoFormatSupported(context, greenVideoPath);
        
        if (!mainSupported || !greenSupported) {
            Log.e(TAG, "One or both video formats are not supported for chroma key");
            return false;
        }
        
        Log.d(TAG, "✅ Videos are compatible for chroma key processing");
        return true;
    }
}
