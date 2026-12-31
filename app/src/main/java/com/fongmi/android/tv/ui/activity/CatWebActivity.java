package com.fongmi.android.tv.ui.activity;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.WebViewUtil;

/**
 * Built-in WebView host for CatVodOpen bundle configuration pages such as
 * CatPawOpen's /homepage and /website. It lets the user finish the bundle's
 * own source setup without leaving the app.
 */
public class CatWebActivity extends AppCompatActivity {

    private WebView webView;

    public static void start(Context context, String url) {
        Intent intent = new Intent(context, CatWebActivity.class);
        intent.putExtra("url", url);
        if (!(context instanceof android.app.Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int pad = ResUtil.dp2px(12);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F4F6FA"));
        setContentView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#FFFFFF"));
        bar.setPadding(pad, pad, pad, pad);
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView back = button("‹ 返回");
        back.setOnClickListener(v -> {
            if (webView != null && webView.canGoBack()) webView.goBack();
            else finish();
        });
        bar.addView(back, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("猫源配置");
        title.setTextColor(Color.parseColor("#202326"));
        title.setTextSize(16);
        title.setGravity(Gravity.CENTER);
        title.setPadding(pad, 0, pad, 0);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        bar.addView(title, titleParams);

        TextView reload = button("刷新");
        reload.setOnClickListener(v -> {
            if (webView != null) webView.reload();
        });
        bar.addView(reload, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        webView = new WebView(this);
        WebViewUtil.configureBase(webView, "catweb");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String pageUrl) {
                // CatPawOpen's /homepage buttons POST /homepage/open and expect the
                // host app to open the returned URL; bridge that in the WebView too
                // so it works even when the Node sidecar was reused after a restart.
                if (pageUrl == null || !pageUrl.contains("/homepage")) return;
                view.evaluateJavascript("(function(){if(window.__catmd5FetchPatched)return;window.__catmd5FetchPatched=true;"
                        + "var f=window.fetch;window.fetch=function(){var a=arguments;return f.apply(this,a).then(function(r){"
                        + "try{if(String(a[0]).indexOf('/homepage/open')>=0){r.clone().json().then(function(d){"
                        + "if(d&&d.success&&d.url)window.location.href=d.url;}).catch(function(){});}}catch(e){}return r;});};})();", null);
            }
        });
        webView.setWebChromeClient(new WebChromeClient());
        root.addView(webView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        String url = getIntent().getStringExtra("url");
        if (url != null && url.startsWith("http://127.0.0.1:")) webView.loadUrl(url);
        else finish();
    }

    private TextView button(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(Color.parseColor("#2EBDFF"));
        view.setTextSize(14);
        view.setPadding(ResUtil.dp2px(8), ResUtil.dp2px(4), ResUtil.dp2px(8), ResUtil.dp2px(4));
        return view;
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
