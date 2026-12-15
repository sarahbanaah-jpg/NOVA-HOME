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
        "Healthy Boundaries Guide", "Emergency Plan",
        "Daily Routine Builder", "Assignment Breakdown", "Exam Countdown", "Creative Prompt Deck",
        "Celebration & Gift Planner", "Chore Planner", "Pet Care Log", "Personal Wins Timeline",
        "Outfit Planner", "Digital Declutter Checklist"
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
        "Write a plan with trusted contacts and local emergency information",
        "Build a morning, after-school or evening routine with realistic steps",
        "Break a large assignment into smaller tasks and due dates",
        "Track exam dates and make a simple countdown and revision plan",
        "Save a creative prompt for drawing, writing, photography or music",
        "Plan a celebration, thoughtful gift idea and safe budget",
        "Organize shared chores, responsibilities and completion notes",
        "Keep simple reminders for pet feeding, walks and care appointments",
        "Save personal achievements, kind moments and milestones",
        "Plan outfits for occasions and save combinations you like",
        "Make a checklist for tidying files, apps and digital spaces"
    };
    private LinearLayout content;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF090B14);
        getWindow().setNavigationBarColor(0xFF090B14);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(34));
        java.util.Calendar seasonalNow=java.util.Calendar.getInstance();
        int seasonalMonth=seasonalNow.get(java.util.Calendar.MONTH), seasonalDay=seasonalNow.get(java.util.Calendar.DAY_OF_MONTH);
        content.setBackground((seasonalMonth==11 || (seasonalMonth==0 && seasonalDay<=2)) ? new ChristmasSnowDrawable() : panel(BG,0xFF171626,0));
        scroll.addView(content);
        setContentView(scroll);

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView eyebrow = text("NEXORA  /  LIFE", 11, 0xFFC9A9FF, true);
        brandRow.addView(eyebrow, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView privateTag = text("✦  YOUR SPACE", 10, 0xFFE9DFFF, true);
        privateTag.setPadding(dp(11), dp(8), dp(11), dp(8));
        privateTag.setBackground(panel(0xFF211B30, 0x664D3C69, 30));
        brandRow.addView(privateTag);
        content.addView(brandRow);
        TextView title = text("Make today\nyour own.", 32, Color.WHITE, true);
        title.setLetterSpacing(-0.035f);
        LinearLayout.LayoutParams titleLp=params(-1,-2); titleLp.topMargin=dp(16);
        content.addView(title,titleLp);
        TextView intro = text("A thoughtful space for your plans, ideas and little wins.", 14, 0xFFBEB9CC, false);
        LinearLayout.LayoutParams introLp=params(-1,-2); introLp.topMargin=dp(8);
        content.addView(intro,introLp);

        addFestiveHero();
        addSectionTitle("YOUR DAY", "Small steps count");
        addQuickTool("⏱", "Focus timer", "A quiet 25-minute study sprint", v -> openFocusTimer());
        addQuickTool("✧", "Flashcard studio", "Make learning stick", v -> openFlashcardPractice());
        addQuickTool("₭", "Pocket budget", "Plan spending and savings", v -> openBudgetCalculator());
        addQuickTool("♡", "Digital safety", "Simple ways to stay safer online", v -> openSafetyGuide());

        addSectionTitle("EXPLORE YOUR LIFE", names.length + " personal spaces");
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xFF918BA3);
        search.setHint("⌕   Search your collections");
        search.setPadding(dp(16),0,dp(16),0);
        search.setBackground(panel(0xFF171A27,0xFF343448,18));
        LinearLayout.LayoutParams searchLp=params(-1,dp(52)); searchLp.topMargin=dp(12);
        content.addView(search,searchLp);
        LinearLayout filters=new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        filters.setPadding(0,dp(12),0,dp(4));
        content.addView(filters);
        String[] categories={"All","Study","Create","Wellbeing","Everyday"};
        final String[] selected={"All"};
        LinearLayout grid=new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gridLp=params(-1,-2); gridLp.topMargin=dp(8);
        content.addView(grid,gridLp);
        Runnable[] render={null};
        render[0]=()->{
            grid.removeAllViews();
            ArrayList<Integer> visible=new ArrayList<>();
            String q=search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            for(int i=0;i<names.length;i++){
                if(!matchesCategory(i,selected[0])) continue;
                if(!q.isEmpty() && !(names[i].toLowerCase(java.util.Locale.ROOT).contains(q) || hints[i].toLowerCase(java.util.Locale.ROOT).contains(q))) continue;
                visible.add(i);
            }
            for(int p=0;p<visible.size();p+=2){
                LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rp=params(-1,-2); rp.topMargin=dp(9); grid.addView(row,rp);
                addLifeCard(row,visible.get(p),1f);
                if(p+1<visible.size()) addLifeCard(row,visible.get(p+1),1f);
                else { View spacer=new View(this); row.addView(spacer,new LinearLayout.LayoutParams(0,dp(116),1f)); }
            }
            if(visible.isEmpty()){
                TextView empty=text("No matching spaces yet. Try another search.",13,0xFFBEBBCB,false);
                empty.setPadding(dp(8),dp(22),dp(8),dp(22)); grid.addView(empty);
            }
        };
        for(String category:categories){
            TextView chip=text(category,12,Color.WHITE,true);
            chip.setGravity(Gravity.CENTER); chip.setPadding(dp(14),dp(9),dp(14),dp(9));
            chip.setBackground(panel(category.equals("All")?0xFF7554C8:0xFF171A27,0x553F3B55,30));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,dp(38)); cp.rightMargin=dp(7); filters.addView(chip,cp);
            chip.setOnClickListener(v->{
                selected[0]=category;
                for(int n=0;n<filters.getChildCount();n++){
                    TextView c=(TextView)filters.getChildAt(n);
                    boolean active=c.getText().toString().equals(category);
                    c.setBackground(panel(active?0xFF7554C8:0xFF171A27,0x553F3B55,30));
                }
                render[0].run();
            });
        }
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){render[0].run();}
            public void afterTextChanged(android.text.Editable e){}
        });
        render[0].run();

        TextView privacy = text("PRIVATE BY DESIGN  ·  Your entries stay on this device. Avoid saving passwords, verification codes or sensitive details. Safety guides are reminders, not emergency services.", 11, 0xFFAAA8B8, false);
        LinearLayout.LayoutParams pp=params(-1,-2); pp.topMargin=dp(24); privacy.setPadding(dp(4),dp(12),dp(4),0);
        content.addView(privacy,pp);
        animateEntrance(content,0);
    }


private boolean matchesCategory(int i,String category) {
        if ("All".equals(category)) return true;
        if ("Study".equals(category)) return i==3 || i==4 || (i>=20 && i<=22) || i==29 || i==33 || i==38 || i==39;
        if ("Create".equals(category)) return i==6 || i==7 || i==8 || i==11 || i==17 || i==23 || i==24 || i==27 || i==32 || i==40 || i==45;
        if ("Wellbeing".equals(category)) return i==1 || i==2 || i==15 || i==16 || i==18 || i==25 || i==26 || i==35 || i==44;
        return i==0 || i==5 || i==9 || i==10 || i==12 || i==13 || i==14 || i==19 || i==28 || i==30 || i==31 || i==34 || i==36 || i==37 || i==41 || i==42 || i==43 || i==46;
    }

    private void addFestiveHero() {
        java.util.Calendar now=java.util.Calendar.getInstance();
        int month=now.get(java.util.Calendar.MONTH), day=now.get(java.util.Calendar.DAY_OF_MONTH);
        String message=(month==11 && day<=26) ? "Merry Christmas season" : (month==11 || (month==0 && day<=2)) ? "A little New Year sparkle" : "Make room for what matters";
        String sub=(month==11 && day<=26) ? "Warm wishes, bright moments and gentle plans. 🎄" : (month==11 || (month==0 && day<=2)) ? "New beginnings, fresh ideas and good energy. ✨" : "Your ideas, routines and little wins in one place.";
        LinearLayout hero=new LinearLayout(this); hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(18),dp(18),dp(18),dp(18));
        hero.setBackground(panel(0xFF242033,0x66D7B66D,24));
        LinearLayout.LayoutParams hp=params(-1,-2); hp.topMargin=dp(20); content.addView(hero,hp);
        TextView season=text("✧  THE SEASON OF LITTLE MOMENTS",10,0xFFF0D18B,true); hero.addView(season);
        TextView headline=text(message,21,Color.WHITE,true); LinearLayout.LayoutParams hl=params(-1,-2); hl.topMargin=dp(9); hero.addView(headline,hl);
        TextView detail=text(sub,13,0xFFE2DCEB,false); LinearLayout.LayoutParams dl=params(-1,-2); dl.topMargin=dp(6); hero.addView(detail,dl);
        TextView action=text("OPEN YOUR DAILY MOMENT   ↗",11,0xFFFFD995,true);
        action.setPadding(0,dp(14),0,0); hero.addView(action);
        hero.setOnClickListener(v->{
            String greeting=(month==11 && day<=26)?"Merry Christmas! Wishing you warmth, joy and beautiful moments.":((month==11 || (month==0 && day<=2))?"Happy New Year! Wishing you fresh beginnings and a wonderful year.":"Make room for what matters. Your next small step starts today.");
            final android.speech.tts.TextToSpeech[] speakerRef=new android.speech.tts.TextToSpeech[1];
            speakerRef[0]=new android.speech.tts.TextToSpeech(this,status->{
                if(status==android.speech.tts.TextToSpeech.SUCCESS && speakerRef[0]!=null){speakerSafeSpeak(speakerRef[0],greeting);}
            });
        });
        animatePress(hero);
    }

    private void speakerSafeSpeak(android.speech.tts.TextToSpeech speaker,String greeting) {
        speaker.setLanguage(java.util.Locale.getDefault());
        speaker.speak(greeting,android.speech.tts.TextToSpeech.QUEUE_FLUSH,null,"nexora-season-greeting");
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(speaker::shutdown,7000L);
    }

    private void addSectionTitle(String heading,String subheading) {
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp=params(-1,-2); lp.topMargin=dp(22); content.addView(row,lp);
        TextView left=text(heading,12,0xFFD0B7FF,true); row.addView(left,new LinearLayout.LayoutParams(0,-2,1f));
        TextView right=text(subheading,11,0xFFAAA8B8,false); row.addView(right);
    }

    private void addQuickTool(String icon,String title,String subtitle,View.OnClickListener listener) {
        LinearLayout tile=new LinearLayout(this); tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(15),dp(12),dp(15),dp(12)); tile.setBackground(panel(0xFF191624,0x554B3D68,20));
        LinearLayout.LayoutParams lp=params(-1,dp(66)); lp.topMargin=dp(8); content.addView(tile,lp);
        TextView glyph=text(icon,20,0xFFE5C47D,true); glyph.setGravity(Gravity.CENTER);
        tile.addView(glyph,new LinearLayout.LayoutParams(dp(38),dp(40)));
        LinearLayout copy=new LinearLayout(this); copy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1f); cp.leftMargin=dp(10); tile.addView(copy,cp);
        copy.addView(text(title,14,Color.WHITE,true)); copy.addView(text(subtitle,11,0xFFAAA8B8,false));
        tile.addView(text("↗",18,0xFFD0B7FF,true)); tile.setOnClickListener(listener); animatePress(tile);
    }

    private void addLifeCard(LinearLayout row,int index,float weight) {
        String[] glyphs={"✎","☁","✓","▤","✧","$","♡","◇","♨","▣","文","✦","◷","⌁","☺","✿","☾","✎","♡","☎","◉","↗","☆","盾","▧","✧","◌","♫","▦","⚒","⚗","◈","▤","▣","♧","♡","✚","◷","▤","⌛","✧","🎁","☑","🐾","★","◇","⌁"};
        LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15),dp(14),dp(12),dp(13));
        int[] fills={0xFF211B30,0xFF191D2C,0xFF241B2D,0xFF191B29};
        card.setBackground(panel(fills[index%fills.length],0x554A3D66,21));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(146),weight); lp.rightMargin=dp(6); card.setLayoutParams(lp); row.addView(card);
        TextView icon=text(glyphs[index],23,(index%3==0?0xFFFFB8D9:0xFFD0B7FF),true);
        icon.setGravity(Gravity.CENTER); icon.setBackground(panel(0x332D2342,0x443E315A,15));
        card.addView(icon,new LinearLayout.LayoutParams(dp(43),dp(43)));
        TextView name=text(names[index],13,Color.WHITE,true); name.setMaxLines(2);
        LinearLayout.LayoutParams np=params(-1,-2); np.topMargin=dp(12); card.addView(name,np);
        TextView desc=text("OPEN SPACE   ↗",9,0xFFAFA7C4,true);
        LinearLayout.LayoutParams dp1=params(-1,-2); dp1.topMargin=dp(4); card.addView(desc,dp1);
        card.setOnClickListener(v->openCollection(index)); animatePress(card);
    }

    private GradientDrawable panel(int fill,int stroke,int radius) {
        GradientDrawable drawable=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{fill,fill});
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1),stroke);
        return drawable;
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
        String key="collection_"+index;
        JSONArray saved;
        try { saved=new JSONArray(getPreferences(MODE_PRIVATE).getString(key,"[]")); }
        catch(Exception e){ saved=new JSONArray(); }
        final JSONArray entries=saved;
        final android.app.Dialog sheet=new android.app.Dialog(this);
        LinearLayout panel=new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20),dp(18),dp(20),dp(18));
        panel.setBackground(panel(0xFF171925,0xFF51475F,26));
        TextView handle=text("━━━━━━━━",13,0xFF777487,true); handle.setGravity(Gravity.CENTER); panel.addView(handle);
        TextView title=text(names[index],22,Color.WHITE,true);
        LinearLayout.LayoutParams tl=params(-1,-2); tl.topMargin=dp(12); panel.addView(title,tl);
        TextView hint=text(hints[index],13,0xFFC3C0CE,false);
        LinearLayout.LayoutParams hp=params(-1,-2); hp.topMargin=dp(6); panel.addView(hint,hp);
        LinearLayout list=new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        ScrollView listScroll=new ScrollView(this); listScroll.setFillViewport(false);
        LinearLayout.LayoutParams slp=params(-1,dp(250)); slp.topMargin=dp(14); panel.addView(listScroll,slp); listScroll.addView(list);
        final Runnable[] refresh=new Runnable[1];
        refresh[0]=()->{
            list.removeAllViews();
            if(entries.length()==0){
                TextView empty=text("Nothing here yet. Add your first little step.",13,0xFFAAA8B8,false);
                empty.setGravity(Gravity.CENTER); empty.setPadding(dp(10),dp(28),dp(10),dp(28)); list.addView(empty);
            }
            for(int i=0;i<entries.length();i++){
                final int position=i;
                TextView item=text(entries.optString(i),14,Color.WHITE,false);
                item.setPadding(dp(13),dp(13),dp(13),dp(13)); item.setBackground(panel(0xFF222535,0x333F3D55,14));
                LinearLayout.LayoutParams ilp=params(-1,-2); ilp.topMargin=dp(6); list.addView(item,ilp);
                item.setOnLongClickListener(v->{
                    new AlertDialog.Builder(this).setTitle("Remove this entry?")
                        .setMessage("This only deletes the saved item from this device.")
                        .setNegativeButton("Keep",null).setPositiveButton("Delete",(d,w)->{
                            entries.remove(position); getPreferences(MODE_PRIVATE).edit().putString(key,entries.toString()).apply(); refresh[0].run();
                        }).show(); return true;
                });
            }
        };
        refresh[0].run();
        LinearLayout actions=new LinearLayout(this); actions.setGravity(Gravity.CENTER_VERTICAL); actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams al=params(-1,dp(54)); al.topMargin=dp(12); panel.addView(actions,al);
        TextView close=text("CLOSE",12,0xFFB99BFF,true); close.setGravity(Gravity.CENTER);
        close.setBackground(panel(0xFF252638,0x443F3B55,16));
        actions.addView(close,new LinearLayout.LayoutParams(0,-1,1f)); close.setOnClickListener(v->sheet.dismiss());
        TextView add=text("＋  ADD ENTRY",12,Color.WHITE,true); add.setGravity(Gravity.CENTER);
        add.setBackground(panel(0xFF7554C8,0xFF9C83E6,16));
        LinearLayout.LayoutParams addLp=new LinearLayout.LayoutParams(0,-1,1.4f); addLp.leftMargin=dp(9); actions.addView(add,addLp);
        add.setOnClickListener(v->{
            final android.app.Dialog editor=new android.app.Dialog(this);
            LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(18),dp(18),dp(18),dp(18));
            form.setBackground(panel(0xFF171925,0xFF51475F,22));
            TextView heading=text("A new little entry",19,Color.WHITE,true); form.addView(heading);
            EditText input=new EditText(this); input.setTextColor(Color.WHITE); input.setHintTextColor(0xFFAAA8B8);
            input.setHint(hints[index]); input.setMinLines(3); input.setGravity(Gravity.TOP);
            input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            input.setPadding(dp(13),dp(12),dp(13),dp(12)); input.setBackground(panel(0xFF242638,0x553D3B55,14));
            LinearLayout.LayoutParams inp=params(-1,-2); inp.topMargin=dp(14); form.addView(input,inp);
            LinearLayout buttons=new LinearLayout(this); buttons.setGravity(Gravity.END); LinearLayout.LayoutParams bp=params(-1,dp(48)); bp.topMargin=dp(14); form.addView(buttons,bp);
            TextView cancel=text("CANCEL",12,0xFFB99BFF,true); cancel.setGravity(Gravity.CENTER); buttons.addView(cancel,new LinearLayout.LayoutParams(dp(90),-1)); cancel.setOnClickListener(vv->editor.dismiss());
            TextView save=text("SAVE ENTRY",12,Color.WHITE,true); save.setGravity(Gravity.CENTER); save.setBackground(panel(0xFF7554C8,0xFF9C83E6,14));
            buttons.addView(save,new LinearLayout.LayoutParams(dp(130),-1));
            save.setOnClickListener(vv->{
                String value=input.getText().toString().trim();
                if(value.isEmpty()){Toast.makeText(this,"Write something before saving.",Toast.LENGTH_SHORT).show();return;}
                entries.put(value); getPreferences(MODE_PRIVATE).edit().putString(key,entries.toString()).apply();
                refresh[0].run(); editor.dismiss();
            });
            editor.setContentView(form); android.view.Window ew=editor.getWindow();
            if(ew!=null){ew.setBackgroundDrawableResource(android.R.color.transparent);ew.setLayout(-1,-2);}
            editor.show(); if(editor.getWindow()!=null)editor.getWindow().setLayout(-1,-2);
        });
        sheet.setContentView(panel);
        android.view.Window window=sheet.getWindow();
        if(window!=null){window.setBackgroundDrawableResource(android.R.color.transparent);window.setLayout(-1,-2);window.setGravity(Gravity.BOTTOM);}
        sheet.show(); if(sheet.getWindow()!=null){sheet.getWindow().setLayout(-1,-2);sheet.getWindow().setGravity(Gravity.BOTTOM);}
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
