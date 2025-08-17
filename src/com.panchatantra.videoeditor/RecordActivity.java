
// RecordActivity.java
package com.panchatantra.videoeditor.fragments;

import android.widget.Button;
import android.widget.TextView;
import com.panchatantra.videoeditor.R;

public class RecordActivity extends BaseEditActivity {
    private Button btnStartRecord, btnStopRecord, btnApply;
    private TextView tvRecordStatus;
    private boolean isRecording = false;

    @Override
    protected int getLayoutResId() { return R.layout.activity_record; }

    @Override
    protected void initSpecificViews() {
        btnStartRecord = findViewById(R.id.btnStartRecord);
        btnStopRecord = findViewById(R.id.btnStopRecord);
        btnApply = findViewById(R.id.btnApply);
        tvRecordStatus = findViewById(R.id.tvRecordStatus);
        updateRecordStatus();
    }

    @Override
    protected void setupSpecificListeners() {
        btnStartRecord.setOnClickListener(v -> startRecording());
        btnStopRecord.setOnClickListener(v -> stopRecording());
        btnApply.setOnClickListener(v -> applyChanges());
    }

    private void startRecording() {
        isRecording = true;
        updateRecordStatus();
        showToast("Recording started");
    }

    private void stopRecording() {
        isRecording = false;
        updateRecordStatus();
        showToast("Recording stopped");
    }

    private void updateRecordStatus() {
        tvRecordStatus.setText(isRecording ? "Recording..." : "Ready to record");
    }

    @Override
    protected void applyChanges() {
        showToast("Adding recorded audio to video");
        returnResult("Success");
    }
}
