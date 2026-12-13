package design.looplog.motionpreview;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.FrameLayout;

public final class Preview extends Activity {
    private WebView view;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        view = new WebView(this);
        view.getSettings().setJavaScriptEnabled(true);
        view.setOverScrollMode(View.OVER_SCROLL_NEVER);
        view.setBackgroundColor(0xfff8f8f5);
        FrameLayout root = new FrameLayout(this);
        root.addView(view);
        root.setBackgroundColor(0xfff8f8f5);
        root.setOnApplyWindowInsetsListener((v, window) -> {
            Insets bounds = window.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(bounds.left, bounds.top, bounds.right, bounds.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        view.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView web, String title) {
                boolean night = title != null && title.endsWith("夜间");
                root.setBackgroundColor(night ? 0xff242422 : 0xfff8f8f5);
                int flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                getWindow().getInsetsController().setSystemBarsAppearance(night ? 0 : flags, flags);
            }
        });
        view.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onBackPressed() {
        view.evaluateJavascript(
                "if(modal){act('close');true}else if(page!==1){act('tab1');true}else{false}",
                handled -> { if ("false".equals(handled)) finish(); });
    }
}
