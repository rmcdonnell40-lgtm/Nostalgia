package com.nostalgia.mediaplayer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.MotionEvent;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.FrameLayout;
import androidx.webkit.WebViewAssetLoader;

public class MainActivity extends Activity {
    private static final int PICK_MEDIA = 100;
    private static final String HOST = "appassets.androidplatform.net";
    private WebView web;
    private NativeExo nativeExo;
    private FrameLayout root;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private ValueCallback<Uri[]> pendingFiles;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        immersive();
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);
        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) return false;
                Uri uri = request.getUrl();
                if ("https".equals(uri.getScheme()) && HOST.equals(uri.getHost())) return false;
                if ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); } catch (Exception ignored) {}
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (pendingFiles != null) pendingFiles.onReceiveValue(null);
                pendingFiles = callback;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivityForResult(intent, PICK_MEDIA); }
                catch (Exception e) { pendingFiles.onReceiveValue(null); pendingFiles = null; }
                return true;
            }
            @Override public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) { callback.onCustomViewHidden(); return; }
                customView = view;
                customCallback = callback;
                web.setVisibility(View.GONE);
                root.addView(view, new FrameLayout.LayoutParams(-1,-1));
                immersive();
            }
            @Override public void onHideCustomView() { hideCustom(); }
        });
        nativeExo = new NativeExo(this, root, web);
        nativeExo.install();
        web.loadUrl("https://" + HOST + "/assets/index.html");
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }
    private void hideCustom() {
        if (customView == null) return;
        root.removeView(customView);
        customView = null;
        web.setVisibility(View.VISIBLE);
        if (customCallback != null) customCallback.onCustomViewHidden();
        customCallback = null;
        immersive();
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (nativeExo != null && nativeExo.onActivityResult(request, result, data)) return;
        if (request == PICK_MEDIA && pendingFiles != null) {
            Uri[] chosen = WebChromeClient.FileChooserParams.parseResult(result, data);
            if (chosen != null) {
                for (Uri u : chosen) {
                    if (!"content".equals(u.getScheme())) { chosen = null; break; }
                }
            }
            ValueCallback<Uri[]> callback = pendingFiles;
            pendingFiles = null;
            callback.onReceiveValue(chosen);
        }
    }
    @Override public void onBackPressed() {
        if (customView != null) { hideCustom(); return; }
        if (nativeExo != null && nativeExo.closeOptionsIfOpen()) return;
        if (nativeExo != null && nativeExo.isActive()) {
            web.evaluateJavascript("Boolean(window.NostalgiaExoCloseMenu && window.NostalgiaExoCloseMenu())", result -> {if (!"true".equals(result)) nativeExo.close();});
            return;
        }
        if (web.canGoBack()) { web.goBack(); return; }
        web.evaluateJavascript("(function(){var ids=['settings','mediaPanel','themes'];for(var i=0;i<ids.length;i++){var x=document.getElementById(ids[i]);if(x&&!x.hidden){x.hidden=true;return true;}}return false;})()", result -> {
            if (!"true".equals(result)) super.onBackPressed();
        });
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        boolean handled=super.dispatchTouchEvent(event);
        if(nativeExo!=null&&(event.getActionMasked()==MotionEvent.ACTION_DOWN||event.getActionMasked()==MotionEvent.ACTION_MOVE||event.getActionMasked()==MotionEvent.ACTION_UP))nativeExo.onUserInteraction();
        return handled;
    }
    private final java.util.HashSet<Integer> handledRemoteKeys=new java.util.HashSet<>();
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int key=event.getKeyCode();
        if(event.getAction()==KeyEvent.ACTION_UP&&handledRemoteKeys.remove(key))return true;
        if(event.getAction()==KeyEvent.ACTION_DOWN&&nativeExo!=null&&customView==null){
            if(nativeExo.handleRemote(key,event.getRepeatCount())){
                handledRemoteKeys.add(key);return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(nativeExo!=null)nativeExo.onPermissionResult(request);
    }
    @Override protected void onPause() { super.onPause(); if (nativeExo != null) nativeExo.pauseForActivity(); if (web != null) web.onPause(); }
    @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); immersive(); }
    @Override protected void onDestroy() {
        if (nativeExo != null) nativeExo.destroy();
        if (pendingFiles != null) { pendingFiles.onReceiveValue(null); pendingFiles = null; }
        if (web != null) { root.removeView(web); web.destroy(); }
        super.onDestroy();
    }
}
