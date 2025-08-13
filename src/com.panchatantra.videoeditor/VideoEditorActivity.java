package com.panchatantra.videoeditor;

import android.content.Intent;
import android.database.Cursor;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class VideoEditorActivity extends AppCompatActivity {
    
    private static final int PICK_VIDEOS_REQUEST = 1;
    private static final int PICK_AUDIO_REQUEST = 2;
    
    private RecyclerView recyclerViewVideos;
    private Button btnSelectVideos, btnSelectAudio, btnMergeVideos, btnAddVoiceOver;
    private TextView tvStatus;
    private ProgressBar progressBar;
    
    private VideoAdapter videoAdapter;
    private List<String> selectedVideos = new ArrayList<>();
    private String selectedAudio = "";
    private String outputPath;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_editor);
        
        initViews();
        setupRecyclerView();
        
        // Create output directory
        File outputDir = new File(getExternalFilesDir(null), "PanchatantraVideos");
        if (!outputDir.exists()) {
            outputDir.mkdirs();
        }
        outputPath = outputDir.getAbsolutePath() + "/merged_video_" + System.currentTimeMillis() + ".mp4";
    }
    
    private void initViews() {
        recyclerViewVideos = findViewById(R.id.recyclerViewVideos);
        btnSelectVideos = findViewById(R.id.btnSelectVideos);
        btnSelectAudio = findViewById(R.id.btnSelectAudio);
        btnMergeVideos = findViewById(R.id.btnMergeVideos);
        btnAddVoiceOver = findViewById(R.id.btnAddVoiceOver);
        tvStatus = findViewById(R.id.tvStatus);
        progressBar = findViewById(R.id.progressBar);
        
        btnSelectVideos.setOnClickListener(v -> selectVideos());
        btnSelectAudio.setOnClickListener(v -> selectAudio());
        btnMergeVideos.setOnClickListener(v -> mergeVideos());
        btnAddVoiceOver.setOnClickListener(v -> addVoiceOver());
    }
    
    private void setupRecyclerView() {
        videoAdapter = new VideoAdapter(selectedVideos);
        recyclerViewVideos.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewVideos.setAdapter(videoAdapter);
    }
    
    private void selectVideos() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(Intent.createChooser(intent, "Select 4 Videos"), PICK_VIDEOS_REQUEST);
    }
    
    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        startActivityForResult(Intent.createChooser(intent, "Select Audio"), PICK_AUDIO_REQUEST);
    }
    
    private void addVoiceOver() {
        Intent intent = new Intent(this, VoiceOverActivity.class);
        intent.putExtra("video_path", outputPath);
        startActivity(intent);
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (resultCode == RESULT_OK && data != null) {
            switch (requestCode) {
                case PICK_VIDEOS_REQUEST:
                    handleVideoSelection(data);
                    break;
                case PICK_AUDIO_REQUEST:
                    handleAudioSelection(data);
                    break;
            }
        }
    }
    
    private void handleVideoSelection(Intent data) {
        selectedVideos.clear();
        
        if (data.getClipData() != null) {
            // Multiple videos selected
            int count = Math.min(data.getClipData().getItemCount(), 4); // Limit to 4 videos
            for (int i = 0; i < count; i++) {
                Uri videoUri = data.getClipData().getItemAt(i).getUri();
                String videoPath = getRealPathFromUri(videoUri);
                if (videoPath != null) {
                    selectedVideos.add(videoPath);
                }
            }
        } else if (data.getData() != null) {
            // Single video selected
            Uri videoUri = data.getData();
            String videoPath = getRealPathFromUri(videoUri);
            if (videoPath != null) {
                selectedVideos.add(videoPath);
            }
        }
        
        videoAdapter.notifyDataSetChanged();
        tvStatus.setText("Selected " + selectedVideos.size() + " videos");
        
        if (selectedVideos.size() == 4) {
            btnMergeVideos.setEnabled(true);
        }
    }
    
    private void handleAudioSelection(Intent data) {
        Uri audioUri = data.getData();
        selectedAudio = getRealPathFromUri(audioUri);
        if (selectedAudio != null) {
            tvStatus.setText("Audio selected: " + new File(selectedAudio).getName());
        }
    }
    
    private String getRealPathFromUri(Uri uri) {
        String[] projection = {MediaStore.MediaColumns.DATA};
        Cursor cursor = getContentResolver().query(uri, projection, null, null, null);
        if (cursor != null) {
            int column_index = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA);
            cursor.moveToFirst();
            String path = cursor.getString(column_index);
            cursor.close();
            return path;
        }
        return null;
    }
    
    private void mergeVideos() {
        if (selectedVideos.size() < 2) {
            Toast.makeText(this, "Please select at least 2 videos", Toast.LENGTH_SHORT).show();
            return;
        }
        
        new VideoMergeTask().execute();
    }
    
    private class VideoMergeTask extends AsyncTask<Void, Integer, Boolean> {
        
        @Override
        protected void onPreExecute() {
            progressBar.setVisibility(View.VISIBLE);
            btnMergeVideos.setEnabled(false);
            tvStatus.setText("Merging videos...");
        }
        
        @Override
        protected Boolean doInBackground(Void... voids) {
            try {
                return mergeVideoFiles();
            } catch (IOException e) {
                e.printStackTrace();
                return false;
            }
        }
        
        @Override
        protected void onProgressUpdate(Integer... progress) {
            progressBar.setProgress(progress[0]);
            tvStatus.setText("Merging progress: " + progress[0] + "%");
        }
        
        @Override
        protected void onPostExecute(Boolean success) {
            progressBar.setVisibility(View.GONE);
            btnMergeVideos.setEnabled(true);
            
            if (success) {
                tvStatus.setText("Videos merged successfully!\nOutput: " + outputPath);
                btnAddVoiceOver.setEnabled(true);
                Toast.makeText(VideoEditorActivity.this, "Video merged successfully!", Toast.LENGTH_LONG).show();
            } else {
                tvStatus.setText("Failed to merge videos");
                Toast.makeText(VideoEditorActivity.this, "Failed to merge videos", Toast.LENGTH_SHORT).show();
            }
        }
        
        private boolean mergeVideoFiles() throws IOException {
            MediaMuxer muxer = new MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            
            List<MediaExtractor> extractors = new ArrayList<>();
            List<Integer> videoTracks = new ArrayList<>();
            int outputVideoTrack = -1;
            int outputAudioTrack = -1;
            
            try {
                // Setup extractors for all videos
                for (String videoPath : selectedVideos) {
                    MediaExtractor extractor = new MediaExtractor();
                    extractor.setDataSource(videoPath);
                    extractors.add(extractor);
                    
                    // Find video track
                    for (int i = 0; i < extractor.getTrackCount(); i++) {
                        MediaFormat format = extractor.getTrackFormat(i);
                        String mime = format.getString(MediaFormat.KEY_MIME);
                        
                        if (mime.startsWith("video/")) {
                            if (outputVideoTrack == -1) {
                                outputVideoTrack = muxer.addTrack(format);
                            }
                            videoTracks.add(i);
                            extractor.selectTrack(i);
                            break;
                        }
                    }
                }
                
                // Add audio track if available
                if (!selectedAudio.isEmpty()) {
                    MediaExtractor audioExtractor = new MediaExtractor();
                    audioExtractor.setDataSource(selectedAudio);
                    
                    for (int i = 0; i < audioExtractor.getTrackCount(); i++) {
                        MediaFormat format = audioExtractor.getTrackFormat(i);
                        String mime = format.getString(MediaFormat.KEY_MIME);
                        
                        if (mime.startsWith("audio/")) {
                            outputAudioTrack = muxer.addTrack(format);
                            audioExtractor.selectTrack(i);
                            extractors.add(audioExtractor);
                            break;
                        }
                    }
                }
                
                muxer.start();
                
                // Write video data
                ByteBuffer buffer = ByteBuffer.allocate(1024 * 1024);
                MediaExtractor.SampleInfo info = new MediaExtractor.SampleInfo();
                long videoDuration = 0;
                
                for (int i = 0; i < selectedVideos.size(); i++) {
                    MediaExtractor extractor = extractors.get(i);
                    extractor.selectTrack(videoTracks.get(i));
                    
                    while (true) {
                        int sampleSize = extractor.readSampleData(buffer, 0);
                        if (sampleSize < 0) break;
                        
                        info.size = sampleSize;
                        info.presentationTimeUs = extractor.getSampleTime() + videoDuration;
                        info.flags = extractor.getSampleFlags();
                        
                        muxer.writeSampleData(outputVideoTrack, buffer, info);
                        extractor.advance();
                        
                        // Update progress
                        int progress = (i * 100 + (int)(extractor.getSampleTime() * 100 / getVideoDuration(selectedVideos.get(i)))) / selectedVideos.size();
                        publishProgress(progress);
                    }
                    
                    videoDuration += getVideoDuration(selectedVideos.get(i));
                }
                
                // Write audio data if available
                if (outputAudioTrack != -1 && extractors.size() > selectedVideos.size()) {
                    MediaExtractor audioExtractor = extractors.get(extractors.size() - 1);
                    
                    while (true) {
                        int sampleSize = audioExtractor.readSampleData(buffer, 0);
                        if (sampleSize < 0) break;
                        
                        info.size = sampleSize;
                        info.presentationTimeUs = audioExtractor.getSampleTime();
                        info.flags = audioExtractor.getSampleFlags();
                        
                        muxer.writeSampleData(outputAudioTrack, buffer, info);
                        audioExtractor.advance();
                    }
                }
                
                return true;
                
            } catch (Exception e) {
                e.printStackTrace();
                return false;
            } finally {
                // Cleanup
                for (MediaExtractor extractor : extractors) {
                    extractor.release();
                }
                muxer.stop();
                muxer.release();
            }
        }
        
        private long getVideoDuration(String videoPath) {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            try {
                retriever.setDataSource(videoPath);
                String time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                return Long.parseLong(time) * 1000; // Convert to microseconds
            } catch (Exception e) {
                return 15000000; // Default 15 seconds in microseconds
            } finally {
                retriever.release();
            }
        }
    }
}
