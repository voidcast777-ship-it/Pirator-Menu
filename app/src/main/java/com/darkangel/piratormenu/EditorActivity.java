package com.darkangel.piratormenu;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;

public class EditorActivity extends Activity {
    private WebView web;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = Editor.create(this, null);
        setContentView(web);
    }
    @Override protected void onDestroy() { if (web != null) web.destroy(); super.onDestroy(); }
}
