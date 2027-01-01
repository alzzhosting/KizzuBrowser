package com.kizzubrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.GeckoView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    private static final String PREFS_NAME = "kizzu_prefs";
    private static final String KEY_SAVED_TABS = "saved_tabs";
    private static final String HOME_MARKER = "kizzu://home";

    static class BrowserTab {
        String url;
        String title;
        GeckoSession session;
        boolean canGoBack = false;
        boolean canGoForward = false;
        final AtomicInteger blocked = new AtomicInteger(0);

        BrowserTab(String url, String title, GeckoSession session) {
            this.url = url;
            this.title = title;
            this.session = session;
        }
    }

    private static GeckoRuntime sRuntime;

    private FrameLayout webViewContainer;
    private GeckoView geckoView;
    private ScrollView homePage;
    private EditText urlBar;
    private EditText homeSearchBar;
    private ProgressBar progressBar;
    private TextView txtBlockedCount;
    private TextView txtTabCount;
    private ImageView imgShield;

    private final List<BrowserTab> tabs = new ArrayList<>();
    private int currentTabIndex = 0;
    private boolean shieldEnabled = true;
    private boolean desktopMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webViewContainer = findViewById(R.id.webViewContainer);
        homePage = findViewById(R.id.homePage);
        urlBar = findViewById(R.id.urlBar);
        homeSearchBar = findViewById(R.id.homeSearchBar);
        progressBar = findViewById(R.id.progressBar);
        txtBlockedCount = findViewById(R.id.txtBlockedCount);
        txtTabCount = findViewById(R.id.txtTabCount);
        imgShield = findViewById(R.id.imgShield);

        // Pasang GeckoView di dalam container
        geckoView = new GeckoView(this);
        webViewContainer.addView(geckoView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        if (sRuntime == null) {
            GeckoRuntimeSettings settings = new GeckoRuntimeSettings.Builder()
                    .javaScriptEnabled(true)
                    .consoleOutput(false)
                    .build();
            sRuntime = GeckoRuntime.create(this, settings);
        }

        FrameLayout btnShield = findViewById(R.id.btnShield);
        ImageButton btnMenu = findViewById(R.id.btnMenu);
        ImageButton btnHome = findViewById(R.id.btnHome);
        ImageButton btnNewTab = findViewById(R.id.btnNewTab);
        FrameLayout btnTabs = findViewById(R.id.btnTabs);

        loadSavedTabs();

        urlBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                navigateCurrentTab(urlBar.getText().toString().trim());
                return true;
            }
            return false;
        });

        homeSearchBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                String q = homeSearchBar.getText().toString().trim();
                homeSearchBar.setText("");
                navigateCurrentTab(q);
                return true;
            }
            return false;
        });

        findViewById(R.id.scGoogle).setOnClickListener(v -> navigateCurrentTab("https://search.brave.com"));
        findViewById(R.id.scYoutube).setOnClickListener(v -> navigateCurrentTab("https://m.youtube.com"));
        findViewById(R.id.scGithub).setOnClickListener(v -> navigateCurrentTab("https://github.com"));
        findViewById(R.id.scWikipedia).setOnClickListener(v -> navigateCurrentTab("https://id.wikipedia.org"));
        findViewById(R.id.scReddit).setOnClickListener(v -> navigateCurrentTab("https://www.reddit.com"));
        findViewById(R.id.scX).setOnClickListener(v -> navigateCurrentTab("https://x.com"));

        btnShield.setOnClickListener(v -> {
            shieldEnabled = !shieldEnabled;
            imgShield.setColorFilter(shieldEnabled ? Color.parseColor("#FF6B35") : Color.parseColor("#6B7280"));
            txtBlockedCount.setVisibility(shieldEnabled ? View.VISIBLE : View.GONE);
            Toast.makeText(this, shieldEnabled ? "Kizzu Shield (Rust): AKTIF" : "Kizzu Shield: NONAKTIF", Toast.LENGTH_SHORT).show();
            BrowserTab tab = getCurrentTab();
            if (tab != null && !HOME_MARKER.equals(tab.url)) tab.session.reload();
        });

        btnMenu.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, v);
            menu.getMenu().add(0, 1, 0, "Refresh");
            menu.getMenu().add(0, 2, 1, "Maju");
            menu.getMenu().add(0, 3, 2, "Tab Baru");
            menu.getMenu().add(0, 4, 3, desktopMode ? "Mode Mobile" : "Mode Desktop");
            menu.getMenu().add(0, 5, 4, "Tutup Tab Ini");
            menu.setOnMenuItemClickListener(item -> {
                BrowserTab tab = getCurrentTab();
                switch (item.getItemId()) {
                    case 1:
                        if (tab != null && !HOME_MARKER.equals(tab.url)) tab.session.reload();
                        break;
                    case 2:
                        if (tab != null && tab.canGoForward) tab.session.goForward();
                        break;
                    case 3:
                        createNewTab(HOME_MARKER, true);
                        break;
                    case 4:
                        desktopMode = !desktopMode;
                        applyDesktopMode();
                        Toast.makeText(this, desktopMode ? "Mode Desktop Aktif" : "Mode Mobile Aktif", Toast.LENGTH_SHORT).show();
                        break;
                    case 5:
                        closeTab(currentTabIndex);
                        break;
                }
                return true;
            });
            menu.show();
        });

        btnHome.setOnClickListener(v -> {
            BrowserTab tab = getCurrentTab();
            if (tab != null) {
                tab.url = HOME_MARKER;
                tab.title = "Beranda Kizzu";
                tab.blocked.set(0);
                showCurrentTab();
                saveTabs();
            }
        });
        btnNewTab.setOnClickListener(v -> createNewTab(HOME_MARKER, true));
        btnTabs.setOnClickListener(v -> showTabSwitcherDialog());
    }

    private BrowserTab getCurrentTab() {
        if (tabs.isEmpty()) return null;
        if (currentTabIndex < 0 || currentTabIndex >= tabs.size()) currentTabIndex = 0;
        return tabs.get(currentTabIndex);
    }

    private GeckoSession createConfiguredSession(BrowserTab tab) {
        GeckoSessionSettings settings = new GeckoSessionSettings.Builder()
                .useTrackingProtection(true)
                .userAgentMode(desktopMode ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP : GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
                .build();

        GeckoSession session = new GeckoSession(settings);
        session.open(sRuntime);

        session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s, LoadRequest request) {
                if (shieldEnabled && AdBlockEngine.isAdUrl(request.uri)) {
                    int count = tab.blocked.incrementAndGet();
                    if (getCurrentTab() == tab) {
                        runOnUiThread(() -> txtBlockedCount.setText(count > 99 ? "99+" : String.valueOf(count)));
                    }
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW);
            }

            @Override
            public void onLocationChange(GeckoSession s, String url, List<GeckoSession.PermissionDelegate.ContentPermission> perms, Boolean hasUserGesture) {
                if (url != null) {
                    tab.url = url;
                    if (getCurrentTab() == tab && !urlBar.hasFocus()) {
                        runOnUiThread(() -> urlBar.setText(url));
                    }
                    saveTabs();
                }
            }

            @Override
            public void onCanGoBack(GeckoSession s, boolean canGoBack) {
                tab.canGoBack = canGoBack;
            }

            @Override
            public void onCanGoForward(GeckoSession s, boolean canGoForward) {
                tab.canGoForward = canGoForward;
            }
        });

        session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override
            public void onProgressChange(GeckoSession s, int progress) {
                if (getCurrentTab() == tab && !HOME_MARKER.equals(tab.url)) {
                    runOnUiThread(() -> {
                        if (progress < 100) {
                            progressBar.setVisibility(View.VISIBLE);
                            progressBar.setProgress(progress);
                        } else {
                            progressBar.setVisibility(View.GONE);
                        }
                    });
                }
            }
        });

        session.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override
            public void onTitleChange(GeckoSession s, String title) {
                if (title != null && !title.isEmpty()) {
                    tab.title = title;
                }
            }
        });

        return session;
    }

    private void createNewTab(String url, boolean switchTo) {
        BrowserTab tab = new BrowserTab(url, "Tab Baru", null);
        tab.session = createConfiguredSession(tab);
        tabs.add(tab);
        if (!HOME_MARKER.equals(url)) {
            tab.session.loadUri(url);
        }
        if (switchTo) {
            currentTabIndex = tabs.size() - 1;
            showCurrentTab();
        }
        updateTabCount();
        saveTabs();
    }

    private void showCurrentTab() {
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;
        updateTabCount();
        int count = tab.blocked.get();
        txtBlockedCount.setText(count > 99 ? "99+" : String.valueOf(count));

        if (HOME_MARKER.equals(tab.url)) {
            webViewContainer.setVisibility(View.GONE);
            homePage.setVisibility(View.VISIBLE);
            progressBar.setVisibility(View.GONE);
            urlBar.setText("");
        } else {
            homePage.setVisibility(View.GONE);
            webViewContainer.setVisibility(View.VISIBLE);
            geckoView.setSession(tab.session);
            urlBar.setText(tab.url);
        }
    }

    private void navigateCurrentTab(String input) {
        if (input == null || input.isEmpty()) return;
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;
        tab.blocked.set(0);
        txtBlockedCount.setText("0");
        String target = input;
        if (!target.startsWith("http://") && !target.startsWith("https://")) {
            if (target.contains(".") && !target.contains(" ")) {
                target = "https://" + target;
            } else {
                target = "https://search.brave.com/search?q=" + target.replace(" ", "+");
            }
        }
        tab.url = target;
        urlBar.clearFocus();
        showCurrentTab();
        tab.session.loadUri(target);
        saveTabs();
    }

    private void closeTab(int index) {
        if (tabs.size() <= 1) {
            BrowserTab tab = tabs.get(0);
            tab.url = HOME_MARKER;
            tab.title = "Beranda Kizzu";
            tab.blocked.set(0);
            showCurrentTab();
            saveTabs();
            return;
        }
        BrowserTab removed = tabs.remove(index);
        removed.session.close();
        if (currentTabIndex >= tabs.size()) {
            currentTabIndex = tabs.size() - 1;
        }
        showCurrentTab();
        saveTabs();
    }

    private void showTabSwitcherDialog() {
        String[] labels = new String[tabs.size()];
        for (int i = 0; i < tabs.size(); i++) {
            BrowserTab t = tabs.get(i);
            String prefix = (i == currentTabIndex) ? "● " : "";
            String name = (t.title != null && !t.title.isEmpty()) ? t.title : t.url;
            if (HOME_MARKER.equals(t.url)) name = "Beranda Kizzu";
            labels[i] = prefix + name;
        }

        new AlertDialog.Builder(this)
                .setTitle("Tab Terbuka (" + tabs.size() + ")")
                .setItems(labels, (dialog, which) -> {
                    currentTabIndex = which;
                    showCurrentTab();
                })
                .setPositiveButton("+ Tab Baru", (d, w) -> createNewTab(HOME_MARKER, true))
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void applyDesktopMode() {
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;
        tab.session.getSettings().setUserAgentMode(
                desktopMode ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
        if (!HOME_MARKER.equals(tab.url)) tab.session.reload();
    }

    private void updateTabCount() {
        txtTabCount.setText(String.valueOf(tabs.size()));
    }

    private void saveTabs() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tabs.size(); i++) {
            if (i > 0) sb.append("|||");
            sb.append(tabs.get(i).url);
        }
        prefs.edit().putString(KEY_SAVED_TABS, sb.toString()).apply();
    }

    private void loadSavedTabs() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String saved = prefs.getString(KEY_SAVED_TABS, "");
        if (saved == null || saved.isEmpty()) {
            createNewTab(HOME_MARKER, true);
            return;
        }
        String[] urls = saved.split("\\|\\|\\|");
        for (String u : urls) {
            if (!u.isEmpty()) {
                createNewTab(u, false);
            }
        }
        if (tabs.isEmpty()) {
            createNewTab(HOME_MARKER, true);
        } else {
            currentTabIndex = tabs.size() - 1;
            showCurrentTab();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveTabs();
    }

    @Override
    public void onBackPressed() {
        BrowserTab tab = getCurrentTab();
        if (tab != null && !HOME_MARKER.equals(tab.url) && tab.canGoBack) {
            tab.session.goBack();
        } else if (tab != null && !HOME_MARKER.equals(tab.url)) {
            tab.url = HOME_MARKER;
            tab.title = "Beranda Kizzu";
            showCurrentTab();
            saveTabs();
        } else {
            super.onBackPressed();
        }
    }
}
