package com.mototour.xt2;

import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {

    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.addJavascriptInterface(new GpxBridge(), "AndroidBridge");

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimetype, long contentLength) {
                if (url.startsWith("blob:")) {
                    String js = "javascript:(function(){" +
                            "var xhr=new XMLHttpRequest();" +
                            "xhr.open('GET','" + url + "',true);" +
                            "xhr.responseType='text';" +
                            "xhr.onload=function(){if(xhr.status===200){AndroidBridge.saveGpx(xhr.responseText);}};" +
                            "xhr.send();" +
                            "})();";
                    webView.loadUrl(js);
                } else if (url.startsWith("data:")) {
                    try {
                        String base64 = url.substring(url.indexOf(",") + 1);
                        String content = new String(Base64.decode(base64, Base64.DEFAULT), StandardCharsets.UTF_8);
                        saveGpxToDownloads(content);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Errore salvataggio GPX", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });

        webView.loadUrl("file:///android_asset/index.html");
    }

    public class GpxBridge {
        @JavascriptInterface
        public void saveGpx(String gpxContent) {
            runOnUiThread(() -> saveGpxToDownloads(gpxContent));
        }
    }

    private void saveGpxToDownloads(String content) {
        String fileName = "moto-tour-xt2-" + System.currentTimeMillis() + ".gpx";
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/gpx+xml");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);

                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out != null) {
                            out.write(content.getBytes(StandardCharsets.UTF_8));
                        }
                    }
                }
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File file = new File(dir, fileName);
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(content.getBytes(StandardCharsets.UTF_8));
                }
            }
            Toast.makeText(this, "Salvato in Download: " + fileName, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Errore: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
