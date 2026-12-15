package br.felipe.notionbrowser;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Notion em tela cheia dentro do proprio app (sem abrir o navegador).
 *
 * <p>Carrega {@code https://app.notion.com/} num WebView do sistema em modo
 * imersivo (barras do sistema ocultas, reaparecem ao deslizar da borda).
 * O login fica salvo nos cookies/dados do WebView deste app.
 *
 * <p>Links http/https abrem no proprio WebView; outros esquemas
 * (mailto:, tel: etc.) sao delegados para o app correspondente.
 * O botao Voltar navega no historico do WebView e sai do app na raiz.
 */
public class MainActivity extends Activity {

    // URL direta do app web do Notion (login/paginas), nao a pagina publica.
    static final String NOTION_URL = "https://app.notion.com/";

    private static final int FILE_CHOOSER_REQUEST = 1;

    private FrameLayout rootLayout;
    private WebView webView;
    private ProgressBar progressBar;
    private View errorLayout;
    private TextView errorText;
    private ValueCallback<Uri[]> filePathCallback;
    private boolean mainFrameFailed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        rootLayout = findViewById(R.id.rootLayout);
        progressBar = findViewById(R.id.progressBar);
        errorLayout = findViewById(R.id.errorLayout);
        errorText = findViewById(R.id.errorText);
        Button retryButton = findViewById(R.id.retryButton);
        retryButton.setOnClickListener(v -> {
            if (webView == null) {
                if (createWebView()) {
                    loadNotion();
                }
            } else {
                loadNotion();
            }
        });

        enterImmersiveMode();
        if (createWebView()) {
            loadNotion();
        }
    }

    /**
     * Ajusta o user-agent padrao do WebView para o app.notion.com aceitar:
     *
     * <ul>
     *   <li>Remove o marcador "; wv)" de WebView e o "Version/4.0" herdado.</li>
     *   <li>O script inline do app.notion.com redireciona para
     *       /unsupported-browser.html quando o Chrome e &lt;= 129
     *       (Firefox &lt;= 114, Safari &lt;= 13). Provedores de WebView
     *       antigos (ex.: Chrome 123 no /e/OS) cairiam nisso mesmo com o
     *       navegador do aparelho atual, entao o major e elevado para 140
     *       apenas quando estiver &lt;= 129; provedores mais novos ficam
     *       como estao.</li>
     * </ul>
     */
    private String normalizeUserAgent() {
        String userAgent = android.webkit.WebSettings.getDefaultUserAgent(this)
                .replace("; wv)", ")")
                .replace("Version/4.0 ", "");
        Matcher matcher = Pattern.compile("Chrome/(\\d+)").matcher(userAgent);
        if (matcher.find()) {
            try {
                if (Integer.parseInt(matcher.group(1)) <= 129) {
                    userAgent = matcher.replaceFirst("Chrome/140.0.0.0");
                }
            } catch (NumberFormatException ignored) {
                // Mantem o user-agent original.
            }
        }
        return userAgent;
    }

    private void loadNotion() {
        hideError();
        mainFrameFailed = false;
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(0);
        webView.loadUrl(NOTION_URL);
    }

    private boolean createWebView() {
        try {
            webView = new WebView(this);
        } catch (Exception e) {
            // Aparelhos sem um provedor de WebView/Chromium disponivel.
            showError(getString(R.string.webview_unavailable));
            return false;
        }

        webView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        // Insere abaixo da barra de progresso e do layout de erro.
        rootLayout.addView(webView, 0);

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setUserAgentString(normalizeUserAgent());
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setDatabaseEnabled(true);
        webView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        // So para interceptar window.open() no onCreateWindow e abrir o
        // destino neste mesmo WebView, sem criar outra janela/aba.
        webView.getSettings().setSupportMultipleWindows(true);

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                Uri uri = Uri.parse(url);
                String scheme = uri.getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    // Fica dentro do app em tela cheia, sem abrir aba.
                    return false;
                }
                // mailto:, tel: etc. vao para o app correspondente.
                return openExternal(uri);
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                mainFrameFailed = false;
                hideError();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) {
                    mainFrameFailed = true;
                    showError(getString(R.string.load_error));
                }
            }

            // Fallback API 21/22 (callback antigo, pre-WebResourceRequest).
            @Override
            @SuppressWarnings("deprecation")
            public void onReceivedError(WebView view, int errorCode, String description,
                                        String failingUrl) {
                if (failingUrl != null && failingUrl.equals(view.getUrl())) {
                    mainFrameFailed = true;
                    showError(getString(R.string.load_error));
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (!mainFrameFailed) {
                    hideError();
                    progressBar.setVisibility(View.GONE);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                progressBar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                return openFileChooser(callback, params);
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture,
                                          Message resultMsg) {
                // Links que pedem nova janela (window.open/target=_blank)
                // nao abrem aba: a primeira URL pedida e redirecionada para
                // este mesmo WebView e a janela temporaria e descartada.
                final WebView opener = MainActivity.this.webView;
                WebView popup = new WebView(MainActivity.this);
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    @SuppressWarnings("deprecation")
                    public boolean shouldOverrideUrlLoading(WebView v, String url) {
                        if (opener != null) {
                            opener.loadUrl(url);
                        }
                        v.destroy();
                        return true;
                    }

                    @Override
                    public void onPageStarted(WebView v, String url,
                                              android.graphics.Bitmap favicon) {
                        if (opener != null && url != null) {
                            opener.loadUrl(url);
                        }
                        v.destroy();
                    }
                });
                WebView.WebViewTransport transport =
                        (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent,
                                        String contentDisposition, String mimeType,
                                        long contentLength) {
                startDownload(url, userAgent, contentDisposition, mimeType);
            }
        });

        return true;
    }

    /** Seletor de arquivos para uploads (inputs type=file do Notion). */
    private boolean openFileChooser(ValueCallback<Uri[]> callback,
                                    WebChromeClient.FileChooserParams params) {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
        }
        filePathCallback = callback;

        String acceptType = "*/*";
        if (params != null && params.getAcceptTypes() != null
                && params.getAcceptTypes().length > 0
                && params.getAcceptTypes()[0] != null
                && !params.getAcceptTypes()[0].isEmpty()) {
            acceptType = params.getAcceptTypes()[0];
        }

        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(acceptType);
        if (params != null
                && params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        }

        try {
            @SuppressWarnings("deprecation")
            Intent chooser = Intent.createChooser(intent, getString(R.string.choose_file));
            startActivityForResult(chooser, FILE_CHOOSER_REQUEST);
        } catch (ActivityNotFoundException e) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
            Toast.makeText(this, R.string.no_file_picker, Toast.LENGTH_LONG).show();
            return false;
        }
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != FILE_CHOOSER_REQUEST || filePathCallback == null) {
            return;
        }
        Uri[] results = null;
        if (resultCode == RESULT_OK && data != null) {
            results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
        }
        filePathCallback.onReceiveValue(results);
        filePathCallback = null;
    }

    private void startDownload(String url, String userAgent,
                               String contentDisposition, String mimeType) {
        String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
        request.setMimeType(mimeType);
        request.addRequestHeader("User-Agent", userAgent);
        String cookie = CookieManager.getInstance().getCookie(url);
        if (cookie != null) {
            request.addRequestHeader("Cookie", cookie);
        }
        request.setTitle(fileName);
        request.setDescription(getString(R.string.downloading));
        request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+: pasta publica Downloads sem permissao especial.
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
        } else {
            java.io.File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir != null) {
                request.setDestinationInExternalFilesDir(this,
                        Environment.DIRECTORY_DOWNLOADS, fileName);
            }
        }

        DownloadManager manager =
                (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (manager != null) {
            try {
                manager.enqueue(request);
                Toast.makeText(this, R.string.download_started, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, R.string.download_failed, Toast.LENGTH_LONG).show();
            }
        }
    }

    private boolean openExternal(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.unsupported_link, Toast.LENGTH_LONG).show();
            return true;
        }
    }

    private void showError(String message) {
        if (errorText != null) {
            errorText.setText(message);
        }
        if (errorLayout != null) {
            errorLayout.setVisibility(View.VISIBLE);
        }
        if (progressBar != null) {
            progressBar.setVisibility(View.GONE);
        }
    }

    private void hideError() {
        if (errorLayout != null) {
            errorLayout.setVisibility(View.GONE);
        }
    }

    /** Tela cheia imersiva: esconde status/navigation bars (voltam ao deslizar da borda). */
    private void enterImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars()
                        | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            @SuppressWarnings("deprecation")
            int flags = View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            enterImmersiveMode();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) {
            webView.onPause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        enterImmersiveMode();
        if (webView != null) {
            webView.onResume();
        }
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (webView != null) {
            View parent = (View) webView.getParent();
            if (parent != null) {
                ((FrameLayout) parent).removeView(webView);
            }
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
