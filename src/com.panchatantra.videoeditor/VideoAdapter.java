package com.panchatantra.videoeditor;

import android.graphics.Bitmap;
import android.media.ThumbnailUtils;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class VideoAdapter extends RecyclerView.Adapter<VideoAdapter.VideoViewHolder> {

    private List<VideoItem> videoList;
    private OnVideoClickListener listener;

    public interface OnVideoClickListener {
        void onVideoClick(VideoItem videoItem);
    }

    public VideoAdapter(List<VideoItem> videoList, OnVideoClickListener listener) {
        this.videoList = videoList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_video, parent, false);
        return new VideoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoViewHolder holder, int position) {
        VideoItem videoItem = videoList.get(position);
        holder.bind(videoItem);
    }

    @Override
public int getItemCount() {
    return Math.min(videoList.size(), 4); // maximum 4 hi show karega
}

    class VideoViewHolder extends RecyclerView.ViewHolder {
        private ImageView thumbnailImageView;
        private TextView nameTextView;
        private TextView durationTextView;
        private TextView sizeTextView;

        public VideoViewHolder(@NonNull View itemView) {
            super(itemView);
            thumbnailImageView = itemView.findViewById(R.id.thumbnailImageView);
            nameTextView = itemView.findViewById(R.id.nameTextView);
            durationTextView = itemView.findViewById(R.id.durationTextView);
            sizeTextView = itemView.findViewById(R.id.sizeTextView);

            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (position != RecyclerView.NO_POSITION && listener != null) {
                    listener.onVideoClick(videoList.get(position));
                }
            });
        }

        public void bind(VideoItem videoItem) {
            nameTextView.setText(videoItem.getName());
            durationTextView.setText(videoItem.getFormattedDuration());
            sizeTextView.setText(videoItem.getFormattedSize());

            // Load video thumbnail
            try {
                Bitmap thumbnail = ThumbnailUtils.createVideoThumbnail(
                        videoItem.getPath(),
                        MediaStore.Images.Thumbnails.MINI_KIND);
                if (thumbnail != null) {
                    thumbnailImageView.setImageBitmap(thumbnail);
                } else {
                    thumbnailImageView.setImageResource(R.drawable.ic_video_placeholder);
                }
            } catch (Exception e) {
                thumbnailImageView.setImageResource(R.drawable.ic_video_placeholder);
            }
        }
    }
}