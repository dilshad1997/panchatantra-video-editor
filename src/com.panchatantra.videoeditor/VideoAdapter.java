package com.panchatantra.videoeditor;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.io.File;
import java.util.List;

public class VideoAdapter extends RecyclerView.Adapter<VideoAdapter.VideoViewHolder> {
    
    private List<String> videoPaths;
    private OnVideoClickListener clickListener;
    private float zoomLevel = 1.0f;
    private int selectedPosition = -1;

    public interface OnVideoClickListener {
        void onVideoClick(int position);
    }

    public VideoAdapter(List<String> videoPaths, OnVideoClickListener listener) {
        this.videoPaths = videoPaths;
        this.clickListener = listener;
    }

    public VideoAdapter(List<String> videoPaths) {
        this.videoPaths = videoPaths;
    }

    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_video_timeline, parent, false);
        return new VideoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoViewHolder holder, int position) {
        String videoPath = videoPaths.get(position);
        File videoFile = new File(videoPath);
        
        // Set video name
        holder.tvVideoName.setText("Video " + (position + 1));
        holder.tvFileName.setText(videoFile.getName());
        
        // Set thumbnail
        loadVideoThumbnail(videoPath, holder.ivThumbnail);
        
        // Apply zoom level
        ViewGroup.LayoutParams layoutParams = holder.itemView.getLayoutParams();
        layoutParams.width = (int) (120 * zoomLevel); // Base width 120dp
        holder.itemView.setLayoutParams(layoutParams);
        
        // Highlight selected video
        if (position == selectedPosition) {
            holder.itemView.setBackgroundColor(0xFF4CAF50); // Green highlight
            holder.tvVideoName.setTextColor(0xFFFFFFFF);
        } else {
            holder.itemView.setBackgroundColor(0xFF2a2a2a); // Default background
            holder.tvVideoName.setTextColor(0xFFCCCCCC);
        }
        
        // Handle click
        holder.itemView.setOnClickListener(v -> {
            int previousSelected = selectedPosition;
            selectedPosition = position;
            
            // Notify changes for highlighting
            if (previousSelected != -1) {
                notifyItemChanged(previousSelected);
            }
            notifyItemChanged(position);
            
            if (clickListener != null) {
                clickListener.onVideoClick(position);
            }
        });
        
        // Get video duration
        getVideoDuration(videoPath, holder.tvDuration);
    }

    @Override
    public int getItemCount() {
        return videoPaths.size();
    }

    public void setZoomLevel(float zoomLevel) {
        this.zoomLevel = zoomLevel;
    }

    public float getZoomLevel() {
        return zoomLevel;
    }

    private void loadVideoThumbnail(String videoPath, ImageView imageView) {
        try {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            retriever.setDataSource(videoPath);
            
            // Get thumbnail at 1 second
            Bitmap bitmap = retriever.getFrameAtTime(1000000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
            } else {
                // Set default video icon
                imageView.setImageResource(android.R.drawable.ic_media_play);
            }
            
            retriever.release();
        } catch (Exception e) {
            e.printStackTrace();
            // Set default video icon on error
            imageView.setImageResource(android.R.drawable.ic_media_play);
        }
    }

    private void getVideoDuration(String videoPath, TextView textView) {
        try {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            retriever.setDataSource(videoPath);
            
            String duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (duration != null) {
                long durationMs = Long.parseLong(duration);
                long seconds = durationMs / 1000;
                long minutes = seconds / 60;
                seconds = seconds % 60;
                
                textView.setText(String.format("%02d:%02d", minutes, seconds));
            } else {
                textView.setText("00:00");
            }
            
            retriever.release();
        } catch (Exception e) {
            e.printStackTrace();
            textView.setText("00:00");
        }
    }

    static class VideoViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumbnail;
        TextView tvVideoName;
        TextView tvFileName;
        TextView tvDuration;

        public VideoViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumbnail = itemView.findViewById(R.id.ivThumbnail);
            tvVideoName = itemView.findViewById(R.id.tvVideoName);
            tvFileName = itemView.findViewById(R.id.tvFileName);
            tvDuration = itemView.findViewById(R.id.tvDuration);
        }
    }
}