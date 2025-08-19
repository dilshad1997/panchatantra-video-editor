package com.panchatantra.videoeditor.fragments;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.SurfaceTexture;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.util.Log;
import android.view.Surface;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.panchatantra.videoeditor.MainActivity;
import com.panchatantra.videoeditor.R;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Real-time preview with MediaCodec -> SurfaceTexture -> OpenGL (pass-through shader)
 * Fast export (no re-encode) with MediaExtractor + MediaMuxer within [startUs, endUs]
 */
public class TrimActivity extends BaseEditActivity {

    // UI
    private GLSurfaceView glView;
    private SeekBar seekBarStart, seekBarEnd;
    private TextView tvStartTime, tvEndTime, tvDuration;
    private Button btnApply, btnReset;
    private ImageButton btnBack, btnPlayPause;

    // State
    private String videoPath;
    private int videoDurationMs = 0;
    private int startTimeMs = 0;
    private int endTimeMs = 0;
    private boolean isPlaying = false;
    private boolean isProcessing = false;
    private ProgressDialog progressDialog;

    // Media / GL
    private SurfaceCodecPlayer codecPlayer;
    private String previewTempCopy; // if we copied content://

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private static final String TAG = "TrimActivity";

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_trim; // <-- use a layout having GLSurfaceView instead of VideoView
    }

    @Override
    protected void initSpecificViews() {
        glView = findViewById(R.id.glSurfaceView);
        seekBarStart = findViewById(R.id.seekBarStart);
        seekBarEnd = findViewById(R.id.seekBarEnd);
        tvStartTime = findViewById(R.id.tvStartTime);
        tvEndTime = findViewById(R.id.tvEndTime);
        tvDuration = findViewById(R.id.tvDuration);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnBack = findViewById(R.id.btnBack);
        btnPlayPause = findViewById(R.id.btnPlayPause);

        // Get path similar to FlipActivity
        Intent intent = getIntent();
        videoPath = intent.getStringExtra(MainActivity.EXTRA_VIDEO_PATH);
        if (videoPath == null) {
            showToast("No video selected");
            finish();
            return;
        }

        // GL setup
        glView.setEGLContextClientVersion(2);
        codecPlayer = new SurfaceCodecPlayer();
        glView.setRenderer(codecPlayer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY); // we’ll requestRender() from decoder callback

        setupSeekBars();
    }

    @Override
    protected void onVideoPrepared() {
        // Not used here (VideoView path), but BaseEditActivity calls it after setupVideo()
    }
    
    
    private void setIsVideoReady(boolean ready) {
    // yaha par aap UI update kar sakte ho, jaise play button enable karna
    // ya Toast show karna
    if (ready) {
        Toast.makeText(this, "Video Ready for Trimming!", Toast.LENGTH_SHORT).show();
    }
}
    
    

    @Override
    protected void setupSpecificListeners() {
        btnBack.setOnClickListener(v -> onBackPressed());
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnReset.setOnClickListener(v -> resetTrim());
        btnApply.setOnClickListener(v -> { if (!isProcessing) applyChanges(); });
    }

    @Override
    protected void onResume() {
        super.onResume();
        glView.onResume();
        // Prepare decoder after surface becomes available
        glView.queueEvent(() -> {
            if (!codecPlayer.isPrepared) {
                prepareDecoderAndDuration();
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        pausePlaybackInternal();
        glView.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releasePlayer();
        if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
        if (previewTempCopy != null) {
            File f = new File(previewTempCopy);
            if (f.exists()) f.delete();
        }
        bg.shutdownNow();
    }

    private void setupSeekBars() {
        seekBarStart.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                startTimeMs = Math.min(progress, endTimeMs);
                updateTimeLabels();
                seekTo(startTimeMs);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekBarEnd.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                endTimeMs = Math.max(progress, startTimeMs);
                updateTimeLabels();
                if (codecPlayer != null) codecPlayer.setLoopWindowUs(msToUs(startTimeMs), msToUs(endTimeMs));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void updateTimeLabels() {
        tvStartTime.setText("Start: " + formatTime(startTimeMs));
        tvEndTime.setText("End: " + formatTime(endTimeMs));
        tvDuration.setText("Duration: " + formatTime(Math.max(0, endTimeMs - startTimeMs)));
    }

    private String formatTime(int ms) {
        int seconds = ms / 1000;
        int minutes = seconds / 60;
        seconds %= 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    protected void togglePlayPause() {
        if (isPlaying) {
            pausePlaybackInternal();
        } else {
            startPlaybackInternal();
        }
    }

    private void startPlaybackInternal() {
        if (codecPlayer == null || !codecPlayer.isPrepared) return;
        codecPlayer.play();
        isPlaying = true;
        btnPlayPause.setImageResource(R.drawable.ic_pause);
    }

    private void pausePlaybackInternal() {
        if (codecPlayer == null) return;
        codecPlayer.pause();
        isPlaying = false;
        btnPlayPause.setImageResource(R.drawable.ic_play_arrow);
    }

    private void resetTrim() {
        startTimeMs = 0;
        endTimeMs = videoDurationMs;
        seekBarStart.setProgress(startTimeMs);
        seekBarEnd.setProgress(endTimeMs);
        updateTimeLabels();
        if (codecPlayer != null) {
            codecPlayer.setLoopWindowUs(0, msToUs(endTimeMs));
            seekTo(0);
        }
    }

    private void seekTo(int ms) {
        if (codecPlayer != null && codecPlayer.isPrepared) {
            codecPlayer.seekTo(msToUs(ms));
        }
    }

    private void prepareDecoderAndDuration() {
        // Handle content:// like FlipActivity
        String sourcePath = videoPath;
        if (videoPath.startsWith("content://")) {
            String tmp = copyVideoToInternalStorage(videoPath);
            if (tmp == null) {
                uiHandler.post(() -> {
                    showToast("Failed to prepare video");
                    finish();
                });
                return;
            }
            previewTempCopy = tmp;
            sourcePath = tmp;
        }

        final String finalSourcePath = sourcePath;
        bg.execute(() -> {
            try {
                int durationMs = readDurationMs(finalSourcePath);
                if (durationMs <= 0) throw new IOException("Invalid duration");

                videoDurationMs = durationMs;
                startTimeMs = 0;
                endTimeMs = videoDurationMs;

                uiHandler.post(() -> {
                    seekBarStart.setMax(videoDurationMs);
                    seekBarEnd.setMax(videoDurationMs);
                    seekBarEnd.setProgress(videoDurationMs);
                    updateTimeLabels();
                });

                codecPlayer.prepare(finalSourcePath, () -> glView.requestRender());
                codecPlayer.setLoopWindowUs(0, msToUs(videoDurationMs));

                uiHandler.post(() -> {
                    setIsVideoReady(true);
                    startPlaybackInternal();
                });

            } catch (Exception e) {
                Log.e(TAG, "prepareDecoder failed", e);
                uiHandler.post(() -> {
                    showToast("Error: " + e.getMessage());
                    finish();
                });
            }
        });
    }

    private int readDurationMs(String path) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        ex.setDataSource(path);
        int durationUs = 0;
        for (int i = 0; i < ex.getTrackCount(); i++) {
            MediaFormat f = ex.getTrackFormat(i);
            if (f.containsKey(MediaFormat.KEY_DURATION)) {
                durationUs = Math.max(durationUs, (int) (f.getLong(MediaFormat.KEY_DURATION)));
            }
        }
        ex.release();
        return durationUs / 1000;
    }

    private static long msToUs(int ms) { return ms * 1000L; }

    @Override
    protected void applyRealTimePreview() {
        // With MediaCodec+GL we already render live inside [start,end] by loop window
        if (codecPlayer != null) {
            codecPlayer.setLoopWindowUs(msToUs(startTimeMs), msToUs(endTimeMs));
            seekTo(startTimeMs);
            showToast("Preview window: " + formatTime(startTimeMs) + " → " + formatTime(endTimeMs));
        }
    }

    @Override
    protected void applyChanges() {
        if (isProcessing) {
            showToast("Please wait…");
            return;
        }
        if (startTimeMs >= endTimeMs) {
            showToast("Invalid range");
            return;
        }

        isProcessing = true;
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Trimming (no re-encode)...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        final String src = (previewTempCopy != null) ? previewTempCopy : videoPath;
        final String outPath = generateOutputPath("trim_mc");

        final long startUs = msToUs(startTimeMs);
        final long endUs = msToUs(endTimeMs);

        bg.execute(() -> {
            boolean ok = fastTrimNoReencode(src, outPath, startUs, endUs);
            uiHandler.post(() -> {
                if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                isProcessing = false;

                if (ok) {
                    File f = new File(outPath);
                    if (f.exists() && f.length() > 0) {
                        showToast("Trim done!");
                        returnResult(outPath);
                    } else {
                        showToast("Output not created");
                    }
                } else {
                    showToast("Trim failed");
                }
            });
        });
    }

    private void releasePlayer() {
        if (codecPlayer != null) {
            codecPlayer.release();
            codecPlayer = null;
        }
    }

    /**
     * Fast trim using MediaExtractor + MediaMuxer (no re-encode).
     * Cuts from nearest sync frame <= startUs until endUs.
     */
    private boolean fastTrimNoReencode(String input, String output, long startUs, long endUs) {
        MediaExtractor extractor = new MediaExtractor();
        MediaMuxer muxer = null;
        try {
            extractor.setDataSource(input);

            int videoTrack = -1, audioTrack = -1;
            MediaFormat videoFormat = null, audioFormat = null;

            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat fmt = extractor.getTrackFormat(i);
                String mime = fmt.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (mime.startsWith("video/")) {
                    videoTrack = i; videoFormat = fmt;
                } else if (mime.startsWith("audio/")) {
                    audioTrack = i; audioFormat = fmt;
                }
            }

            if (videoTrack == -1 && audioTrack == -1) throw new IOException("No tracks found");

            muxer = new MediaMuxer(output, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

            int outVideoTrack = -1, outAudioTrack = -1;
            if (videoTrack != -1) outVideoTrack = muxer.addTrack(videoFormat);
            if (audioTrack != -1) outAudioTrack = muxer.addTrack(audioFormat);

            muxer.start();

            // Write video
            if (videoTrack != -1) {
                extractor.selectTrack(videoTrack);
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);

                ByteBuffer buffer = ByteBuffer.allocate(1024 * 1024);
                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

                while (true) {
                    info.offset = 0;
                    info.size = extractor.readSampleData(buffer, 0);
                    if (info.size < 0) break;

                    long sampleTime = extractor.getSampleTime();
                    if (sampleTime > endUs) break;

                    info.presentationTimeUs = sampleTime;
                    info.flags = extractor.getSampleFlags();
                    muxer.writeSampleData(outVideoTrack, buffer, info);

                    if (!extractor.advance()) break;
                }
                extractor.unselectTrack(videoTrack);
            }

            // Write audio aligned to video window (best-effort)
            if (audioTrack != -1) {
                extractor.selectTrack(audioTrack);
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC);

                ByteBuffer buffer = ByteBuffer.allocate(512 * 1024);
                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

                while (true) {
                    info.offset = 0;
                    info.size = extractor.readSampleData(buffer, 0);
                    if (info.size < 0) break;

                    long sampleTime = extractor.getSampleTime();
                    if (sampleTime > endUs) break;

                    info.presentationTimeUs = sampleTime;
                    info.flags = extractor.getSampleFlags();
                    muxer.writeSampleData(outAudioTrack, buffer, info);

                    if (!extractor.advance()) break;
                }
                extractor.unselectTrack(audioTrack);
            }

            muxer.stop();
            return true;

        } catch (Exception e) {
            Log.e(TAG, "fastTrimNoReencode failed", e);
            return false;
        } finally {
            try { extractor.release(); } catch (Exception ignored) {}
            try { if (muxer != null) muxer.release(); } catch (Exception ignored) {}
        }
    }

    // --------- OpenGL + MediaCodec preview pipeline ---------

    private class SurfaceCodecPlayer implements GLSurfaceView.Renderer, SurfaceTexture.OnFrameAvailableListener {
        private int[] tex = new int[1];
        private SurfaceTexture surfaceTexture;
        private Surface surface;
        private FullscreenOESTexture quad;

        private MediaExtractor extractor;
        private MediaCodec decoder;
        private int videoTrack = -1;
        private long loopStartUs = 0, loopEndUs = Long.MAX_VALUE;
        private boolean isPrepared = false;
        private boolean playing = false;

        void prepare(String srcPath, Runnable requestRender) throws Exception {
            // Create OES texture and SurfaceTexture
            tex[0] = GLUtil.createOESTexture();
            surfaceTexture = new SurfaceTexture(tex[0]);
            surfaceTexture.setOnFrameAvailableListener(this);
            surface = new Surface(surfaceTexture);
            quad = new FullscreenOESTexture();

            // Decoder
            extractor = new MediaExtractor();
            extractor.setDataSource(srcPath);
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/")) {
                    videoTrack = i;
                    extractor.selectTrack(videoTrack);
                    decoder = MediaCodec.createDecoderByType(mime);
                    decoder.configure(f, surface, null, 0);
                    break;
                }
            }
            if (decoder == null) throw new IOException("Video track not found");

            decoder.start();
            isPrepared = true;

            // Kick off decode loop
            new Thread(() -> decodeLoop(requestRender)).start();
        }

        void setLoopWindowUs(long start, long end) {
            loopStartUs = Math.max(0, start);
            loopEndUs = Math.max(loopStartUs + 1, end);
        }

        void play() { playing = true; }
        void pause() { playing = false; }
        void seekTo(long us) {
            if (extractor == null || decoder == null) return;
            try {
                decoder.flush();
                extractor.seekTo(us, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            } catch (Exception e) {
                Log.w(TAG, "seek failed", e);
            }
        }

        void release() {
            playing = false;
            try { if (decoder != null) decoder.stop(); } catch (Exception ignored) {}
            try { if (decoder != null) decoder.release(); } catch (Exception ignored) {}
            try { if (extractor != null) extractor.release(); } catch (Exception ignored) {}
            if (surface != null) surface.release();
            if (surfaceTexture != null) surfaceTexture.release();
            isPrepared = false;
        }

        private void decodeLoop(Runnable requestRender) {
            final long TIMEOUT_US = 20000;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            while (isPrepared) {
                if (!playing) {
                    try { Thread.sleep(16); } catch (InterruptedException ignored) {}
                    continue;
                }

                // feed input
                int in = decoder.dequeueInputBuffer(TIMEOUT_US);
                if (in >= 0) {
                    ByteBuffer buf = decoder.getInputBuffer(in);
                    if (buf != null) {
                        int size = extractor.readSampleData(buf, 0);
                        long pts = (size >= 0) ? extractor.getSampleTime() : 0;
                        if (size < 0) {
                            decoder.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        } else {
                            // Looping window
                            if (pts < loopStartUs) {
                                extractor.seekTo(loopStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                                continue;
                            }
                            if (pts > loopEndUs) {
                                extractor.seekTo(loopStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                                continue;
                            }
                            decoder.queueInputBuffer(in, 0, size, pts, 0);
                            extractor.advance();
                        }
                    }
                }

                // drain output
                int out = decoder.dequeueOutputBuffer(info, TIMEOUT_US);
                if (out >= 0) {
                    // render to surface
                    decoder.releaseOutputBuffer(out, true);
                    // wait for frame available then request render in onFrameAvailable
                }
            }
        }

        @Override
        public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            // no-op
        }

        @Override
        public void onSurfaceChanged(GL10 gl, int width, int height) {
            GLES20.glViewport(0, 0, width, height);
        }

        @Override
        public void onDrawFrame(GL10 gl) {
            if (surfaceTexture != null) {
                surfaceTexture.updateTexImage();
            }
            if (quad != null) {
                quad.draw(tex[0]); // pass-through OES texture to screen
            }
        }

        @Override
        public void onFrameAvailable(SurfaceTexture surfaceTexture) {
            // Called from decoder thread when a new frame is ready
            glView.requestRender();
        }
    }

    // -------- Minimal GL helpers (OES pass-through) --------

    static class GLUtil {
        static int createOESTexture() {
            int[] tex = new int[1];
            GLES20.glGenTextures(1, tex, 0);
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex[0]);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            return tex[0];
        }
    }

    // Import for OES
    public static class GLES11Ext {
        public static final int GL_TEXTURE_EXTERNAL_OES = 0x8D65;
    }

    static class FullscreenOESTexture {
        private static final String VERT =
                "attribute vec4 aPos;" +
                "attribute vec2 aTex;" +
                "varying vec2 vTex;" +
                "void main(){ gl_Position=aPos; vTex=aTex; }";

        private static final String FRAG =
                "#extension GL_OES_EGL_image_external : require\n" +
                "precision mediump float;" +
                "varying vec2 vTex;" +
                "uniform samplerExternalOES uTex;" +
                "void main(){ gl_FragColor = texture2D(uTex, vTex); }";

        private int prog, aPos, aTex, uTex;
        private int[] vbo = new int[2];

        // full-screen quad
        private final float[] POS = {
                -1f, -1f,  1f, -1f,  -1f, 1f,   1f, 1f
        };
        private final float[] TEX = {
                0f, 1f,  1f, 1f,  0f, 0f,  1f, 0f
        };

        FullscreenOESTexture() {
            prog = linkProgram(compile(GLES20.GL_VERTEX_SHADER, VERT),
                               compile(GLES20.GL_FRAGMENT_SHADER, FRAG));
            aPos = GLES20.glGetAttribLocation(prog, "aPos");
            aTex = GLES20.glGetAttribLocation(prog, "aTex");
            uTex = GLES20.glGetUniformLocation(prog, "uTex");

            GLES20.glGenBuffers(2, vbo, 0);
            // positions
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo[0]);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, POS.length * 4, java.nio.ByteBuffer.allocateDirect(POS.length * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().put(POS).position(0), GLES20.GL_STATIC_DRAW);
            // tex
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo[1]);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, TEX.length * 4, java.nio.ByteBuffer.allocateDirect(TEX.length * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().put(TEX).position(0), GLES20.GL_STATIC_DRAW);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        }

        void draw(int texId) {
            GLES20.glUseProgram(prog);

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texId);
            GLES20.glUniform1i(uTex, 0);

            // pos
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo[0]);
            GLES20.glEnableVertexAttribArray(aPos);
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, 0);

            // tex
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo[1]);
            GLES20.glEnableVertexAttribArray(aTex);
            GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 0, 0);

            // draw 4 vertices as triangle strip
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

            // cleanup
            GLES20.glDisableVertexAttribArray(aPos);
            GLES20.glDisableVertexAttribArray(aTex);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0);
            GLES20.glUseProgram(0);
        }

        private static int compile(int type, String src) {
            int sh = GLES20.glCreateShader(type);
            GLES20.glShaderSource(sh, src);
            GLES20.glCompileShader(sh);
            int[] ok = new int[1];
            GLES20.glGetShaderiv(sh, GLES20.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) {
                String log = GLES20.glGetShaderInfoLog(sh);
                GLES20.glDeleteShader(sh);
                throw new RuntimeException("Shader compile failed: " + log);
            }
            return sh;
        }

        private static int linkProgram(int vs, int fs) {
            int p = GLES20.glCreateProgram();
            GLES20.glAttachShader(p, vs);
            GLES20.glAttachShader(p, fs);
            GLES20.glLinkProgram(p);
            int[] ok = new int[1];
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) {
                String log = GLES20.glGetProgramInfoLog(p);
                GLES20.glDeleteProgram(p);
                throw new RuntimeException("Program link failed: " + log);
            }
            return p;
        }
    }
}