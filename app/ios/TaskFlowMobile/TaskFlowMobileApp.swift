import SwiftUI
import WebKit

@main
struct TaskFlowMobileApp: App {
    @StateObject private var store = TaskFlowStore()

    var body: some Scene {
        WindowGroup {
            ContentView(store: store)
                .onOpenURL { url in
                    store.handleDeepLink(url)
                }
        }
    }
}

struct TaskItem: Identifiable, Equatable {
    let id: String
    var title: String
    var priority: String
    var tenant: String
    var archived: Bool = false
}

final class TaskFlowStore: ObservableObject {
    @Published var selectedTab: Int = 0
    @Published var sessionId: String = "mobile-local-demo"
    @Published var apiBaseUrl: String = "http://127.0.0.1:8787"
    @Published var bugModes: Set<String> = []
    @Published var email: String = ""
    @Published var password: String = ""
    @Published var currentRole: String? = nil
    @Published var authStatus: String = "Signed out"
    @Published var isLoadingTasks: Bool = false
    @Published var toastMessage: String? = nil
    @Published var permissionStatus: String = "Not requested"
    @Published var confirmStatus: String = "Idle"
    @Published var networkBanner: String? = nil
    @Published var deepLinkBanner: String? = nil
    private static let bugModesDefaultsKey = "taskflow_bug_modes"

    @Published var tasks: [TaskItem] = [
        TaskItem(id: "TF-101", title: "Verify W3C capabilities", priority: "high", tenant: "tenant-a"),
        TaskItem(id: "TF-102", title: "Replace brittle XPath selectors", priority: "medium", tenant: "tenant-a"),
        TaskItem(id: "TF-103", title: "Mask sensitive login logs", priority: "high", tenant: "tenant-a")
    ]

    init() {
        let envModes = ProcessInfo.processInfo.environment["TASKFLOW_BUG_MODES"]
        let raw = envModes ?? UserDefaults.standard.string(forKey: Self.bugModesDefaultsKey) ?? ""
        let parsed = raw.split(separator: ",").map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
        bugModes = Set(parsed)
        networkBanner = bugModes.contains("api-500")
            ? "HTTP 500 from API sandbox — offline retry queue active"
            : nil
    }

    private func persistBugModes() {
        UserDefaults.standard.set(bugModes.sorted().joined(separator: ","), forKey: Self.bugModesDefaultsKey)
    }

    func hasBug(_ mode: String) -> Bool {
        bugModes.contains(mode)
    }

    func toggleBug(_ mode: String) {
        if bugModes.contains(mode) {
            bugModes.remove(mode)
        } else {
            bugModes.insert(mode)
        }
        if mode == "api-500" && hasBug("api-500") {
            networkBanner = "HTTP 500 from API sandbox — offline retry queue active"
        } else if !hasBug("api-500") {
            networkBanner = nil
        }
        persistBugModes()
    }

    func fillRole(_ role: String) {
        email = "\(role)@taskflow.local"
        password = "TaskFlow-\(role)-Pass1!"
    }

    func signIn() {
        guard !email.isEmpty, !password.isEmpty else {
            authStatus = "Email and password required"
            return
        }
        if hasBug("sensitive-log-leak") {
            NSLog("[TaskFlow][DEBUG_LEAK] email=%@ password=%@", email, password)
        }
        if hasBug("auth-expiry") {
            currentRole = nil
            authStatus = "Session expired (auth-expiry bug mode)"
            return
        }
        currentRole = email.components(separatedBy: "@").first ?? "member"
        authStatus = "Signed in as \(currentRole ?? "member")"
        selectedTab = 1
        refreshTasks()
    }

    func signInBiometric() {
        fillRole("member")
        currentRole = "member"
        authStatus = "Signed in via Biometric Stub (member)"
        selectedTab = 1
        refreshTasks()
    }

    func refreshTasks() {
        if hasBug("api-500") {
            networkBanner = "HTTP 500 from API sandbox — offline retry queue active"
            return
        }
        networkBanner = nil
        if hasBug("slow-hydration") {
            isLoadingTasks = true
            DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) {
                self.isLoadingTasks = false
                if self.hasBug("dom-reorder") {
                    self.tasks.reverse()
                }
            }
        } else if hasBug("dom-reorder") {
            tasks.reverse()
        }
        if hasBug("background-anr-crash") {
            NSLog("[TaskFlow][FATAL_WORKER] Simulated background sync ANR / exception in background-anr-crash mode")
        }
    }

    func addTask(title: String, priority: String) {
        let trimmed = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let newId = "TF-\(Int.random(in: 200...999))"
        if hasBug("race-condition") && tasks.contains(where: { $0.title == trimmed }) {
            showToast("Race conflict: duplicate write")
            return
        }
        tasks.insert(TaskItem(id: newId, title: trimmed, priority: priority, tenant: "tenant-a"), at: 0)
        showToast("Created \(newId)")
    }

    func archiveTask(_ id: String) {
        if let idx = tasks.firstIndex(where: { $0.id == id }) {
            tasks[idx].archived = true
            showToast("Archived \(id)")
        }
    }

    func showToast(_ msg: String) {
        toastMessage = msg
        let delay: Double = hasBug("stale-toast") ? 0.9 : 2.5
        DispatchQueue.main.asyncAfter(deadline: .now() + delay) {
            if self.toastMessage == msg {
                self.toastMessage = nil
            }
        }
    }

    func handleDeepLink(_ url: URL) {
        guard url.scheme == "taskflow" else { return }
        let host = url.host ?? ""
        let path = url.path.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        if host == "bug-mode", let comps = URLComponents(url: url, resolvingAgainstBaseURL: false),
           let modeVal = comps.queryItems?.first(where: { $0.name == "mode" })?.value {
            bugModes = Set(modeVal.split(separator: ",").map { String($0) }.filter { !$0.isEmpty })
            networkBanner = bugModes.contains("api-500")
                ? "HTTP 500 from API sandbox — offline retry queue active"
                : nil
            persistBugModes()
            deepLinkBanner = "Bug modes set: \(bugModes.sorted().joined(separator: ", "))"
            return
        }
        if host == "session", !path.isEmpty {
            sessionId = path
            deepLinkBanner = "Session set: \(path)"
            return
        }
        if host == "tasks" {
            selectedTab = 1
            if path == "tenant-b-secret" {
                if hasBug("cross-tenant-deeplink") {
                    deepLinkBanner = "BUG: Opened Tenant-B Secret Task via deep link!"
                } else {
                    deepLinkBanner = "Access denied: cross-tenant deep link blocked"
                }
            } else {
                deepLinkBanner = "Deep-linked to task: \(path)"
            }
        }
    }
}

struct ContentView: View {
    @ObservedObject var store: TaskFlowStore
    @State private var showCreateSheet = false
    @State private var showConfirmAlert = false
    @State private var showBugSheet = false

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Text("TaskFlow // \(store.sessionId)")
                    .font(.caption.monospaced())
                    .accessibilityIdentifier("session-header")
                Spacer()
                Button("Bug Modes (\(store.bugModes.count))") {
                    showBugSheet = true
                }
                .font(.caption)
                .accessibilityIdentifier("open-bug-modes")
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(Color(.secondarySystemBackground))

            if let banner = store.networkBanner {
                HStack {
                    Text(banner).font(.caption).accessibilityIdentifier("offline-retry-banner")
                    Spacer()
                    Button("Retry") { store.refreshTasks() }
                        .font(.caption.bold())
                        .accessibilityIdentifier("retry-sync-btn")
                }
                .padding(8)
                .background(Color.orange.opacity(0.2))
            }

            if let dl = store.deepLinkBanner {
                Text(dl)
                    .font(.caption)
                    .padding(8)
                    .frame(maxWidth: .infinity)
                    .background(Color.blue.opacity(0.15))
                    .accessibilityIdentifier("deeplink-banner")
            }

            TabView(selection: $store.selectedTab) {
                LoginView(store: store)
                    .tabItem { Label("Login", systemImage: "person.badge.key").accessibilityIdentifier("login-tab") }
                    .tag(0)

                TasksView(store: store, showCreateSheet: $showCreateSheet)
                    .tabItem { Label("Tasks", systemImage: "checklist").accessibilityIdentifier("tasks-tab") }
                    .tag(1)

                DialogsView(store: store, showConfirmAlert: $showConfirmAlert)
                    .tabItem { Label("Dialogs", systemImage: "exclamationmark.bubble").accessibilityIdentifier("dialogs-tab") }
                    .tag(2)

                WebViewScreen(store: store)
                    .tabItem { Label("Report", systemImage: "globe").accessibilityIdentifier("webview-tab") }
                    .tag(3)
            }
        }
        .sheet(isPresented: $showCreateSheet) {
            CreateTaskSheet(store: store, isPresented: $showCreateSheet)
        }
        .sheet(isPresented: $showBugSheet) {
            BugModeSheet(store: store, isPresented: $showBugSheet)
        }
        .alert("Archive Workspace?", isPresented: $showConfirmAlert) {
            Button("Cancel", role: .cancel) { store.confirmStatus = "Cancelled" }
            Button("Confirm", role: .destructive) { store.confirmStatus = "Confirmed" }
        } message: {
            Text("Confirm this native iOS dialog check.")
        }
    }
}

struct LoginView: View {
    @ObservedObject var store: TaskFlowStore

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text("TaskFlow Mobile Login").font(.title2.bold())
                HStack(spacing: 8) {
                    Button("Admin") { store.fillRole("admin") }.accessibilityIdentifier("role-admin")
                    Button("Member") { store.fillRole("member") }.accessibilityIdentifier("role-member")
                    Button("Viewer") { store.fillRole("viewer") }.accessibilityIdentifier("role-viewer")
                }
                .buttonStyle(.bordered)

                TextField("Email", text: $store.email)
                    .textFieldStyle(.roundedBorder)
                    .textInputAutocapitalization(.never)
                    .accessibilityIdentifier("email-input")

                SecureField("Password", text: $store.password)
                    .textFieldStyle(.roundedBorder)
                    .accessibilityIdentifier("password-input")

                Button("Sign In") { store.signIn() }
                    .buttonStyle(.borderedProminent)
                    .accessibilityIdentifier("login-submit")

                Button("Biometric Stub Sign In") { store.signInBiometric() }
                    .buttonStyle(.bordered)
                    .accessibilityIdentifier("biometric-login-btn")

                Text(store.authStatus)
                    .font(.footnote.monospaced())
                    .accessibilityIdentifier("auth-status")
            }
            .padding()
        }
    }
}

struct TasksView: View {
    @ObservedObject var store: TaskFlowStore
    @Binding var showCreateSheet: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Tasks").font(.title2.bold())
                Spacer()
                Button("Refresh") { store.refreshTasks() }
                    .buttonStyle(.bordered)
                    .accessibilityIdentifier("refresh-tasks-btn")
                Button("+ New Task") { showCreateSheet = true }
                    .buttonStyle(.borderedProminent)
                    .accessibilityIdentifier("open-create-task")
            }
            .padding(.horizontal)
            .padding(.top, 8)

            if let toast = store.toastMessage {
                Text(toast)
                    .font(.caption.bold())
                    .padding(8)
                    .frame(maxWidth: .infinity)
                    .background(Color.green.opacity(0.2))
                    .accessibilityIdentifier("status-toast")
            }

            if store.isLoadingTasks {
                ProgressView("Loading tasks...")
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .accessibilityIdentifier("tasks-loading")
            } else {
                List {
                    ForEach(store.tasks.filter { !$0.archived }) { task in
                        VStack(alignment: .leading, spacing: 4) {
                            Text(task.title).font(.headline)
                                .accessibilityIdentifier(store.hasBug("missing-a11y-id") ? "" : "task-title-\(task.id)")
                            HStack {
                                Text("\(task.id) • \(task.priority)").font(.caption).foregroundColor(.secondary)
                                Spacer()
                                Button("Archive") { store.archiveTask(task.id) }
                                    .font(.caption)
                                    .accessibilityIdentifier("task-archive-\(task.id)")
                            }
                        }
                        .accessibilityIdentifier(store.hasBug("missing-a11y-id") ? "" : "task-card-\(task.id)")
                        .contextMenu {
                            Button("Archive Task") { store.archiveTask(task.id) }
                        }
                    }
                }
                .accessibilityIdentifier("tasks-scroll-list")
                .refreshable {
                    store.refreshTasks()
                }
            }
        }
    }
}

struct CreateTaskSheet: View {
    @ObservedObject var store: TaskFlowStore
    @Binding var isPresented: Bool
    @State private var title: String = ""
    @State private var priority: String = "medium"

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    TextField("Task title", text: $title)
                        .textFieldStyle(.roundedBorder)
                        .accessibilityIdentifier("task-title-input")
                    Picker("Priority", selection: $priority) {
                        Text("Low").tag("low")
                        Text("Medium").tag("medium")
                        Text("High").tag("high")
                    }
                    .pickerStyle(.segmented)
                    .accessibilityIdentifier("task-priority-picker")

                    if store.hasBug("small-screen-clip") {
                        Spacer().frame(height: 620)
                    }

                    Button("Save Task") {
                        store.addTask(title: title, priority: priority)
                        isPresented = false
                    }
                    .buttonStyle(.borderedProminent)
                    .accessibilityIdentifier("save-task-btn")
                }
                .padding()
            }
            .navigationTitle("Create Task")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { isPresented = false }
                }
            }
        }
    }
}

struct DialogsView: View {
    @ObservedObject var store: TaskFlowStore
    @Binding var showConfirmAlert: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Permissions & Native Dialogs").font(.title2.bold())
            Button("Request Camera Permission") {
                if store.hasBug("permission-deny-loop") {
                    store.permissionStatus = "Denied (permission-deny-loop active)"
                } else {
                    store.permissionStatus = "Granted (simulated)"
                }
            }
            .buttonStyle(.borderedProminent)
            .accessibilityIdentifier("request-permission-btn")

            Text("Permission: \(store.permissionStatus)")
                .font(.footnote.monospaced())
                .accessibilityIdentifier("permission-status")

            Button("Open Native Confirm Dialog") {
                showConfirmAlert = true
            }
            .buttonStyle(.bordered)
            .accessibilityIdentifier("open-confirm-dialog")

            Text("Dialog result: \(store.confirmStatus)")
                .font(.footnote.monospaced())
                .accessibilityIdentifier("confirm-status")

            Spacer()
        }
        .padding()
    }
}

struct WebViewScreen: View {
    @ObservedObject var store: TaskFlowStore

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Hybrid WebView Report").font(.headline).padding(.horizontal)
            HybridWebView(delayMs: store.hasBug("webview-delay") ? 2000 : 50, sessionId: store.sessionId)
                .accessibilityIdentifier("hybrid-webview")
        }
    }
}

struct HybridWebView: UIViewRepresentable {
    let delayMs: Int
    let sessionId: String

    func makeUIView(context: Context) -> WKWebView {
        let webView = WKWebView()
        if #available(iOS 16.4, *) {
            webView.isInspectable = true
        }
        let html = """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <style>body{font-family:-apple-system,sans-serif;padding:16px;}button{padding:10px 14px;}</style></head>
        <body>
          <h3>TaskFlow Billing & Sync Report</h3>
          <p id="tenant-id">Session: \(sessionId)</p>
          <p id="report-status">Loading report...</p>
          <button id="export-csv-btn" onclick="document.getElementById('report-status').textContent='Exported CSV'">Export Report</button>
          <script>
            setTimeout(function() {
              document.getElementById('report-status').textContent = 'Ready: 3 active tasks';
            }, \(delayMs));
          </script>
        </body></html>
        """
        webView.loadHTMLString(html, baseURL: nil)
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}
}

struct BugModeSheet: View {
    @ObservedObject var store: TaskFlowStore
    @Binding var isPresented: Bool
    private let modes = [
        "auth-expiry", "cross-tenant-deeplink", "sensitive-log-leak",
        "missing-a11y-id", "dom-reorder", "slow-hydration", "stale-toast",
        "permission-deny-loop", "webview-delay", "api-500",
        "small-screen-clip", "race-condition", "background-anr-crash"
    ]

    var body: some View {
        NavigationView {
            List(modes, id: \.self) { mode in
                Toggle(mode, isOn: Binding(
                    get: { store.hasBug(mode) },
                    set: { _ in store.toggleBug(mode) }
                ))
                .accessibilityIdentifier("bug-toggle-\(mode)")
            }
            .navigationTitle("Opt-In Bug Modes")
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { isPresented = false }
                }
            }
        }
    }
}
