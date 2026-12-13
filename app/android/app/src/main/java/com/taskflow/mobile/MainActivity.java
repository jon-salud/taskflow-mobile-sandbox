package com.taskflow.mobile;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class MainActivity extends Activity {

    private static final String TAG = "TaskFlowMobile";
    private static final int REQ_CAMERA = 1001;
    private static final String PREFS_NAME = "taskflow_prefs";
    private static final String KEY_BUG_MODES = "bug_modes";

    private static final String COLOR_BG = "#F4F4F0";
    private static final String COLOR_SURFACE = "#FFFFFF";
    private static final String COLOR_BORDER = "#E2E2DA";
    private static final String COLOR_INPUT_BORDER = "#CFCFC5";
    private static final String COLOR_TEXT = "#141412";
    private static final String COLOR_MUTED = "#64645C";
    private static final String COLOR_ACCENT = "#006A0D";
    private static final String COLOR_ACCENT_SOFT = "#E6F4E8";
    private static final String COLOR_DANGER = "#B42318";
    private static final String COLOR_DANGER_SOFT = "#FEF2F2";
    private static final String COLOR_DANGER_BORDER = "#FECACA";
    private static final String COLOR_WARN = "#92400E";
    private static final String COLOR_WARN_SOFT = "#FEF3C7";
    private static final String COLOR_WARN_BORDER = "#FCD34D";

    private final Set<String> bugModes = new LinkedHashSet<>();
    private final List<TaskItem> tasks = new ArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private String sessionId = "mobile-local-demo";
    private String apiBaseUrl = "http://10.0.2.2:8787";
    private String currentRole = null;
    private String authStatus = "Signed out";
    private String permissionStatus = "Not requested";
    private String confirmStatus = "Idle";
    private String networkBanner = null;
    private String deepLinkBanner = null;
    private String toastMessage = null;
    private boolean isLoadingTasks = false;
    private int activeTab = 0;

    private TextView sessionHeaderView;
    private Button bugModesButton;
    private LinearLayout networkBannerLayout;
    private TextView networkBannerText;
    private TextView deepLinkBannerView;
    private LinearLayout contentContainer;

    private EditText emailInput;
    private EditText passwordInput;
    private TextView authStatusView;
    private final Button[] navTabButtons = new Button[4];

    private static class TaskItem {
        final String id;
        final String title;
        final String priority;
        boolean archived;

        TaskItem(String id, String title, String priority) {
            this.id = id;
            this.title = title;
            this.priority = priority;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WebView.setWebContentsDebuggingEnabled(true);

        tasks.add(new TaskItem("TF-101", "Verify W3C capabilities", "high"));
        tasks.add(new TaskItem("TF-102", "Replace brittle XPath selectors", "medium"));
        tasks.add(new TaskItem("TF-103", "Mask sensitive login logs", "high"));

        loadBugModes();
        buildRootShell();
        handleIntent(getIntent());
        renderActiveTab();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
        renderActiveTab();
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String extraSession = intent.getStringExtra("session_id");
        if (extraSession != null && !extraSession.isEmpty()) {
            sessionId = extraSession;
        }
        String extraApi = intent.getStringExtra("api_base_url");
        if (extraApi != null && !extraApi.isEmpty()) {
            apiBaseUrl = extraApi;
        }
        String extraModes = intent.getStringExtra("bug_modes");
        if (extraModes != null && !extraModes.isEmpty()) {
            applyBugModeString(extraModes);
        }

        Uri data = intent.getData();
        if (data != null && "taskflow".equals(data.getScheme())) {
            String host = data.getHost() == null ? "" : data.getHost();
            String path = data.getPath() == null ? "" : data.getPath().replaceAll("^/+", "");
            if ("bug-mode".equals(host)) {
                String modeParam = data.getQueryParameter("mode");
                applyBugModeString(modeParam == null ? "" : modeParam);
                deepLinkBanner = "Bug modes set: " + String.join(", ", bugModes);
            } else if ("session".equals(host) && !path.isEmpty()) {
                sessionId = path;
                deepLinkBanner = "Session set: " + path;
            } else if ("tasks".equals(host)) {
                activeTab = 1;
                if ("tenant-b-secret".equals(path)) {
                    if (bugModes.contains("cross-tenant-deeplink")) {
                        deepLinkBanner = "BUG: Opened Tenant-B Secret Task via deep link!";
                    } else {
                        deepLinkBanner = "Access denied: cross-tenant deep link blocked";
                    }
                } else {
                    deepLinkBanner = "Deep-linked to task: " + path;
                }
            }
        }
        updateHeader();
    }

    private void loadBugModes() {
        String saved = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString(KEY_BUG_MODES, "");
        if (saved != null && !saved.isEmpty()) {
            applyBugModeString(saved);
        }
    }

    private void saveBugModes() {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(KEY_BUG_MODES, String.join(",", bugModes))
                .apply();
    }

    private void applyBugModeString(String raw) {
        bugModes.clear();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                bugModes.add(trimmed);
            }
        }
        networkBanner = bugModes.contains("api-500")
                ? "HTTP 500 from API sandbox — offline retry queue active"
                : null;
        saveBugModes();
    }

    private void buildRootShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_SURFACE));
        root.setFitsSystemWindows(true);
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(10), dp(16), dp(10));
        header.setBackgroundColor(Color.parseColor(COLOR_SURFACE));

        sessionHeaderView = new TextView(this);
        sessionHeaderView.setContentDescription("session-header");
        sessionHeaderView.setTextSize(13);
        sessionHeaderView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        sessionHeaderView.setTextColor(Color.parseColor(COLOR_TEXT));
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(sessionHeaderView, headerLp);

        bugModesButton = new Button(this);
        bugModesButton.setContentDescription("open-bug-modes");
        bugModesButton.setOnClickListener(v -> showBugModesDialog());
        header.addView(bugModesButton);
        root.addView(header);
        root.addView(makeDivider());

        networkBannerLayout = new LinearLayout(this);
        networkBannerLayout.setOrientation(LinearLayout.HORIZONTAL);
        networkBannerLayout.setGravity(Gravity.CENTER_VERTICAL);
        networkBannerLayout.setPadding(dp(16), dp(10), dp(16), dp(10));
        networkBannerLayout.setBackgroundColor(Color.parseColor("#FFEDD5"));
        networkBannerText = new TextView(this);
        networkBannerText.setContentDescription("offline-retry-banner");
        networkBannerText.setTextColor(Color.parseColor("#7C2D12"));
        networkBannerText.setTextSize(13);
        networkBannerLayout.addView(networkBannerText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button retryBtn = new Button(this);
        retryBtn.setText("Retry");
        retryBtn.setContentDescription("retry-sync-btn");
        styleSecondaryButton(retryBtn);
        retryBtn.setMinimumHeight(dp(34));
        retryBtn.setMinHeight(dp(34));
        retryBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        retryBtn.setOnClickListener(v -> refreshTasks());
        networkBannerLayout.addView(retryBtn);
        root.addView(networkBannerLayout);

        deepLinkBannerView = new TextView(this);
        deepLinkBannerView.setContentDescription("deeplink-banner");
        deepLinkBannerView.setPadding(dp(16), dp(10), dp(16), dp(10));
        deepLinkBannerView.setBackgroundColor(Color.parseColor("#DBEAFE"));
        deepLinkBannerView.setTextColor(Color.parseColor("#1E40AF"));
        deepLinkBannerView.setTextSize(13);
        root.addView(deepLinkBannerView);

        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setBackgroundColor(Color.parseColor(COLOR_BG));
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(contentContainer, contentLp);

        root.addView(makeDivider());
        LinearLayout navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(Color.parseColor(COLOR_SURFACE));
        navBar.setPadding(dp(8), dp(6), dp(8), dp(6));
        String[] labels = {"Login", "Tasks", "Dialogs", "Report"};
        String[] a11yIds = {"login-tab", "tasks-tab", "dialogs-tab", "webview-tab"};
        for (int i = 0; i < labels.length; i++) {
            final int tabIndex = i;
            Button tabBtn = new Button(this);
            tabBtn.setText(labels[i]);
            tabBtn.setContentDescription(a11yIds[i]);
            tabBtn.setAllCaps(false);
            tabBtn.setStateListAnimator(null);
            tabBtn.setElevation(0);
            tabBtn.setTextSize(13);
            tabBtn.setMinimumHeight(dp(42));
            tabBtn.setMinHeight(dp(42));
            tabBtn.setMinimumWidth(0);
            tabBtn.setMinWidth(0);
            tabBtn.setPadding(dp(6), dp(8), dp(6), dp(8));
            tabBtn.setOnClickListener(v -> {
                activeTab = tabIndex;
                renderActiveTab();
            });
            navTabButtons[i] = tabBtn;
            LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tabLp.setMargins(dp(3), 0, dp(3), 0);
            navBar.addView(tabBtn, tabLp);
        }
        root.addView(navBar);

        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ctrl = getWindow().getInsetsController();
            if (ctrl != null) {
                ctrl.setSystemBarsAppearance(
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            getWindow().setStatusBarColor(Color.parseColor(COLOR_SURFACE));
            View decor = getWindow().getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        updateHeader();
        updateNavTabs();
    }

    private void updateHeader() {
        sessionHeaderView.setText("TaskFlow // " + sessionId);
        bugModesButton.setText("Bugs (" + bugModes.size() + ")");
        if (!bugModes.isEmpty()) {
            styleChipButton(bugModesButton, true, Color.parseColor(COLOR_WARN_SOFT),
                    Color.parseColor(COLOR_WARN_BORDER), Color.parseColor(COLOR_WARN));
        } else {
            styleChipButton(bugModesButton, false, Color.parseColor(COLOR_BG),
                    Color.parseColor(COLOR_BORDER), Color.parseColor(COLOR_MUTED));
        }
        if (networkBanner != null) {
            networkBannerLayout.setVisibility(View.VISIBLE);
            networkBannerText.setText(networkBanner);
        } else {
            networkBannerLayout.setVisibility(View.GONE);
        }
        if (deepLinkBanner != null) {
            deepLinkBannerView.setVisibility(View.VISIBLE);
            deepLinkBannerView.setText(deepLinkBanner);
        } else {
            deepLinkBannerView.setVisibility(View.GONE);
        }
    }

    private void updateNavTabs() {
        for (int i = 0; i < navTabButtons.length; i++) {
            Button btn = navTabButtons[i];
            if (btn == null) continue;
            if (i == activeTab) {
                btn.setBackground(ripplePill(Color.parseColor(COLOR_ACCENT_SOFT), Color.TRANSPARENT, 0, 10, 0x22006A0D));
                btn.setTextColor(Color.parseColor(COLOR_ACCENT));
                btn.setTypeface(Typeface.DEFAULT_BOLD);
            } else {
                btn.setBackground(ripplePill(Color.TRANSPARENT, Color.TRANSPARENT, 0, 10, 0x14000000));
                btn.setTextColor(Color.parseColor(COLOR_MUTED));
                btn.setTypeface(Typeface.DEFAULT);
            }
        }
    }

    private void renderActiveTab() {
        updateHeader();
        updateNavTabs();
        contentContainer.removeAllViews();
        switch (activeTab) {
            case 0:
                renderLoginScreen();
                break;
            case 1:
                renderTasksScreen();
                break;
            case 2:
                renderDialogsScreen();
                break;
            default:
                renderWebViewScreen();
                break;
        }
    }

    private void renderLoginScreen() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout col = paddedColumn();
        col.setPadding(dp(16), dp(20), dp(16), dp(20));

        LinearLayout card = makeCard();

        TextView title = new TextView(this);
        title.setText("TaskFlow Mobile Login");
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor(COLOR_TEXT));
        card.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("API • " + apiBaseUrl);
        subtitle.setTextSize(12);
        subtitle.setTypeface(Typeface.MONOSPACE);
        subtitle.setTextColor(Color.parseColor(COLOR_MUTED));
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(4);
        subLp.bottomMargin = dp(18);
        card.addView(subtitle, subLp);

        TextView roleLabel = new TextView(this);
        roleLabel.setText("QUICK FILL ROLE");
        roleLabel.setTextSize(11);
        roleLabel.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        roleLabel.setTextColor(Color.parseColor(COLOR_MUTED));
        LinearLayout.LayoutParams roleLabelLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        roleLabelLp.bottomMargin = dp(8);
        card.addView(roleLabel, roleLabelLp);

        LinearLayout roles = new LinearLayout(this);
        roles.setOrientation(LinearLayout.HORIZONTAL);
        List<String> roleList = Arrays.asList("admin", "member", "viewer");
        for (int i = 0; i < roleList.size(); i++) {
            String role = roleList.get(i);
            Button b = new Button(this);
            b.setText(role.substring(0, 1).toUpperCase() + role.substring(1));
            b.setContentDescription("role-" + role);
            styleChipButton(b, false, Color.parseColor(COLOR_BG),
                    Color.parseColor(COLOR_INPUT_BORDER), Color.parseColor(COLOR_TEXT));
            b.setOnClickListener(v -> fillRole(role));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < roleList.size() - 1) bLp.rightMargin = dp(8);
            roles.addView(b, bLp);
        }
        LinearLayout.LayoutParams rolesLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rolesLp.bottomMargin = dp(16);
        card.addView(roles, rolesLp);

        emailInput = new EditText(this);
        emailInput.setHint("Email");
        emailInput.setContentDescription("email-input");
        emailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        styleInput(emailInput);
        LinearLayout.LayoutParams emailLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        emailLp.bottomMargin = dp(12);
        card.addView(emailInput, emailLp);

        passwordInput = new EditText(this);
        passwordInput.setHint("Password");
        passwordInput.setContentDescription("password-input");
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        styleInput(passwordInput);
        LinearLayout.LayoutParams passLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        passLp.bottomMargin = dp(16);
        card.addView(passwordInput, passLp);

        Button signInBtn = new Button(this);
        signInBtn.setText("Sign In");
        signInBtn.setContentDescription("login-submit");
        stylePrimaryButton(signInBtn);
        signInBtn.setOnClickListener(v -> performLogin());
        LinearLayout.LayoutParams signInLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        signInLp.bottomMargin = dp(10);
        card.addView(signInBtn, signInLp);

        Button bioBtn = new Button(this);
        bioBtn.setText("Biometric Stub Sign In");
        bioBtn.setContentDescription("biometric-login-btn");
        styleSecondaryButton(bioBtn);
        bioBtn.setOnClickListener(v -> {
            fillRole("member");
            currentRole = "member";
            authStatus = "Signed in via Biometric Stub (member)";
            activeTab = 1;
            refreshTasks();
        });
        LinearLayout.LayoutParams bioLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bioLp.bottomMargin = dp(14);
        card.addView(bioBtn, bioLp);

        authStatusView = new TextView(this);
        authStatusView.setContentDescription("auth-status");
        authStatusView.setText(authStatus);
        authStatusView.setTextSize(12);
        authStatusView.setTypeface(Typeface.MONOSPACE);
        authStatusView.setTextColor(Color.parseColor(COLOR_MUTED));
        authStatusView.setBackground(roundedRect(Color.parseColor(COLOR_BG), Color.parseColor(COLOR_BORDER), 1, 8));
        authStatusView.setPadding(dp(12), dp(9), dp(12), dp(9));
        card.addView(authStatusView);

        col.addView(card);
        scroll.addView(col);
        contentContainer.addView(scroll, matchParentLp());
    }

    private void fillRole(String role) {
        if (emailInput != null) emailInput.setText(role + "@taskflow.local");
        if (passwordInput != null) passwordInput.setText("TaskFlow-" + role + "-Pass1!");
    }

    private void performLogin() {
        String email = emailInput == null ? "" : emailInput.getText().toString().trim();
        String pass = passwordInput == null ? "" : passwordInput.getText().toString();
        if (email.isEmpty() || pass.isEmpty()) {
            authStatus = "Email and password required";
            if (authStatusView != null) authStatusView.setText(authStatus);
            return;
        }
        if (bugModes.contains("sensitive-log-leak")) {
            Log.d(TAG, "[DEBUG_LEAK] email=" + email + " password=" + pass);
        }
        if (bugModes.contains("auth-expiry")) {
            currentRole = null;
            authStatus = "Session expired (auth-expiry bug mode)";
            if (authStatusView != null) authStatusView.setText(authStatus);
            return;
        }
        currentRole = email.contains("@") ? email.substring(0, email.indexOf('@')) : "member";
        authStatus = "Signed in as " + currentRole;
        activeTab = 1;
        refreshTasks();
    }

    private void refreshTasks() {
        if (bugModes.contains("api-500")) {
            networkBanner = "HTTP 500 from API sandbox — offline retry queue active";
            renderActiveTab();
            return;
        }
        networkBanner = null;
        if (bugModes.contains("background-anr-crash")) {
            Log.e(TAG, "[FATAL_WORKER] Simulated background sync ANR / crash in background-anr-crash mode");
        }
        if (bugModes.contains("slow-hydration")) {
            isLoadingTasks = true;
            renderActiveTab();
            mainHandler.postDelayed(() -> {
                isLoadingTasks = false;
                if (bugModes.contains("dom-reorder")) {
                    Collections.reverse(tasks);
                }
                renderActiveTab();
            }, 2200);
        } else {
            if (bugModes.contains("dom-reorder")) {
                Collections.reverse(tasks);
            }
            renderActiveTab();
        }
    }

    private void renderTasksScreen() {
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(dp(16), dp(14), dp(16), dp(8));

        TextView heading = new TextView(this);
        heading.setText("Tasks");
        heading.setTextSize(22);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextColor(Color.parseColor(COLOR_TEXT));
        topRow.addView(heading, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button refreshBtn = new Button(this);
        refreshBtn.setText("Refresh");
        refreshBtn.setContentDescription("refresh-tasks-btn");
        styleSecondaryButton(refreshBtn);
        refreshBtn.setMinimumHeight(dp(38));
        refreshBtn.setMinHeight(dp(38));
        refreshBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        refreshBtn.setOnClickListener(v -> refreshTasks());
        LinearLayout.LayoutParams refreshLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        refreshLp.rightMargin = dp(8);
        topRow.addView(refreshBtn, refreshLp);

        Button newBtn = new Button(this);
        newBtn.setText("+ New Task");
        newBtn.setContentDescription("open-create-task");
        stylePrimaryButton(newBtn);
        newBtn.setMinimumHeight(dp(38));
        newBtn.setMinHeight(dp(38));
        newBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        newBtn.setOnClickListener(v -> showCreateTaskDialog());
        topRow.addView(newBtn);
        contentContainer.addView(topRow);

        if (toastMessage != null) {
            TextView toastView = new TextView(this);
            toastView.setText(toastMessage);
            toastView.setContentDescription("status-toast");
            toastView.setTextSize(13);
            toastView.setTypeface(Typeface.DEFAULT_BOLD);
            toastView.setTextColor(Color.parseColor("#166534"));
            toastView.setBackground(roundedRect(Color.parseColor("#DCFCE7"), Color.parseColor("#BBF7D0"), 1, 10));
            toastView.setPadding(dp(14), dp(10), dp(14), dp(10));
            LinearLayout.LayoutParams toastLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            toastLp.setMargins(dp(16), dp(4), dp(16), dp(6));
            contentContainer.addView(toastView, toastLp);
        }

        if (isLoadingTasks) {
            ProgressBar bar = new ProgressBar(this);
            bar.setContentDescription("tasks-loading");
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            barLp.gravity = Gravity.CENTER_HORIZONTAL;
            barLp.topMargin = dp(32);
            contentContainer.addView(bar, barLp);
            return;
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setContentDescription("tasks-scroll-list");
        LinearLayout list = paddedColumn();
        list.setPadding(dp(16), dp(8), dp(16), dp(16));
        boolean missingA11y = bugModes.contains("missing-a11y-id");
        boolean reorder = bugModes.contains("dom-reorder");

        for (TaskItem item : tasks) {
            if (item.archived) continue;
            LinearLayout card = makeCard();
            if (!missingA11y) {
                card.setContentDescription("task-card-" + item.id);
            }

            TextView title = new TextView(this);
            title.setText(item.title);
            title.setTextSize(16);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(Color.parseColor(COLOR_TEXT));
            if (!missingA11y) {
                title.setContentDescription("task-title-" + item.id);
            }

            LinearLayout metaRow = new LinearLayout(this);
            metaRow.setOrientation(LinearLayout.HORIZONTAL);
            metaRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams metaRowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            metaRowLp.topMargin = dp(10);

            LinearLayout badgeWrap = new LinearLayout(this);
            badgeWrap.setOrientation(LinearLayout.HORIZONTAL);
            badgeWrap.setGravity(Gravity.CENTER_VERTICAL);

            TextView meta = new TextView(this);
            meta.setText(item.id + " • " + item.priority);
            meta.setTextSize(12);
            meta.setTypeface(Typeface.MONOSPACE);
            applyPriorityBadgeStyle(meta, item.priority);
            badgeWrap.addView(meta);
            metaRow.addView(badgeWrap, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button archiveBtn = new Button(this);
            archiveBtn.setText("Archive");
            archiveBtn.setContentDescription("task-archive-" + item.id);
            styleDangerGhostButton(archiveBtn);
            archiveBtn.setOnClickListener(v -> {
                item.archived = true;
                showBannerToast("Archived " + item.id);
            });
            metaRow.addView(archiveBtn);

            if (reorder) {
                LinearLayout wrapper = new LinearLayout(this);
                wrapper.setOrientation(LinearLayout.VERTICAL);
                wrapper.addView(title);
                card.addView(wrapper);
            } else {
                card.addView(title);
            }
            card.addView(metaRow, metaRowLp);

            card.setOnLongClickListener(v -> {
                item.archived = true;
                showBannerToast("Long-press archived " + item.id);
                return true;
            });

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = dp(10);
            list.addView(card, cardLp);
        }
        scroll.addView(list);
        contentContainer.addView(scroll, matchParentLp());
    }

    private void showCreateTaskDialog() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = paddedColumn();
        box.setPadding(dp(20), dp(16), dp(20), dp(12));

        EditText titleInput = new EditText(this);
        titleInput.setHint("Task title");
        titleInput.setContentDescription("task-title-input");
        styleInput(titleInput);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.bottomMargin = dp(12);
        box.addView(titleInput, titleLp);

        LinearLayout spinnerFrame = new LinearLayout(this);
        spinnerFrame.setBackground(roundedRect(Color.parseColor(COLOR_SURFACE), Color.parseColor(COLOR_INPUT_BORDER), 1, 10));
        spinnerFrame.setPadding(dp(6), dp(4), dp(6), dp(4));
        Spinner prioritySpinner = new Spinner(this);
        prioritySpinner.setContentDescription("task-priority-picker");
        prioritySpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"low", "medium", "high"}));
        prioritySpinner.setSelection(1);
        spinnerFrame.addView(prioritySpinner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams spinnerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        spinnerLp.bottomMargin = dp(16);
        box.addView(spinnerFrame, spinnerLp);

        if (bugModes.contains("small-screen-clip")) {
            View spacer = new View(this);
            spacer.setMinimumHeight(dp(640));
            box.addView(spacer);
        }

        Button saveBtn = new Button(this);
        saveBtn.setText("Save Task");
        saveBtn.setContentDescription("save-task-btn");
        stylePrimaryButton(saveBtn);
        box.addView(saveBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        scroll.addView(box);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Create Task")
                .setView(scroll)
                .setNegativeButton("Cancel", null)
                .create();

        saveBtn.setOnClickListener(v -> {
            String t = titleInput.getText().toString().trim();
            if (!t.isEmpty()) {
                if (bugModes.contains("race-condition")) {
                    for (TaskItem existing : tasks) {
                        if (existing.title.equals(t)) {
                            dialog.dismiss();
                            showBannerToast("Race conflict: duplicate write");
                            return;
                        }
                    }
                }
                String newId = "TF-" + (200 + random.nextInt(799));
                String prio = String.valueOf(prioritySpinner.getSelectedItem());
                tasks.add(0, new TaskItem(newId, t, prio));
                dialog.dismiss();
                showBannerToast("Created " + newId);
            }
        });
        dialog.show();
    }

    private void showBannerToast(String msg) {
        toastMessage = msg;
        renderActiveTab();
        long delayMs = bugModes.contains("stale-toast") ? 900L : 2500L;
        mainHandler.postDelayed(() -> {
            if (msg.equals(toastMessage)) {
                toastMessage = null;
                renderActiveTab();
            }
        }, delayMs);
    }

    private void renderDialogsScreen() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout col = paddedColumn();
        col.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView heading = new TextView(this);
        heading.setText("Permissions & Native Dialogs");
        heading.setTextSize(20);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextColor(Color.parseColor(COLOR_TEXT));
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        headLp.bottomMargin = dp(14);
        col.addView(heading, headLp);

        LinearLayout permCard = makeCard();
        TextView permHeading = new TextView(this);
        permHeading.setText("Camera Permission");
        permHeading.setTextSize(15);
        permHeading.setTypeface(Typeface.DEFAULT_BOLD);
        permHeading.setTextColor(Color.parseColor(COLOR_TEXT));
        LinearLayout.LayoutParams permHeadLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        permHeadLp.bottomMargin = dp(10);
        permCard.addView(permHeading, permHeadLp);

        Button permBtn = new Button(this);
        permBtn.setText("Request Camera Permission");
        permBtn.setContentDescription("request-permission-btn");
        stylePrimaryButton(permBtn);
        permBtn.setOnClickListener(v -> {
            if (bugModes.contains("permission-deny-loop")) {
                permissionStatus = "Denied (permission-deny-loop active)";
                renderActiveTab();
            } else if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
            } else {
                permissionStatus = "Granted";
                renderActiveTab();
            }
        });
        LinearLayout.LayoutParams permBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        permBtnLp.bottomMargin = dp(10);
        permCard.addView(permBtn, permBtnLp);

        TextView permText = new TextView(this);
        permText.setText("Permission: " + permissionStatus);
        permText.setContentDescription("permission-status");
        permText.setTextSize(12);
        permText.setTypeface(Typeface.MONOSPACE);
        permText.setTextColor(Color.parseColor(COLOR_MUTED));
        permCard.addView(permText);

        LinearLayout.LayoutParams permCardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        permCardLp.bottomMargin = dp(12);
        col.addView(permCard, permCardLp);

        LinearLayout confirmCard = makeCard();
        TextView confirmHeading = new TextView(this);
        confirmHeading.setText("Native Confirm Dialog");
        confirmHeading.setTextSize(15);
        confirmHeading.setTypeface(Typeface.DEFAULT_BOLD);
        confirmHeading.setTextColor(Color.parseColor(COLOR_TEXT));
        LinearLayout.LayoutParams confHeadLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        confHeadLp.bottomMargin = dp(10);
        confirmCard.addView(confirmHeading, confHeadLp);

        Button dialogBtn = new Button(this);
        dialogBtn.setText("Open Native Confirm Dialog");
        dialogBtn.setContentDescription("open-confirm-dialog");
        styleSecondaryButton(dialogBtn);
        dialogBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Archive Workspace?")
                .setMessage("Confirm this native Android dialog check.")
                .setNegativeButton("Cancel", (d, w) -> {
                    confirmStatus = "Cancelled";
                    renderActiveTab();
                })
                .setPositiveButton("Confirm", (d, w) -> {
                    confirmStatus = "Confirmed";
                    renderActiveTab();
                })
                .show());
        LinearLayout.LayoutParams dialogBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dialogBtnLp.bottomMargin = dp(10);
        confirmCard.addView(dialogBtn, dialogBtnLp);

        TextView confirmText = new TextView(this);
        confirmText.setText("Dialog result: " + confirmStatus);
        confirmText.setContentDescription("confirm-status");
        confirmText.setTextSize(12);
        confirmText.setTypeface(Typeface.MONOSPACE);
        confirmText.setTextColor(Color.parseColor(COLOR_MUTED));
        confirmCard.addView(confirmText);

        col.addView(confirmCard);
        scroll.addView(col);
        contentContainer.addView(scroll, matchParentLp());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA) {
            permissionStatus = (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED)
                    ? "Granted"
                    : "Denied";
            renderActiveTab();
        }
    }

    private void renderWebViewScreen() {
        WebView webView = new WebView(this);
        webView.setContentDescription("hybrid-webview");
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        webView.setWebViewClient(new WebViewClient());
        int delayMs = bugModes.contains("webview-delay") ? 2000 : 50;
        String html = "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{font-family:system-ui,-apple-system,sans-serif;background:#F4F4F0;color:#141412;margin:0;padding:16px;}"
                + ".card{background:#FFFFFF;border:1px solid #E2E2DA;border-radius:14px;padding:18px;}"
                + "h3{margin:0 0 8px 0;font-size:18px;}p{margin:6px 0;color:#64645C;font-size:14px;}"
                + "#report-status{color:#141412;font-weight:600;margin:12px 0 16px 0;}"
                + "button{background:#006A0D;color:#FFFFFF;border:0;border-radius:10px;padding:12px 16px;font-size:14px;font-weight:600;width:100%;}"
                + "</style></head>"
                + "<body><div class='card'><h3>TaskFlow Billing &amp; Sync Report</h3>"
                + "<p id='tenant-id'>Session: " + sessionId + "</p>"
                + "<p id='report-status'>Loading report...</p>"
                + "<button id='export-csv-btn' onclick=\"document.getElementById('report-status').textContent='Exported CSV'\">Export Report</button>"
                + "</div><script>setTimeout(function(){document.getElementById('report-status').textContent='Ready: 3 active tasks';}," + delayMs + ");</script>"
                + "</body></html>";
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
        contentContainer.addView(webView, matchParentLp());
    }

    private void showBugModesDialog() {
        final String[] allModes = {
                "auth-expiry", "cross-tenant-deeplink", "sensitive-log-leak",
                "missing-a11y-id", "dom-reorder", "slow-hydration", "stale-toast",
                "permission-deny-loop", "webview-delay", "api-500",
                "small-screen-clip", "race-condition", "background-anr-crash"
        };
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = paddedColumn();
        for (String mode : allModes) {
            CheckBox cb = new CheckBox(this);
            cb.setText(mode);
            cb.setContentDescription("bug-toggle-" + mode);
            cb.setChecked(bugModes.contains(mode));
            cb.setTextSize(14);
            cb.setTypeface(Typeface.MONOSPACE);
            cb.setTextColor(Color.parseColor(COLOR_TEXT));
            cb.setPadding(dp(8), dp(6), dp(8), dp(6));
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) bugModes.add(mode);
                else bugModes.remove(mode);
                networkBanner = bugModes.contains("api-500")
                        ? "HTTP 500 from API sandbox — offline retry queue active"
                        : null;
                saveBugModes();
            });
            list.addView(cb);
        }
        scroll.addView(list);
        new AlertDialog.Builder(this)
                .setTitle("Opt-In Bug Modes")
                .setView(scroll)
                .setPositiveButton("Done", (d, w) -> renderActiveTab())
                .show();
    }

    private GradientDrawable roundedRect(int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            gd.setStroke(dp(strokeDp), stroke);
        }
        return gd;
    }

    private RippleDrawable ripplePill(int fill, int stroke, int strokeDp, int radiusDp, int rippleColor) {
        GradientDrawable content = roundedRect(fill, stroke, strokeDp, radiusDp);
        GradientDrawable mask = roundedRect(Color.WHITE, Color.TRANSPARENT, 0, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private void stylePrimaryButton(Button btn) {
        btn.setAllCaps(false);
        btn.setStateListAnimator(null);
        btn.setElevation(0);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextSize(14);
        btn.setTextColor(Color.WHITE);
        btn.setBackground(ripplePill(Color.parseColor(COLOR_ACCENT), Color.parseColor(COLOR_ACCENT), 0, 10, 0x33FFFFFF));
        btn.setPadding(dp(16), dp(12), dp(16), dp(12));
        btn.setMinimumHeight(dp(44));
        btn.setMinHeight(dp(44));
        btn.setMinimumWidth(0);
        btn.setMinWidth(0);
    }

    private void styleSecondaryButton(Button btn) {
        btn.setAllCaps(false);
        btn.setStateListAnimator(null);
        btn.setElevation(0);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextSize(14);
        btn.setTextColor(Color.parseColor(COLOR_TEXT));
        btn.setBackground(ripplePill(Color.parseColor(COLOR_SURFACE), Color.parseColor(COLOR_INPUT_BORDER), 1, 10, 0x1A000000));
        btn.setPadding(dp(14), dp(10), dp(14), dp(10));
        btn.setMinimumHeight(dp(42));
        btn.setMinHeight(dp(42));
        btn.setMinimumWidth(0);
        btn.setMinWidth(0);
    }

    private void styleChipButton(Button btn, boolean highlight, int fill, int stroke, int textColor) {
        btn.setAllCaps(false);
        btn.setStateListAnimator(null);
        btn.setElevation(0);
        btn.setTextSize(13);
        btn.setTypeface(highlight ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        btn.setTextColor(textColor);
        btn.setBackground(ripplePill(fill, stroke, 1, 20, 0x1A000000));
        btn.setPadding(dp(12), dp(6), dp(12), dp(6));
        btn.setMinimumHeight(dp(36));
        btn.setMinHeight(dp(36));
        btn.setMinimumWidth(0);
        btn.setMinWidth(0);
    }

    private void styleDangerGhostButton(Button btn) {
        btn.setAllCaps(false);
        btn.setStateListAnimator(null);
        btn.setElevation(0);
        btn.setTextSize(12);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(Color.parseColor(COLOR_DANGER));
        btn.setBackground(ripplePill(Color.parseColor(COLOR_DANGER_SOFT), Color.parseColor(COLOR_DANGER_BORDER), 1, 8, 0x22B42318));
        btn.setPadding(dp(12), dp(6), dp(12), dp(6));
        btn.setMinimumHeight(dp(34));
        btn.setMinHeight(dp(34));
        btn.setMinimumWidth(0);
        btn.setMinWidth(0);
    }

    private void styleInput(EditText et) {
        et.setBackground(roundedRect(Color.parseColor(COLOR_SURFACE), Color.parseColor(COLOR_INPUT_BORDER), 1, 10));
        et.setPadding(dp(14), dp(12), dp(14), dp(12));
        et.setTextSize(15);
        et.setTextColor(Color.parseColor(COLOR_TEXT));
        et.setHintTextColor(Color.parseColor("#8A8A80"));
        et.setMinimumHeight(dp(46));
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedRect(Color.parseColor(COLOR_SURFACE), Color.parseColor(COLOR_BORDER), 1, 14));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setElevation(dp(1));
        return card;
    }

    private View makeDivider() {
        View line = new View(this);
        line.setBackgroundColor(Color.parseColor(COLOR_BORDER));
        line.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        return line;
    }

    private void applyPriorityBadgeStyle(TextView tv, String priority) {
        int fill;
        int stroke;
        int text;
        if ("high".equalsIgnoreCase(priority)) {
            fill = Color.parseColor(COLOR_DANGER_SOFT);
            stroke = Color.parseColor(COLOR_DANGER_BORDER);
            text = Color.parseColor(COLOR_DANGER);
        } else if ("medium".equalsIgnoreCase(priority)) {
            fill = Color.parseColor(COLOR_WARN_SOFT);
            stroke = Color.parseColor(COLOR_WARN_BORDER);
            text = Color.parseColor(COLOR_WARN);
        } else {
            fill = Color.parseColor("#EFF6FF");
            stroke = Color.parseColor("#BFDBFE");
            text = Color.parseColor("#1D4ED8");
        }
        tv.setBackground(roundedRect(fill, stroke, 1, 6));
        tv.setTextColor(text);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
    }

    private LinearLayout paddedColumn() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(12), dp(12), dp(12));
        return col;
    }

    private LinearLayout.LayoutParams matchParentLp() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
