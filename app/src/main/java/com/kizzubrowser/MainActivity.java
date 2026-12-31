package com.kizzubrowser;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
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
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    private static final String HOME_URL = "https://duckduckgo.com";

    private WebView webView;
    private EditText urlBar;
    private ProgressBar progressBar;
    private TextView txtBlockedCount;
    private ImageView imgShield;

    private boolean shieldEnabled = true;
    private final AtomicInteger blockedCount = new AtomicInteger(0);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webView);
        urlBar = findViewById(R.id.urlBar);
        progressBar = findViewById(R.id.progressBar);
        txtBlockedCount = findViewById(R.id.txtBlockedCount);
        imgShield = findViewById(R.id.imgShield);

        FrameLayout btnShield = findViewById(R.id.btnShield);
        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnForward = findViewById(R.id.btnForward);
        ImageButton btnHome = findViewById(R.id.btnHome);
        ImageButton btnRefresh = findViewById(R.id.btnRefresh);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                } else {
                    progressBar.setVisibility(View.GONE);
                }
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (shieldEnabled) {
                    String url = request.getUrl().toString();
                    if (AdBlockEngine.isAdUrl(url)) {
                        int count = blockedCount.incrementAndGet();
                        runOnUiThread(() -> txtBlockedCount.setText(count > 99 ? "99+" : String.valueOf(count)));
                        return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (!urlBar.hasFocus()) {
                    urlBar.setText(url);
                }
            }
        });

        urlBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                loadInputUrl();
                return true;
            }
            return false;
        });

        btnShield.setOnClickListener(v -> {
            shieldEnabled = !shieldEnabled;
            imgShield.setColorFilter(shieldEnabled ? Color.parseColor("#FF6B35") : Color.parseColor("#6B7280"));
            txtBlockedCount.setVisibility(shieldEnabled ? View.VISIBLE : View.GONE);
            Toast.makeText(this, shieldEnabled ? "Kizzu Shield: AKTIF" : "Kizzu Shield: NONAKTIF", Toast.LENGTH_SHORT).show();
            webView.reload();
        });

        btnBack.setOnClickListener(v -> {
            if (webView.canGoBack()) webView.goBack();
        });
        btnForward.setOnClickListener(v -> {
            if (webView.canGoForward()) webView.goForward();
        });
        btnHome.setOnClickListener(v -> {
            blockedCount.set(0);
            txtBlockedCount.setText("0");
            webView.loadUrl(HOME_URL);
        });
        btnRefresh.setOnClickListener(v -> webView.reload());

        webView.loadUrl(HOME_URL);
    }

    private void loadInputUrl() {
        String input = urlBar.getText().toString().trim();
        if (input.isEmpty()) return;
        blockedCount.set(0);
        txtBlockedCount.setText("0");
        if (!input.startsWith("http://") && !input.startsWith("https://")) {
            if (input.contains(".") && !input.contains(" ")) {
                input = "https://" + input;
            } else {
                input = "https://duckduckgo.com/?q=" + input.replace(" ", "+");
            }
        }
        urlBar.clearFocus();
        webView.loadUrl(input);
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
