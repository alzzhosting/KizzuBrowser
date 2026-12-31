package com.kizzubrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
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
        WebView webView;
        final AtomicInteger blocked = new AtomicInteger(0);

        BrowserTab(String url, String title, WebView webView) {
            this.url = url;
            this.title = title;
            this.webView = webView;
        }
    }

    private FrameLayout webViewContainer;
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

        FrameLayout btnShield = findViewById(R.id.btnShield);
        ImageButton btnMenu = findViewById(R.id.btnMenu);
        ImageButton btnHome = findViewById(R.id.btnHome);
        ImageButton btnNewTab = findViewById(R.id.btnNewTab);
        FrameLayout btnTabs = findViewById(R.id.btnTabs);

        // Aktifkan penyimpanan cookie & data permanen
        CookieManager.getInstance().setAcceptCookie(true);

        // Muat tab yang tersimpan
        loadSavedTabs();

        // URL Bar
        urlBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                navigateCurrentTab(urlBar.getText().toString().trim());
                return true;
            }
            return false;
        });

        // Search Bar di halaman beranda native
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

        // Shortcuts Beranda
        findViewById(R.id.scGoogle).setOnClickListener(v -> navigateCurrentTab("https://www.google.com"));
        findViewById(R.id.scYoutube).setOnClickListener(v -> navigateCurrentTab("https://m.youtube.com"));
        findViewById(R.id.scGithub).setOnClickListener(v -> navigateCurrentTab("https://github.com"));
        findViewById(R.id.scWikipedia).setOnClickListener(v -> navigateCurrentTab("https://id.wikipedia.org"));
        findViewById(R.id.scReddit).setOnClickListener(v -> navigateCurrentTab("https://www.reddit.com"));
        findViewById(R.id.scX).setOnClickListener(v -> navigateCurrentTab("https://x.com"));

        // Shield Toggle
        btnShield.setOnClickListener(v -> {
            shieldEnabled = !shieldEnabled;
            imgShield.setColorFilter(shieldEnabled ? Color.parseColor("#FF6B35") : Color.parseColor("#6B7280"));
            txtBlockedCount.setVisibility(shieldEnabled ? View.VISIBLE : View.GONE);
            Toast.makeText(this, shieldEnabled ? "Kizzu Shield: AKTIF" : "Kizzu Shield: NONAKTIF", Toast.LENGTH_SHORT).show();
            BrowserTab tab = getCurrentTab();
            if (tab != null && !HOME_MARKER.equals(tab.url)) {
                tab.webView.reload();
            }
        });

        // Menu Titik Tiga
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
                        if (tab != null && !HOME_MARKER.equals(tab.url)) tab.webView.reload();
                        break;
                    case 2:
                        if (tab != null && tab.webView.canGoForward()) tab.webView.goForward();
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

        // Bottom Bar
        btnHome.setOnClickListener(v -> {
            BrowserTab tab = getCurrentTab();
            if (tab != null) {
                tab.url = HOME_MARKER;
                tab.title = "Tab Baru";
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

    private WebView createConfiguredWebView(BrowserTab tab) {
        WebView wv = new WebView(this);
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);

        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (getCurrentTab() == tab && !HOME_MARKER.equals(tab.url)) {
                    if (newProgress < 100) {
                        progressBar.setVisibility(View.VISIBLE);
                        progressBar.setProgress(newProgress);
                    } else {
                        progressBar.setVisibility(View.GONE);
                    }
                }
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.isEmpty()) {
                    tab.title = title;
                }
            }
        });

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (shieldEnabled) {
                    String url = request.getUrl().toString();
                    if (AdBlockEngine.isAdUrl(url)) {
                        int count = tab.blocked.incrementAndGet();
                        if (getCurrentTab() == tab) {
                            runOnUiThread(() -> txtBlockedCount.setText(count > 99 ? "99+" : String.valueOf(count)));
                        }
                        return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                tab.url = url;
                if (getCurrentTab() == tab && !urlBar.hasFocus()) {
                    urlBar.setText(url);
                }
                saveTabs();
            }
        });
        return wv;
    }

    private void createNewTab(String url, boolean switchTo) {
        BrowserTab tab = new BrowserTab(url, "Tab Baru", null);
        tab.webView = createConfiguredWebView(tab);
        tabs.add(tab);
        if (!HOME_MARKER.equals(url)) {
            tab.webView.loadUrl(url);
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
            webViewContainer.removeAllViews();
            webViewContainer.addView(tab.webView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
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
                target = "https://www.google.com/search?q=" + target.replace(" ", "+");
            }
        }
        tab.url = target;
        urlBar.clearFocus();
        showCurrentTab();
        tab.webView.loadUrl(target);
        saveTabs();
    }

    private void closeTab(int index) {
        if (tabs.size() <= 1) {
            BrowserTab tab = tabs.get(0);
            tab.url = HOME_MARKER;
            tab.title = "Tab Baru";
            tab.blocked.set(0);
            showCurrentTab();
            saveTabs();
            return;
        }
        BrowserTab removed = tabs.remove(index);
        removed.webView.destroy();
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
        WebSettings s = tab.webView.getSettings();
        if (desktopMode) {
            s.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
        } else {
            s.setUserAgentString(null);
        }
        if (!HOME_MARKER.equals(tab.url)) tab.webView.reload();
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
        CookieManager.getInstance().flush();
        saveTabs();
    }

    @Override
    public void onBackPressed() {
        BrowserTab tab = getCurrentTab();
        if (tab != null && !HOME_MARKER.equals(tab.url) && tab.webView.canGoBack()) {
            tab.webView.goBack();
        } else if (tab != null && !HOME_MARKER.equals(tab.url)) {
            tab.url = HOME_MARKER;
            tab.title = "Tab Baru";
            showCurrentTab();
            saveTabs();
        } else {
            super.onBackPressed();
        }
    }
}
