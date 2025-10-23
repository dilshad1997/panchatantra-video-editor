package com.panchatantra.videoeditor.fragments;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class ErrorLogActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = new ScrollView(this);
        TextView textView = new TextView(this);
        textView.setTextSize(16);
        textView.setTextColor(Color.BLACK);
        textView.setPadding(40, 60, 40, 60);
        textView.setTextIsSelectable(true);

        String errorText = getIntent().getStringExtra("error_text");
        textView.setText(errorText != null ? errorText : "No error details found.");

        scrollView.addView(textView);
        setContentView(scrollView);

        textView.setOnLongClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Error Log", textView.getText().toString());
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Copied to clipboard!", Toast.LENGTH_SHORT).show();
            return true;
        });
    }
}