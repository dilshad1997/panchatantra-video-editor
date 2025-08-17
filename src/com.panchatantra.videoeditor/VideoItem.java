package com.panchatantra.videoeditor;

public class VideoItem {
    private long id;
    private String name;
    private String uri;
    private String path;
    private long duration;
    private long size;

    public VideoItem(long id, String name, String uri, String path, long duration, long size) {
        this.id = id;
        this.name = name;
        this.uri = uri;
        this.path = path;
        this.duration = duration;
        this.size = size;
    }

    // Getters
    public long getId() { return id; }
    public String getName() { return name; }
    public String getUri() { return uri; }
    public String getContentUri() { return uri; } // Added for compatibility with VideoSelectionActivity
    public String getPath() { return path; }
    public long getDuration() { return duration; }
    public long getSize() { return size; }

    // Setters
    public void setId(long id) { this.id = id; }
    public void setName(String name) { this.name = name; }
    public void setUri(String uri) { this.uri = uri; }
    public void setPath(String path) { this.path = path; }
    public void setDuration(long duration) { this.duration = duration; }
    public void setSize(long size) { this.size = size; }

    public String getFormattedDuration() {
        long seconds = duration / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    public String getFormattedSize() {
        if (size < 1024) return size + " B";
        else if (size < 1024 * 1024) return String.format("%.1f KB", size / 1024.0);
        else if (size < 1024 * 1024 * 1024) return String.format("%.1f MB", size / (1024.0 * 1024));
        else return String.format("%.1f GB", size / (1024.0 * 1024 * 1024));
    }
}