package com.example.todayeatwhat;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.icu.util.Calendar;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvUserName, tvEmail, tvPassword;
    private Button btnLogout, btnChangePassword;
    private Spinner spinnerLanguage;
    private SharedPreferences prefs;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private String userDocId;
    private String currentUserName;

    private ImageButton btnNext, btnPrev;

    private LinearLayout chatContainerView;
    private ScrollView chatScrollView;

    private String chatSearchQuery = "";
    private ArrayList<View> matchedViews = new ArrayList<>();
    private int currentMatchIndex = -1;
    private TextView tvMatchCount;

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        // Init Firebase & Views
        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();
        prefs = getSharedPreferences("user_session", MODE_PRIVATE);

        tvUserName = findViewById(R.id.tvUserName);
        tvEmail = findViewById(R.id.tvEmail);
        tvPassword = findViewById(R.id.tvPassword);
        btnLogout = findViewById(R.id.btnLogout);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        spinnerLanguage = findViewById(R.id.spinnerLanguage);

        setupUI();

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        });

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        findViewById(R.id.btnEditName).setOnClickListener(v -> {
            if (user == null) {
                Toast.makeText(this, R.string.please_login_first, Toast.LENGTH_SHORT).show();
            } else {
                showEditNameDialog();
            }
        });
        findViewById(R.id.btnSettings).setOnClickListener(v -> {
            if (user == null) {
                Toast.makeText(this, R.string.please_login_first, Toast.LENGTH_SHORT).show();
            } else {
                showSettingDialog();
            }
        });
    }

    private void setupUI() {
        spinnerLanguage.setSelection(prefs.getString("language", "en").equals("cn") ? 1 : 0, false);
        spinnerLanguage.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                String newLang = (pos == 1) ? "cn" : "en";
                if (!newLang.equals(prefs.getString("language", "en"))) {
                    prefs.edit().putString("language", newLang).apply();
                    recreate();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        if (currentUser != null) {
            tvEmail.setText(getString(R.string.email_label) + " " + currentUser.getEmail());
            tvPassword.setText(getString(R.string.password_label) + " ********");
            btnChangePassword.setOnClickListener(v -> sendPasswordResetEmail());
            btnLogout.setText(getString(R.string.logout));
            btnLogout.setOnClickListener(v -> logout());
            loadUserName(); // load username once
        } else {
            SharedPreferences prefs = getSharedPreferences("user_session", MODE_PRIVATE);

            String guestUid = prefs.getString("uid", null);

            if (guestUid != null) {
                tvUserName.setText(getString(R.string.username_label) + " " + guestUid);
            }

            tvEmail.setText(getString(R.string.email_label) + " -");
            btnChangePassword.setVisibility(View.GONE);
            btnLogout.setText(getString(R.string.bt_login));
            btnLogout.setOnClickListener(v -> {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.putExtra("fromPlsLogin", true);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            });
        }
    }

    private void loadUserName() {
        db.collection("users")
                .whereEqualTo("userId", currentUser.getUid())
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.isEmpty()) {
                        DocumentSnapshot doc = snapshot.getDocuments().get(0);
                        userDocId = doc.getId();
                        currentUserName = doc.getString("username");
                        tvUserName.setText(getString(R.string.username_label) + " " + (currentUserName != null ? currentUserName : currentUser.getUid()));
                    }else{
                        Toast.makeText(this, "User Not Found", Toast.LENGTH_SHORT).show();
                    }
                });
    }
    private void showEditNameDialog() {
        EditText input = new EditText(this);
        new AlertDialog.Builder(this)
                .setTitle(R.string.bt_edit)
                .setView(input)
                .setPositiveButton(R.string.bt_confirm, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) updateNameInFirestore(name);
                })
                .setNegativeButton(R.string.bt_cancel, null)
                .show();
    }

    private void updateNameInFirestore(String name) {
        if (userDocId == null) return;
        db.collection("users").document(userDocId).update("username", name)
                .addOnSuccessListener(v -> {
                    currentUserName = name; // update local copy
                    tvUserName.setText(getString(R.string.username_label) + " " + name);
                });
    }

    private void logout() {
        FirebaseAuth.getInstance().signOut();
        getSharedPreferences("user_session", MODE_PRIVATE).edit().clear().apply();
        startActivity(new Intent(this, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void sendPasswordResetEmail() {
        FirebaseAuth.getInstance().sendPasswordResetEmail(currentUser.getEmail())
                .addOnSuccessListener(v ->
                        Toast.makeText(this, R.string.password_reset_sent, Toast.LENGTH_SHORT).show());
    }

    // ================= CHAT =================

    private void showSettingDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        //builder.setTitle(R.string.chat_title);
        View view = getLayoutInflater().inflate(R.layout.dialog_chat_simple, null);
        builder.setView(view);

        AlertDialog dialog = builder.create();
        dialog.show();

        // Set dialog height to 80% of screen
        int height = (int) (getResources().getDisplayMetrics().heightPixels * 0.8);
        dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, height);

        SearchView searchView = view.findViewById(R.id.searchView);
        chatScrollView = view.findViewById(R.id.scrollChat);
        chatContainerView = view.findViewById(R.id.chatContainer);
        EditText etMessage = view.findViewById(R.id.etMessage);
        ImageButton btnSend = view.findViewById(R.id.btnSend);

        tvMatchCount = view.findViewById(R.id.tvMatchCount);
        btnNext = view.findViewById(R.id.btnNext);
        btnPrev = view.findViewById(R.id.btnPrev);

        tvMatchCount.setText("0/0");
        btnNext.setVisibility(View.GONE);
        btnPrev.setVisibility(View.GONE);
        tvMatchCount.setVisibility(View.GONE);


        FirebaseFirestore chatDb = FirebaseFirestore.getInstance();
        String currentUserId = currentUser.getUid();

        // Listen to chat messages
        listenToMessages(chatDb, chatContainerView, chatScrollView, currentUserId);

        // Send message
        btnSend.setOnClickListener(v -> {
            String msg = etMessage.getText().toString().trim();
            if (!msg.isEmpty()) {
                Map<String, Object> data = new HashMap<>();
                data.put("userId", currentUserId);
                data.put("userName", currentUserName);
                data.put("message", msg);
                data.put("date_created", new Date());
                chatDb.collection("globalChat").add(data)
                        .addOnSuccessListener(a -> etMessage.setText(""));
            }
        });

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                return false;
            }

            @Override
            public boolean onQueryTextChange(String newText) {

                chatSearchQuery = newText == null ? "" : newText.toLowerCase();
                //currentMatchIndex = -1;

                chatScrollView.post(ProfileActivity.this::updateSearchMatches);

                boolean hasSearch = !chatSearchQuery.isEmpty();
                btnNext.setVisibility(hasSearch ? View.VISIBLE : View.GONE);
                btnPrev.setVisibility(hasSearch ? View.VISIBLE : View.GONE);
                tvMatchCount.setVisibility(hasSearch ? View.VISIBLE : View.GONE);

                return true;
            }
        });

        btnNext.setOnClickListener(v -> {
            if (matchedViews.isEmpty()) return;

            if (currentMatchIndex == -1) {
                currentMatchIndex = 0;
            } else {
                currentMatchIndex++;
                if (currentMatchIndex >= matchedViews.size())
                    currentMatchIndex = 0;
            }

            scrollToMatch();
            updateCounter();
        });

        btnPrev.setOnClickListener(v -> {
            if (matchedViews.isEmpty()) return;

            if (currentMatchIndex == -1) {
                currentMatchIndex = matchedViews.size() - 1;
            } else {
                currentMatchIndex--;
                if (currentMatchIndex < 0)
                    currentMatchIndex = matchedViews.size() - 1;
            }

            scrollToMatch();
            updateCounter();
        });
    }

    // --------------------- CHAT LISTENER ---------------------
    private void listenToMessages(FirebaseFirestore chatDb, LinearLayout chatContainer,
                                  ScrollView scrollView, String currentUserId) {

        Map<String, String> userCache = new HashMap<>();
        final String[] lastDateLabel = {""}; // Track last date across messages
        final String[] lastUserId = {""};    // Track last user to avoid repeating name

        chatDb.collection("globalChat")
                .orderBy("date_created")
                .addSnapshotListener((value, error) -> {
                    if (value == null) return;

                    chatContainer.removeAllViews();

                    for (QueryDocumentSnapshot doc : value) {
                        String uid = doc.getString("userId");
                        String msg = doc.getString("message");
                        Date date = doc.getTimestamp("date_created").toDate();
                        String username = doc.getString("userName");

                        // Cache user display name
                        if (!userCache.containsKey(uid))
                            userCache.put(uid, username != null ? username : uid);

                        boolean isCurrentUser = uid.equals(currentUserId);

                        // Only show date if it’s different from last shown
                        String dateLabel = getChatDateLabel(date);
                        if (!dateLabel.equals(lastDateLabel[0])) {
                            TextView tvDate = new TextView(this);
                            tvDate.setText(dateLabel);
                            tvDate.setTextSize(12f);
                            tvDate.setTextColor(Color.DKGRAY);
                            tvDate.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                            LinearLayout.LayoutParams lpDate = new LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT);
                            lpDate.setMargins(0, 12, 0, 4);
                            tvDate.setLayoutParams(lpDate);
                            chatContainer.addView(tvDate);
                            lastDateLabel[0] = dateLabel;
                        }

                        // Show username only if sender changed and not current user
                        if (!uid.equals(lastUserId[0])) {
                            TextView tvName = new TextView(this);
                            tvName.setText(userCache.get(uid));
                            tvName.setTextSize(12f);
                            tvName.setTextColor(Color.GRAY);
                            LinearLayout.LayoutParams lpName = new LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT);
                            lpName.gravity = isCurrentUser ? Gravity.END : Gravity.START;
                            lpName.setMargins(16, 4, 16, 2);
                            tvName.setLayoutParams(lpName);
                            chatContainer.addView(tvName);

                            lastUserId[0] = uid;
                        }

                        TextView tv = new TextView(this);
                        tv.setText(msg);
                        tv.setTag("chat_message");

                        // Add chat bubble
                        chatContainer.addView(createChatBubble(msg, uid.equals(currentUserId), date));

                    }

                    scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));

                });
    }

    // --------------------- CHAT BUBBLE ---------------------
    private View createChatBubble(String message, boolean isCurrentUser, Date date) {

        LinearLayout bubbleLayout = new LinearLayout(this);
        bubbleLayout.setOrientation(LinearLayout.VERTICAL);
        bubbleLayout.setPadding(24, 16, 24, 16);
        bubbleLayout.setBackgroundResource(
                isCurrentUser ? R.drawable.bg_chat_bubble_user : R.drawable.bg_chat_bubble_other
        );

        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        bubbleParams.gravity = isCurrentUser ? Gravity.END : Gravity.START;
        bubbleParams.setMargins(8, 4, 8, 4);
        bubbleLayout.setLayoutParams(bubbleParams);

        // ✅ MESSAGE TEXT (IMPORTANT TAG)
        TextView tvMsg = new TextView(this);
        tvMsg.setText(message);
        tvMsg.setTextSize(16f);
        tvMsg.setTextColor(isCurrentUser ? Color.WHITE : Color.BLACK);
        tvMsg.setMaxWidth(dpToPx(250));

        tvMsg.setTag("chat_message"); // ✅ ADD THIS

        bubbleLayout.addView(tvMsg);

        TextView tvTime = new TextView(this);
        tvTime.setText(getTimeLabel(date));
        tvTime.setTextSize(12f);
        tvTime.setTextColor(Color.LTGRAY);
        tvTime.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);

        bubbleLayout.addView(tvTime);

        return bubbleLayout;
    }

    // --------------------- DATE & TIME HELPERS ---------------------
    private String getChatDateLabel(Date date) {
        Calendar msgCal = Calendar.getInstance();
        msgCal.setTime(date);

        Calendar now = Calendar.getInstance();

        if (now.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)) {
            return "Today";
        }

        now.add(Calendar.DAY_OF_YEAR, -1);
        if (now.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)) {
            return "Yesterday";
        }

        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date);
    }

    private String getTimeLabel(Date date) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(date);
    }

    // dp to px helper
    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
    @Override
    protected void attachBaseContext(Context newBase) {
        String lang = newBase.getSharedPreferences("user_session", MODE_PRIVATE).getString("language", "en");
        super.attachBaseContext(BaseRecipeActivity.setLocale(newBase, lang));
    }

    private void updateSearchMatches() {

        if (chatContainerView == null) return;

        matchedViews.clear();

        for (int i = 0; i < chatContainerView.getChildCount(); i++) {

            View v = chatContainerView.getChildAt(i);

            if (!(v instanceof LinearLayout)) continue;

            LinearLayout bubble = (LinearLayout) v;

            TextView msgView = null;

            for (int j = 0; j < bubble.getChildCount(); j++) {
                View child = bubble.getChildAt(j);

                if (child instanceof TextView &&
                        "chat_message".equals(child.getTag())) {
                    msgView = (TextView) child;
                    break;
                }
            }

            if (msgView == null) continue;

            CharSequence raw = msgView.getText();

            // always convert to string safely
            String original = raw.toString();
            String lower = original.toLowerCase();

            if (chatSearchQuery.isEmpty()) {

                msgView.setText(original);
                matchedViews.add(bubble);

            } else if (lower.contains(chatSearchQuery)) {

                msgView.setText(highlight(original, chatSearchQuery));
                matchedViews.add(bubble);

            } else {

                msgView.setText(original);
            }
        }

        updateCounter();
    }

    private SpannableString highlight(String text, String keyword) {

        SpannableString ss = new SpannableString(text);

        if (keyword == null || keyword.isEmpty()) return ss;

        String lowerText = text.toLowerCase();
        String lowerKey = keyword.toLowerCase();

        int start = lowerText.indexOf(lowerKey);

        if (start >= 0) {

            ss.setSpan(
                    new BackgroundColorSpan(Color.YELLOW),
                    start,
                    start + keyword.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }

        return ss;
    }

    private void scrollToMatch() {

        if (matchedViews.isEmpty()) return;

        View target = matchedViews.get(currentMatchIndex);

        chatScrollView.post(() ->
                chatScrollView.smoothScrollTo(0, target.getTop()));
    }

    private void updateCounter() {

        if (tvMatchCount == null) return;

        int total = matchedViews.size();

        if (total == 0) {
            tvMatchCount.setText("0/0");
            return;
        }

        if (currentMatchIndex < 0) currentMatchIndex = 0;

        tvMatchCount.setText((currentMatchIndex + 1) + "/" + total);
    }
}