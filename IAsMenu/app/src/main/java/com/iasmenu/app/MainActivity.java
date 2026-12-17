package com.iasmenu.app;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;

public class MainActivity extends Activity {
  private WebView web;
  private static final List<String> HOSTS = Arrays.asList(
      "api.anthropic.com", "api.openai.com", "generativelanguage.googleapis.com");

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    web = new WebView(this);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.addJavascriptInterface(new Bridge(), "App");
    web.loadUrl("file:///android_asset/index.html");
    setContentView(web);
  }

  @Override public void onBackPressed() {
    web.evaluateJavascript("back()", r -> { if (!"true".equals(r)) finish(); });
  }

  class Bridge {
    @JavascriptInterface public void copy(String t) {
      ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("prompt", t));
    }
    @JavascriptInterface public void open(String url) {
      try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (ActivityNotFoundException ignored) {}
    }
    @JavascriptInterface public void share(String t) {
      Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t);
      startActivity(Intent.createChooser(i, "Enviar para"));
    }
    @JavascriptInterface public void post(String url, String headers, String body) {
      new Thread(() -> {
        int code = 0; String out = "";
        try {
          URL u = new URL(url);
          if (!u.getProtocol().equals("https") || !HOSTS.contains(u.getHost())) throw new IOException("Endereço bloqueado");
          HttpURLConnection c = (HttpURLConnection) u.openConnection();
          c.setConnectTimeout(20000); c.setReadTimeout(90000);
          c.setRequestMethod("POST"); c.setDoOutput(true);
          c.setRequestProperty("content-type", "application/json");
          JSONObject h = new JSONObject(headers);
          for (Iterator<String> it = h.keys(); it.hasNext();) { String k = it.next(); c.setRequestProperty(k, h.getString(k)); }
          try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes("UTF-8")); }
          code = c.getResponseCode();
          InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
          try (Scanner s = new Scanner(in, "UTF-8")) { out = s.useDelimiter("\\A").hasNext() ? s.next() : ""; }
        } catch (Exception e) { out = String.valueOf(e.getMessage()); }
        final String js = "done(" + code + "," + JSONObject.quote(out) + ")";
        runOnUiThread(() -> web.evaluateJavascript(js, null));
      }).start();
    }
  }
}
