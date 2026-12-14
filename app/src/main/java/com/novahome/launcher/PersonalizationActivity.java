package com.novahome.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class PersonalizationActivity extends Activity {
    private static final int BG = 0xFF080812;
    private static final int CARD = 0xFF171523;
    private EditText customHex;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(28));
        page.setBackgroundColor(BG);
        scroll.addView(page);
        setContentView(scroll);

        TextView title = label("Make NEXORA yours", 25, Color.WHITE, true);
        page.addView(title);
        TextView intro = label("Choose an accent, adjust your layout and decide which home shortcuts you want to see. Your choices stay on this device.", 14, 0xFFBDB8CC, false);
        LinearLayout.LayoutParams introParams = params(-1, -2);
        introParams.topMargin = dp(8);
        page.addView(intro, introParams);

        addSection(page, "ACCENT COLOR", "Pick a color used by NEXORA's main interface.");
        int[] colors = {
                0xFF9B78FF, 0xFFFF75B5, 0xFF45C7E8,
                0xFF55C98A, 0xFFFFB454, 0xFFEF6B65
        };
        String[] names = {"Violet", "Rose", "Ocean", "Mint", "Amber", "Coral"};
        for (int i = 0; i < colors.length; i += 3) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 3, colors.length); j++) {
                final int color = colors[j];
                Button choice = new Button(this);
                choice.setText(names[j]);
                choice.setTextColor(NexoraTheme.readableTextOn(color));
                choice.setAllCaps(false);
                choice.setBackground(round(color, dp(14)));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(52), 1);
                cp.setMargins(dp(3), dp(3), dp(3), dp(3));
                line.addView(choice, cp);
                choice.setOnClickListener(v -> saveAccent(color));
            }
            page.addView(line);
        }

        customHex = new EditText(this);
        customHex.setSingleLine(true);
        customHex.setTextColor(Color.WHITE);
        customHex.setHintTextColor(0xFF9690A8);
        customHex.setHint("Custom HEX, e.g. #A78BFA");
        customHex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        customHex.setPadding(dp(14), 0, dp(14), 0);
        customHex.setBackground(round(CARD, dp(12)));
        LinearLayout.LayoutParams hexParams = params(-1, dp(52));
        hexParams.topMargin = dp(10);
        page.addView(customHex, hexParams);
        Button applyHex = button("Apply custom color");
        LinearLayout.LayoutParams applyParams = params(-1, dp(48));
        applyParams.topMargin = dp(8);
        page.addView(applyHex, applyParams);
        applyHex.setOnClickListener(v -> {
            try {
                String value = customHex.getText().toString().trim();
                if (!value.startsWith("#")) value = "#" + value;
                saveAccent(Color.parseColor(value));
            } catch (IllegalArgumentException ex) {
                Toast.makeText(this, "Enter a valid HEX color such as #A78BFA.", Toast.LENGTH_LONG).show();
            }
        });

        addSection(page, "LAYOUT DENSITY", "Choose how much space appears between controls.");
        RadioGroup density = new RadioGroup(this);
        density.setOrientation(RadioGroup.VERTICAL);
        RadioButton comfortable = radio("Comfortable spacing");
        comfortable.setId(View.generateViewId());
        RadioButton compact = radio("Compact spacing");
        compact.setId(View.generateViewId());
        density.addView(comfortable);
        density.addView(compact);
        density.check(NexoraTheme.isCompact(this) ? compact.getId() : comfortable.getId());
        density.setOnCheckedChangeListener((group, checkedId) ->
                NexoraTheme.setCompact(this, checkedId == compact.getId()));
        page.addView(density);

        addSection(page, "HOME SHORTCUTS", "Hide shortcuts you do not use. The full features remain available from their existing app sections.");
        addShortcut(page, "GRIMI AI Assistant", NexoraTheme.keyAi());
        addShortcut(page, "Orbit Assistant", NexoraTheme.keyOrbit());
        addShortcut(page, "Check for updates", NexoraTheme.keyUpdates());
        addShortcut(page, "GRIMY SHARE", NexoraTheme.keyShare());
        addShortcut(page, "GRIMY SUITE", NexoraTheme.keySuite());

        Button reset = button("Reset personalization");
        LinearLayout.LayoutParams resetParams = params(-1, dp(50));
        resetParams.topMargin = dp(24);
        page.addView(reset, resetParams);
        reset.setOnClickListener(v -> {
            NexoraTheme.reset(this);
            Toast.makeText(this, "Personalization reset.", Toast.LENGTH_SHORT).show();
            recreate();
        });
    }

    private void saveAccent(int color) {
        NexoraTheme.setAccent(this, color);
        Toast.makeText(this, "Accent color saved. It will appear across supported NEXORA screens.", Toast.LENGTH_SHORT).show();
    }

    private void addShortcut(LinearLayout parent, String title, String key) {
        CheckBox check = new CheckBox(this);
        check.setText(title);
        check.setTextColor(Color.WHITE);
        check.setTextSize(15);
        check.setMinHeight(dp(48));
        check.setButtonTintList(android.content.res.ColorStateList.valueOf(NexoraTheme.getAccent(this)));
        check.setChecked(NexoraTheme.isShortcutEnabled(this, key));
        check.setOnCheckedChangeListener((button, checked) ->
                NexoraTheme.setShortcutEnabled(this, key, checked));
        parent.addView(check);
    }

    private void addSection(LinearLayout parent, String heading, String description) {
        TextView h = label(heading, 12, NexoraTheme.getAccent(this), true);
        LinearLayout.LayoutParams hp = params(-1, -2);
        hp.topMargin = dp(24);
        parent.addView(h, hp);
        TextView d = label(description, 13, 0xFFAAA5B8, false);
        LinearLayout.LayoutParams dp = params(-1, -2);
        dp.topMargin = dp(4);
        parent.addView(d, dp);
    }

    private RadioButton radio(String text) {
        RadioButton radio = new RadioButton(this);
        radio.setText(text);
        radio.setTextColor(Color.WHITE);
        radio.setTextSize(15);
        radio.setButtonTintList(android.content.res.ColorStateList.valueOf(NexoraTheme.getAccent(this)));
        radio.setMinHeight(dp(48));
        return radio;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(round(0xFF29243A, dp(14)));
        return b;
    }

    private TextView label(String text, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
