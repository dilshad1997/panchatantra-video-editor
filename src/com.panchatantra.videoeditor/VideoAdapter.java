package com.panchatantra.videoeditor;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.io.File;
import java.util.List;

public class VideoAdapter extends RecyclerView.Adapter<VideoAdapter.VideoViewHolder> {
    
    private List<String> videos;
    
    public VideoAdapter(List<String> videos) {
        this.videos = videos;
    }
    
    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_video, parent, false);
        return new VideoViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull VideoViewHolder holder, int position) {
        String videoPath = videos.get(position);
        File videoFile = new File(videoPath);
        
        holder.tvVideoName.setText("📹 Video " + (position + 1));
        holder.tvVideoPath.setText(videoFile.getName());
        holder.tvDuration.setText("⏱️ 15 seconds");
    }
    
    @Override
    public int getItemCount() {
        return videos.size();
    }
    
    static class VideoViewHolder extends RecyclerView.ViewHolder {
        TextView tvVideoName, tvVideoPath, tvDuration;
        
        public VideoViewHolder(@NonNull View itemView) {
            super(itemView);
            tvVideoName = itemView.findViewById(R.id.tvVideoName);
            tvVideoPath = itemView.findViewById(R.id.tvVideoPath);
            tvDuration = itemView.findViewById(R.id.tvDuration);
        }
    }
}
