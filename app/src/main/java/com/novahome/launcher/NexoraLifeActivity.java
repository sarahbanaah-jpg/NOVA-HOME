package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;

import java.util.ArrayList;

public class NexoraLifeActivity extends Activity {
    private static final int BG = 0xFF080812;
    private static final int CARD = 0xFF191626;
    private static final String PREFS = "nexora_life_local";
    private final String[] names = {
        "Digital Diary", "Mood Check-in", "Habit Tracker", "Study Planner",
        "Smart Notes & Flashcards", "Pocket Money", "Wishlist", "Digital Wardrobe",
        "Recipe Book", "Reading Lounge", "Language Lab", "Dream Board",
        "Countdown Studio", "Travel Dreams", "Friendship Memories",
        "Confidence Corner", "Wellness Routines", "Creative Studio",
        "Gratitude Journal", "SafeSteps Contacts",
        "Study Focus Sessions", "Career Explorer", "Scholarship Tracker",
        "Digital Safety Checklist", "Social Content Planner", "Photo & Style Moodboard",
        "Fitness & Movement Log", "Music Discovery Journal", "Event Planner",
        "Skill Builder", "Science Lab Notebook", "Budget & Savings Planner",
        "Personal Projects Board", "Revision & Exam Tracker", "Volunteer & Community Log",
        "Healthy Boundaries Guide", "Emergency Plan"
    };
    private final String[] hints = {
        "Write a private journal entry", "Record how today feels", "Add a habit you want to build",
        "Save a subject, task or deadline", "Save a note, question or flashcard",
        "Record money in, money out or a savings goal", "Save something you would like to own",
        "Save an outfit idea or clothing combination", "Save a recipe or cooking idea",
        "Add a book and your reading progress", "Save a word, phrase or translation",
        "Describe a goal or dream", "Save an event and its date",
        "Save a destination or travel idea", "Save a happy memory",
        "Save an affirmation or personal achievement", "Save a healthy routine reminder",
        "Save an idea for art, photos or a project", "Write something you appreciate",
        "Save the name and number of someone you trust",
        "Record a focus session, subject and what you completed",
        "Explore a career, required skills and questions to research",
        "Track a scholarship or opportunity and its official application link",
        "Record privacy settings to review, suspicious messages and safety actions",
        "Plan a post idea, caption draft and a safe publish date",
        "Collect outfit ideas, colour palettes and photo concepts",
        "Log an activity, duration and how it felt; avoid body or weight targets",
        "Save artists, songs and playlists you want to explore",
        "Plan a school, family or personal event and its tasks",
        "Track a skill, practice session and next small step",
        "Record a science question, hypothesis, observation and result",
        "Plan a budget, spending category and savings target",
        "Break a personal project into steps and milestones",
        "Track exam dates, topics to revise and practice results",
        "Record volunteering ideas, hours and community impact",
        "Write boundaries, warning signs and ways to ask a trusted person for help",
        "Write a plan with trusted contacts and local emergency information"
    };
    private LinearLayout content;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(28));
        content.setBackgroundColor(BG);
        scroll.addView(content);
        setContentView(scroll);

        TextView title = text("NEXORA LIFE", 24, NexoraTheme.getAccent(this), true);
        content.addView(title);
        TextView intro = text("Your private space for study, creativity, wellbeing, money skills and everyday plans. Entries stay on this device.", 14, 0xFFBDB8CC, false);
        LinearLayout.LayoutParams ip = params(-1, -2);
        ip.topMargin = dp(8);
        content.addView(intro, ip);

        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView tile = text(names[i] + "   ›", 16, Color.WHITE, true);
            tile.setGravity(Gravity.CENTER_VERTICAL);
            tile.setPadding(dp(16), dp(16), dp(16), dp(16));
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(CARD);
            shape.setCornerRadius(dp(16));
            shape.setStroke(dp(1), 0x553F3657);
            tile.setBackground(shape);
            LinearLayout.LayoutParams tp = params(-1, dp(58));
            tp.topMargin = dp(10);
            content.addView(tile, tp);
            tile.setOnClickListener(v -> openCollection(index));
        }
        TextView privacy = text("Privacy: entries are stored locally on this device and are not uploaded to Supabase by this screen. Do not store passwords, sensitive identity details or private information about other people here. Safety checklists and emergency plans are reminders, not emergency services.", 12, 0xFFAAA5B8, false);
        LinearLayout.LayoutParams pp = params(-1, -2);
        pp.topMargin = dp(20);
        content.addView(privacy, pp);
    }

    private void openCollection(int index) {
        String key = "collection_" + index;
        JSONArray saved;
        try { saved = new JSONArray(getPreferences(MODE_PRIVATE).getString(key, "[]")); }
        catch (Exception e) { saved = new JSONArray(); }

        ArrayList<String> rows = new ArrayList<>();
        for (int i = 0; i < saved.length(); i++) rows.add(saved.optString(i));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, rows);
        ListView list = new ListView(this);
        list.setAdapter(adapter);
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            new AlertDialog.Builder(this).setTitle("Delete entry?")
                .setMessage("This removes the selected item from this device.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    rows.remove(position);
                    saveRows(key, rows);
                    adapter.notifyDataSetChanged();
                }).show();
            return true;
        });

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView tip = text(hints[index] + ". Long-press an entry to delete it.", 13, 0xFFBDB8CC, false);
        tip.setPadding(dp(16), dp(12), dp(16), dp(8));
        box.addView(tip);
        box.addView(list, new LinearLayout.LayoutParams(-1, dp(280)));

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(names[index])
            .setView(box)
            .setPositiveButton("Add entry", null)
            .setNegativeButton("Close", null)
            .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            EditText input = new EditText(this);
            input.setTextColor(Color.WHITE);
            input.setHintTextColor(0xFFAAA5B8);
            input.setHint(hints[index]);
            input.setMinLines(2);
            input.setGravity(Gravity.TOP);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            input.setPadding(dp(14), dp(12), dp(14), dp(12));
            input.setBackgroundColor(CARD);
            new AlertDialog.Builder(this).setTitle("New " + names[index] + " entry")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dd, ww) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) {
                        Toast.makeText(this, "Write something before saving.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    rows.add(0, value);
                    saveRows(key, rows);
                    adapter.notifyDataSetChanged();
                }).show();
        }));
        dialog.show();
    }

    private void saveRows(String key, ArrayList<String> rows) {
        JSONArray array = new JSONArray();
        for (String row : rows) array.put(row);
        getPreferences(MODE_PRIVATE).edit().putString(key, array.toString()).apply();
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
