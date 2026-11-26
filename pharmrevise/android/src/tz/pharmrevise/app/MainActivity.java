package tz.pharmrevise.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Hosts the offline study app (assets/www) in a WebView.
 * All content ships inside the APK; no network access is needed.
 */
public class MainActivity extends Activity {

    private static final String START_URL = "file:///android_asset/www/index.html";
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setTextZoom(100);

        webView.addJavascriptInterface(new Bridge(), "AndroidApp");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return openExternal(url);
            }
        });

        String route = getIntent() != null ? getIntent().getStringExtra(Reminders.EXTRA_ROUTE) : null;
        if (route != null) {
            webView.loadUrl(START_URL + "#" + route);
        } else if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(START_URL);
        }
    }

    /** Opened from the reminder while the app is already running. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String route = intent.getStringExtra(Reminders.EXTRA_ROUTE);
        if (route != null && webView != null) {
            webView.evaluateJavascript("window.appOpenRoute && window.appOpenRoute('" + route.replace("'", "") + "')", null);
        }
    }

    /** Links to the web open in the browser; everything else stays in the app. */
    private boolean openExternal(String url) {
        if (url.startsWith("file:")) {
            return false;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
        return true;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        // Let the web app close dialogs / go back first; it returns "true" if it handled it.
        webView.evaluateJavascript("window.appHandleBack ? window.appHandleBack() : false",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if (!"true".equals(value)) {
                            finish();
                        }
                    }
                });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        Reminders.schedule(this);
    }

    private class Bridge {
        @JavascriptInterface
        public void exitApp() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    finish();
                }
            });
        }

        @JavascriptInterface
        public void share(String text) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, "Share"));
        }

        @JavascriptInterface
        public String reminderStatus() {
            return Reminders.statusJson(MainActivity.this);
        }

        @JavascriptInterface
        public void setReminder(int hour, int minute, String title, String body) {
            Reminders.save(MainActivity.this, true, hour, minute, title, body);
            Reminders.schedule(MainActivity.this);
        }

        @JavascriptInterface
        public void cancelReminder() {
            Reminders.cancel(MainActivity.this);
        }

        @JavascriptInterface
        public void updateReminderText(String title, String body) {
            Reminders.saveText(MainActivity.this, title, body);
        }

        @JavascriptInterface
        public void updateReminderTexts(String title, String todayBody, String nextBody, String date) {
            Reminders.saveTexts(MainActivity.this, title, todayBody, nextBody, date);
        }

        @JavascriptInterface
        public void testNotification(String title, String body) {
            Reminders.show(MainActivity.this, title, body);
        }

        @JavascriptInterface
        public void requestNotificationPermission() {
            if (Build.VERSION.SDK_INT >= 33 && Reminders.needsPermission(MainActivity.this)) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        requestPermissions(new String[]{Reminders.permissionName()}, 7);
                    }
                });
            }
        }
    }
}
