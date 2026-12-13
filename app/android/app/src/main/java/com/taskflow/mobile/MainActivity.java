package com.taskflow.mobile;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Insets;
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
    }

    private void buildRootShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F4F4F0"));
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
        header.setPadding(dp(12), dp(8), dp(12), dp(8));
        header.setBackgroundColor(Color.parseColor("#EAEAE4"));

        sessionHeaderView = new TextView(this);
        sessionHeaderView.setContentDescription("session-header");
        sessionHeaderView.setTextSize(12);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(sessionHeaderView, headerLp);

        bugModesButton = new Button(this);
        bugModesButton.setContentDescription("open-bug-modes");
        bugModesButton.setOnClickListener(v -> showBugModesDialog());
        header.addView(bugModesButton);
        root.addView(header);

        networkBannerLayout = new LinearLayout(this);
        networkBannerLayout.setOrientation(LinearLayout.HORIZONTAL);
        networkBannerLayout.setGravity(Gravity.CENTER_VERTICAL);
        networkBannerLayout.setPadding(dp(12), dp(8), dp(12), dp(8));
        networkBannerLayout.setBackgroundColor(Color.parseColor("#FFE2BF"));
        networkBannerText = new TextView(this);
        networkBannerText.setContentDescription("offline-retry-banner");
        networkBannerLayout.addView(networkBannerText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button retryBtn = new Button(this);
        retryBtn.setText("Retry");
        retryBtn.setContentDescription("retry-sync-btn");
        retryBtn.setOnClickListener(v -> refreshTasks());
        networkBannerLayout.addView(retryBtn);
        root.addView(networkBannerLayout);

        deepLinkBannerView = new TextView(this);
        deepLinkBannerView.setContentDescription("deeplink-banner");
        deepLinkBannerView.setPadding(dp(12), dp(8), dp(12), dp(8));
        deepLinkBannerView.setBackgroundColor(Color.parseColor("#DCEBFF"));
        root.addView(deepLinkBannerView);

        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(contentContainer, contentLp);

        LinearLayout navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(Color.parseColor("#111111"));
        String[] labels = {"Login", "Tasks", "Dialogs", "Report"};
        String[] a11yIds = {"login-tab", "tasks-tab", "dialogs-tab", "webview-tab"};
        for (int i = 0; i < labels.length; i++) {
            final int tabIndex = i;
            Button tabBtn = new Button(this);
            tabBtn.setText(labels[i]);
            tabBtn.setContentDescription(a11yIds[i]);
            tabBtn.setTextColor(Color.WHITE);
            tabBtn.setBackgroundColor(Color.TRANSPARENT);
            tabBtn.setOnClickListener(v -> {
                activeTab = tabIndex;
                renderActiveTab();
            });
            navBar.addView(tabBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(navBar);

        setContentView(root);
        updateHeader();
    }

    private void updateHeader() {
        sessionHeaderView.setText("TaskFlow // " + sessionId);
        bugModesButton.setText("Bugs (" + bugModes.size() + ")");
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

    private void renderActiveTab() {
        updateHeader();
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

        TextView title = new TextView(this);
        title.setText("TaskFlow Mobile Login (" + apiBaseUrl + ")");
        title.setTextSize(18);
        col.addView(title);

        LinearLayout roles = new LinearLayout(this);
        roles.setOrientation(LinearLayout.HORIZONTAL);
        for (String role : Arrays.asList("admin", "member", "viewer")) {
            Button b = new Button(this);
            b.setText(role.substring(0, 1).toUpperCase() + role.substring(1));
            b.setContentDescription("role-" + role);
            b.setOnClickListener(v -> fillRole(role));
            roles.addView(b);
        }
        col.addView(roles);

        emailInput = new EditText(this);
        emailInput.setHint("Email");
        emailInput.setContentDescription("email-input");
        emailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        col.addView(emailInput);

        passwordInput = new EditText(this);
        passwordInput.setHint("Password");
        passwordInput.setContentDescription("password-input");
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        col.addView(passwordInput);

        Button signInBtn = new Button(this);
        signInBtn.setText("Sign In");
        signInBtn.setContentDescription("login-submit");
        signInBtn.setOnClickListener(v -> performLogin());
        col.addView(signInBtn);

        Button bioBtn = new Button(this);
        bioBtn.setText("Biometric Stub Sign In");
        bioBtn.setContentDescription("biometric-login-btn");
        bioBtn.setOnClickListener(v -> {
            fillRole("member");
            currentRole = "member";
            authStatus = "Signed in via Biometric Stub (member)";
            activeTab = 1;
            refreshTasks();
        });
        col.addView(bioBtn);

        authStatusView = new TextView(this);
        authStatusView.setContentDescription("auth-status");
        authStatusView.setText(authStatus);
        col.addView(authStatusView);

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
        topRow.setPadding(dp(12), dp(8), dp(12), dp(8));
        TextView heading = new TextView(this);
        heading.setText("Tasks");
        heading.setTextSize(18);
        topRow.addView(heading, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button refreshBtn = new Button(this);
        refreshBtn.setText("Refresh");
        refreshBtn.setContentDescription("refresh-tasks-btn");
        refreshBtn.setOnClickListener(v -> refreshTasks());
        topRow.addView(refreshBtn);

        Button newBtn = new Button(this);
        newBtn.setText("+ New Task");
        newBtn.setContentDescription("open-create-task");
        newBtn.setOnClickListener(v -> showCreateTaskDialog());
        topRow.addView(newBtn);
        contentContainer.addView(topRow);

        if (toastMessage != null) {
            TextView toastView = new TextView(this);
            toastView.setText(toastMessage);
            toastView.setContentDescription("status-toast");
            toastView.setPadding(dp(12), dp(8), dp(12), dp(8));
            toastView.setBackgroundColor(Color.parseColor("#D5F5DC"));
            contentContainer.addView(toastView);
        }

        if (isLoadingTasks) {
            ProgressBar bar = new ProgressBar(this);
            bar.setContentDescription("tasks-loading");
            contentContainer.addView(bar);
            return;
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setContentDescription("tasks-scroll-list");
        LinearLayout list = paddedColumn();
        boolean missingA11y = bugModes.contains("missing-a11y-id");
        boolean reorder = bugModes.contains("dom-reorder");

        for (TaskItem item : tasks) {
            if (item.archived) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(10), dp(10), dp(10), dp(10));
            card.setBackgroundColor(Color.WHITE);
            if (!missingA11y) {
                card.setContentDescription("task-card-" + item.id);
            }

            TextView title = new TextView(this);
            title.setText(item.title);
            title.setTextSize(16);
            if (!missingA11y) {
                title.setContentDescription("task-title-" + item.id);
            }

            LinearLayout metaRow = new LinearLayout(this);
            metaRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView meta = new TextView(this);
            meta.setText(item.id + " • " + item.priority);
            metaRow.addView(meta, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button archiveBtn = new Button(this);
            archiveBtn.setText("Archive");
            archiveBtn.setContentDescription("task-archive-" + item.id);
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
            card.addView(metaRow);

            card.setOnLongClickListener(v -> {
                item.archived = true;
                showBannerToast("Long-press archived " + item.id);
                return true;
            });

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = dp(8);
            list.addView(card, cardLp);
        }
        scroll.addView(list);
        contentContainer.addView(scroll, matchParentLp());
    }

    private void showCreateTaskDialog() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = paddedColumn();

        EditText titleInput = new EditText(this);
        titleInput.setHint("Task title");
        titleInput.setContentDescription("task-title-input");
        box.addView(titleInput);

        Spinner prioritySpinner = new Spinner(this);
        prioritySpinner.setContentDescription("task-priority-picker");
        prioritySpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"low", "medium", "high"}));
        prioritySpinner.setSelection(1);
        box.addView(prioritySpinner);

        if (bugModes.contains("small-screen-clip")) {
            View spacer = new View(this);
            spacer.setMinimumHeight(dp(640));
            box.addView(spacer);
        }

        Button saveBtn = new Button(this);
        saveBtn.setText("Save Task");
        saveBtn.setContentDescription("save-task-btn");
        box.addView(saveBtn);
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
        LinearLayout col = paddedColumn();
        TextView heading = new TextView(this);
        heading.setText("Permissions & Native Dialogs");
        heading.setTextSize(18);
        col.addView(heading);

        Button permBtn = new Button(this);
        permBtn.setText("Request Camera Permission");
        permBtn.setContentDescription("request-permission-btn");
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
        col.addView(permBtn);

        TextView permText = new TextView(this);
        permText.setText("Permission: " + permissionStatus);
        permText.setContentDescription("permission-status");
        col.addView(permText);

        Button dialogBtn = new Button(this);
        dialogBtn.setText("Open Native Confirm Dialog");
        dialogBtn.setContentDescription("open-confirm-dialog");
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
        col.addView(dialogBtn);

        TextView confirmText = new TextView(this);
        confirmText.setText("Dialog result: " + confirmStatus);
        confirmText.setContentDescription("confirm-status");
        col.addView(confirmText);

        contentContainer.addView(col, matchParentLp());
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
                + "<style>body{font-family:sans-serif;padding:16px;}button{padding:10px 14px;}</style></head>"
                + "<body><h3>TaskFlow Billing &amp; Sync Report</h3>"
                + "<p id='tenant-id'>Session: " + sessionId + "</p>"
                + "<p id='report-status'>Loading report...</p>"
                + "<button id='export-csv-btn' onclick=\"document.getElementById('report-status').textContent='Exported CSV'\">Export Report</button>"
                + "<script>setTimeout(function(){document.getElementById('report-status').textContent='Ready: 3 active tasks';}," + delayMs + ");</script>"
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
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) bugModes.add(mode);
                else bugModes.remove(mode);
                networkBanner = bugModes.contains("api-500")
                        ? "HTTP 500 from API sandbox — offline retry queue active"
                        : null;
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
