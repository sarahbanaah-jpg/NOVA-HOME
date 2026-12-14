package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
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

        TextView toolsHeading = text("QUICK TOOLS", 13, NexoraTheme.getAccent(this), true);
        LinearLayout.LayoutParams thp = params(-1, -2);
        thp.topMargin = dp(20);
        content.addView(toolsHeading, thp);
        addQuickTool("Focus timer", v -> openFocusTimer());
        addQuickTool("Flashcard practice", v -> openFlashcardPractice());
        addQuickTool("Budget calculator", v -> openBudgetCalculator());
        addQuickTool("Digital safety guide", v -> openSafetyGuide());

        TextView collectionsHeading = text("YOUR LIFE COLLECTIONS · " + names.length, 13, NexoraTheme.getAccent(this), true);
        LinearLayout.LayoutParams chp = params(-1, -2);
        chp.topMargin = dp(20);
        content.addView(collectionsHeading, chp);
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
            animatePress(tile);
            tile.setOnClickListener(v -> openCollection(index));
        }
        TextView privacy = text("Privacy: entries are stored locally on this device and are not uploaded to Supabase by this screen. Do not store passwords, sensitive identity details or private information about other people here. Safety checklists and emergency plans are reminders, not emergency services.", 12, 0xFFAAA5B8, false);
        LinearLayout.LayoutParams pp = params(-1, -2);
        pp.topMargin = dp(20);
        content.addView(privacy, pp);
        animateEntrance(content, 0);
    }


    private void animateEntrance(LinearLayout container, long startDelay) {
        DecelerateInterpolator easing = new DecelerateInterpolator(1.7f);
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(18));
            child.animate().alpha(1f).translationY(0f)
                .setStartDelay(startDelay + Math.min(i * 32L, 640L))
                .setDuration(420L).setInterpolator(easing).start();
        }
    }

    private void animatePress(View view) {
        view.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.975f).scaleY(0.975f).alpha(0.86f)
                    .setDuration(110L).setInterpolator(new DecelerateInterpolator()).start();
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                    .setDuration(190L).setInterpolator(new DecelerateInterpolator(1.5f)).start();
            }
            return false;
        });
    }

    private void addQuickTool(String label, View.OnClickListener listener) {
        TextView tile = text(label + "   ›", 15, Color.WHITE, true);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(CARD); shape.setCornerRadius(dp(16));
        shape.setStroke(dp(1), 0x553F3657);
        tile.setBackground(shape);
        LinearLayout.LayoutParams lp = params(-1, dp(54));
        lp.topMargin = dp(8);
        content.addView(tile, lp);
        animatePress(tile);
        tile.setOnClickListener(listener);
    }

    private void openFocusTimer() {
        EditText minutes = new EditText(this);
        minutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        minutes.setHint("Minutes (1–120)");
        minutes.setText("25");
        new AlertDialog.Builder(this).setTitle("Focus session")
            .setMessage("Choose a study interval. Keep this screen open while the timer runs.")
            .setView(minutes).setNegativeButton("Cancel", null)
            .setPositiveButton("Start", (d, w) -> {
                final int value;
                try { value = Integer.parseInt(minutes.getText().toString().trim()); }
                catch (Exception e) { Toast.makeText(this, "Enter 1 to 120 minutes.", Toast.LENGTH_SHORT).show(); return; }
                if (value < 1 || value > 120) { Toast.makeText(this, "Enter 1 to 120 minutes.", Toast.LENGTH_SHORT).show(); return; }
                final AlertDialog timerDialog = new AlertDialog.Builder(this)
                    .setTitle("Focus time").setMessage("Starting…").setNegativeButton("Stop", null).create();
                final CountDownTimer[] timer = new CountDownTimer[1];
                timer[0] = new CountDownTimer(value * 60000L, 1000L) {
                    public void onTick(long left) {
                        long total = left / 1000L;
                        timerDialog.setMessage(String.format(java.util.Locale.getDefault(),
                            "%02d:%02d remaining\nFocus on one task.", total / 60L, total % 60L));
                    }
                    public void onFinish() {
                        timerDialog.setMessage("Session complete. Take a short break.");
                        timerDialog.setButton(AlertDialog.BUTTON_NEGATIVE, "Done", (dd, ww) -> timerDialog.dismiss());
                        Toast.makeText(NexoraLifeActivity.this, "Focus session complete!", Toast.LENGTH_LONG).show();
                    }
                };
                timerDialog.setOnShowListener(x -> timerDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
                    timer[0].cancel(); timerDialog.dismiss();
                }));
                timerDialog.show(); timer[0].start();
            }).show();
    }

    private void openFlashcardPractice() {
        final String key = "flashcards";
        JSONArray cards;
        try { cards = new JSONArray(getPreferences(MODE_PRIVATE).getString(key, "[]")); }
        catch (Exception e) { cards = new JSONArray(); }
        final JSONArray saved = cards;
        LinearLayout form = new LinearLayout(this);
        form.setPadding(dp(8), dp(4), dp(8), dp(4));
        form.setOrientation(LinearLayout.VERTICAL);
        EditText question = new EditText(this); question.setHint("Question or term");
        EditText answer = new EditText(this); answer.setHint("Answer or explanation");
        form.addView(question); form.addView(answer);
        AlertDialog create = new AlertDialog.Builder(this).setTitle("Flashcard practice")
            .setMessage("Create a card stored privately on this device.")
            .setView(form).setNegativeButton("Close", null)
            .setNeutralButton("Practise saved (" + saved.length() + ")", (d, w) -> {
                if (saved.length() == 0) { Toast.makeText(this, "Add a flashcard first.", Toast.LENGTH_SHORT).show(); return; }
                final int[] position = {0};
                final AlertDialog practice = new AlertDialog.Builder(this)
                    .setTitle("Card 1 of " + saved.length())
                    .setMessage(saved.optJSONObject(0).optString("q"))
                    .setPositiveButton("Reveal answer", null).setNegativeButton("Close", null).create();
                practice.setOnShowListener(x -> practice.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    org.json.JSONObject card = saved.optJSONObject(position[0]);
                    new AlertDialog.Builder(this).setTitle("Answer").setMessage(card.optString("a"))
                        .setPositiveButton("Next card", (dd, ww) -> {
                            position[0] = (position[0] + 1) % saved.length();
                            org.json.JSONObject next = saved.optJSONObject(position[0]);
                            practice.setTitle("Card " + (position[0] + 1) + " of " + saved.length());
                            practice.setMessage(next.optString("q"));
                        }).setNegativeButton("Finish", (dd, ww) -> practice.dismiss()).show();
                }));
                practice.show();
            })
            .setPositiveButton("Save card", (d, w) -> {
                String q = question.getText().toString().trim(), a = answer.getText().toString().trim();
                if (q.isEmpty() || a.isEmpty()) { Toast.makeText(this, "Add both question and answer.", Toast.LENGTH_SHORT).show(); return; }
                org.json.JSONObject card = new org.json.JSONObject();
                try { card.put("q", q); card.put("a", a); saved.put(card); } catch (Exception ignored) {}
                getPreferences(MODE_PRIVATE).edit().putString(key, saved.toString()).apply();
                Toast.makeText(this, "Flashcard saved on this device.", Toast.LENGTH_SHORT).show();
            }).create();
        create.show();
    }

    private void openBudgetCalculator() {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL); fields.setPadding(dp(8), dp(4), dp(8), dp(4));
        EditText income = new EditText(this); income.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL); income.setHint("Money available");
        EditText spending = new EditText(this); spending.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL); spending.setHint("Planned spending");
        EditText saving = new EditText(this); saving.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL); saving.setHint("Savings goal");
        fields.addView(income); fields.addView(spending); fields.addView(saving);
        new AlertDialog.Builder(this).setTitle("Simple budget calculator")
            .setMessage("Use the same currency for all amounts. Offline planning aid only.")
            .setView(fields).setNegativeButton("Cancel", null)
            .setPositiveButton("Calculate", (d, w) -> {
                try {
                    double total = Double.parseDouble(income.getText().toString().trim());
                    double costs = Double.parseDouble(spending.getText().toString().trim());
                    double target = Double.parseDouble(saving.getText().toString().trim());
                    if (total < 0 || costs < 0 || target < 0) throw new NumberFormatException();
                    double remaining = total - costs;
                    String result = String.format(java.util.Locale.getDefault(),
                        "Remaining: %.2f\nSavings goal: %.2f\n%s", remaining, target,
                        remaining >= target ? "Your plan reaches the savings goal." : "Your plan is below the savings goal.");
                    new AlertDialog.Builder(this).setTitle("Your plan").setMessage(result).setPositiveButton("OK", null).show();
                } catch (Exception e) { Toast.makeText(this, "Enter valid non-negative amounts.", Toast.LENGTH_SHORT).show(); }
            }).show();
    }

    private void openSafetyGuide() {
        new AlertDialog.Builder(this).setTitle("Digital safety")
            .setMessage("• Keep passwords and verification codes private.\n\n• Pause before opening unexpected links or sending money.\n\n• Block and report harassment; preserve evidence only when safe.\n\n• Review account privacy and active login sessions.\n\n• If someone pressures or threatens you, speak with a trusted adult.\n\n• For immediate danger, contact local emergency services or a trusted person. This guide cannot contact help for you.")
            .setPositiveButton("I understand", null)
            .setNeutralButton("Open phone dialler", (d, w) -> {
                try { startActivity(new android.content.Intent(android.content.Intent.ACTION_DIAL)); }
                catch (Exception e) { Toast.makeText(this, "Dialler unavailable.", Toast.LENGTH_SHORT).show(); }
            }).show();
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
