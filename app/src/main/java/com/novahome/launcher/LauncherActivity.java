package com.novahome.launcher;

// Restored in follow-up — temporary compile-safe stub so CI does not ship broken launcher.
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

public class LauncherActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView t = new TextView(this);
        t.setText("NEXORA 4.7 — reloading shell…");
        t.setTextColor(0xFFFFFFFF);
        t.setPadding(48, 120, 48, 48);
        setContentView(t);
        // Immediately hand off to a safe path: open Features while full shell is restored
        try {
            startActivity(new Intent(this, FeaturesActivity.class));
        } catch (Exception ignored) {}
    }
}
