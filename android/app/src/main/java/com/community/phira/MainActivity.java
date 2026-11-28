package com.community.phira;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import android.view.View;
import android.view.Surface;
import android.view.Window;
import android.view.WindowManager.LayoutParams;
import android.view.SurfaceView;
import android.view.SurfaceHolder;
import android.view.MotionEvent;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;

import android.content.Context;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;

import quad_native.QuadNative;

// 本文件移植自 miniquad 的 Android 模板（MIT），并针对 Phira 补充：
// - 数据目录/临时目录/DPI 注入
// - 程序前后台回调
// - 导出文件对话框
class QuadSurface
    extends
        SurfaceView
    implements
        View.OnTouchListener,
        View.OnKeyListener,
        SurfaceHolder.Callback {

    public QuadSurface(Context context){
        super(context);
        getHolder().addCallback(this);

        setFocusable(true);
        setFocusableInTouchMode(true);
        requestFocus();
        setOnTouchListener(this);
        setOnKeyListener(this);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        Surface surface = holder.getSurface();
        QuadNative.surfaceOnSurfaceCreated(surface);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        Surface surface = holder.getSurface();
        QuadNative.surfaceOnSurfaceDestroyed(surface);
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder,
                               int format,
                               int width,
                               int height) {
        Surface surface = holder.getSurface();
        QuadNative.surfaceOnSurfaceChanged(surface, width, height);
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        int pointerCount = event.getPointerCount();
        int action = event.getActionMasked();

        switch(action) {
        case MotionEvent.ACTION_MOVE: {
            for (int i = 0; i < pointerCount; i++) {
                final int id = event.getPointerId(i);
                final float x = event.getX(i);
                final float y = event.getY(i);
                QuadNative.surfaceOnTouch(id, 0, x, y, event.getEventTime());
            }
            break;
        }
        case MotionEvent.ACTION_UP: {
            final int id = event.getPointerId(0);
            final float x = event.getX(0);
            final float y = event.getY(0);
            QuadNative.surfaceOnTouch(id, 1, x, y, event.getEventTime());
            break;
        }
        case MotionEvent.ACTION_DOWN: {
            final int id = event.getPointerId(0);
            final float x = event.getX(0);
            final float y = event.getY(0);
            QuadNative.surfaceOnTouch(id, 2, x, y, event.getEventTime());
            break;
        }
        case MotionEvent.ACTION_POINTER_UP: {
            final int pointerIndex = event.getActionIndex();
            final int id = event.getPointerId(pointerIndex);
            final float x = event.getX(pointerIndex);
            final float y = event.getY(pointerIndex);
            QuadNative.surfaceOnTouch(id, 1, x, y, event.getEventTime());
            break;
        }
        case MotionEvent.ACTION_POINTER_DOWN: {
            final int pointerIndex = event.getActionIndex();
            final int id = event.getPointerId(pointerIndex);
            final float x = event.getX(pointerIndex);
            final float y = event.getY(pointerIndex);
            QuadNative.surfaceOnTouch(id, 2, x, y, event.getEventTime());
            break;
        }
        case MotionEvent.ACTION_CANCEL: {
            for (int i = 0; i < pointerCount; i++) {
                final int id = event.getPointerId(i);
                final float x = event.getX(i);
                final float y = event.getY(i);
                QuadNative.surfaceOnTouch(id, 3, x, y, event.getEventTime());
            }
            break;
        }
        default:
            break;
        }

        return true;
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean onKey(View v, int keyCode, KeyEvent event) {
        // 音量键不消费，交给系统音量控制，否则游戏内无法调节音量
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP
                || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
            return false;
        }

        if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode != 0) {
            QuadNative.surfaceOnKeyDown(keyCode);
        }

        if (event.getAction() == KeyEvent.ACTION_UP && keyCode != 0) {
            QuadNative.surfaceOnKeyUp(keyCode);
        }

        if (event.getAction() == KeyEvent.ACTION_UP || event.getAction() == KeyEvent.ACTION_MULTIPLE) {
            int character = event.getUnicodeChar();
            if (character == 0) {
                String characters = event.getCharacters();
                if (characters != null && characters.length() >= 0) {
                    character = characters.charAt(0);
                }
            }

            if (character != 0) {
                QuadNative.surfaceOnCharacter(character);
            }
        }

        return true;
    }

    public Surface getNativeSurface() {
        return getHolder().getSurface();
    }
}

public class MainActivity extends Activity {
    private static final String TAG = "Phira";
    private static final int EXPORT_REQUEST = 1001;
    private static final int PICK_REQUEST = 1002;

    /** inputbox 的 Java 实现需要拿到当前 Activity */
    public static MainActivity current;

    private QuadSurface view;

    static {
        try {
            System.loadLibrary("phira");
        } catch (Throwable t) {
            Log.e("Phira", "loadLibrary(phira) failed", t);
            throw t;
        }
    }

    /** 把崩溃信息写到 crash.log，方便取回诊断 */
    private void logCrash(String where, Throwable t) {
        Log.e("Phira", "crash: " + where, t);
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        String text = "=== " + where + " @ " + new java.util.Date()
            + " | " + Build.MANUFACTURER + " " + Build.MODEL
            + " | Android " + Build.VERSION.RELEASE
            + " | " + Build.SUPPORTED_ABIS[0] + " ===\n"
            + sw.toString() + "\n";
        // 同时写两个位置：Android/data（标准）与 Android/media（文件管理器更常能看到）
        File[] dirs = new File[] { getExternalFilesDir(null) };
        try {
            File[] media = getExternalMediaDirs();
            if (media != null && media.length > 0) {
                dirs = new File[] { getExternalFilesDir(null), media[0] };
            }
        } catch (Throwable ignored) {
        }
        for (File dir : dirs) {
            if (dir == null) {
                dir = getFilesDir();
            }
            try {
                FileWriter writer = new FileWriter(new File(dir, "crash.log"), true);
                writer.write(text);
                writer.close();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        current = this;

        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable e) {
                logCrash("uncaught:" + thread.getName(), e);
                if (previous != null) {
                    previous.uncaughtException(thread, e);
                }
            }
        });

        try {
            this.requestWindowFeature(Window.FEATURE_NO_TITLE);

            try {
                android.system.Os.setenv("RUST_BACKTRACE", "1", true);
            } catch (Throwable ignored) {
            }

            // 先用 EnvUnowned 初始化 jni 的 JavaVM 单例；
            // 否则后面 setDataPath 里的 JString::to_string() 会得到
            // "<JNI Not Initialized>"，数据目录失效导致启动失败。
            Log.i(TAG, "init: initializeEnvironment");
            QuadNative.initializeEnvironment();

            Log.i(TAG, "init: initializeContext");
            QuadNative.initializeContext(this);

            // 数据目录必须在游戏线程启动前注入
            QuadNative.setDataPath(getFilesDir().getAbsolutePath());
            QuadNative.setTempDir(getCacheDir().getAbsolutePath());
            QuadNative.setDpi(getResources().getDisplayMetrics().densityDpi);
            Log.i(TAG, "init: dataPath=" + getFilesDir().getAbsolutePath());

            view = new QuadSurface(this);
            view.setKeepScreenOn(true);
            setContentView(view);

            Log.i(TAG, "init: activityOnCreate");
            QuadNative.activityOnCreate(this);
            Log.i(TAG, "init: done");

            handleIntent(getIntent());
        } catch (Throwable t) {
            logCrash("onCreate", t);
            throw t;
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            QuadNative.setDeepLink(intent.getData().toString());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        QuadNative.activityOnResume();
        QuadNative.prprActivityOnResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        QuadNative.activityOnPause();
        QuadNative.prprActivityOnPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (current == this) {
            current = null;
        }
        QuadNative.activityOnDestroy();
        QuadNative.releaseContext();
        QuadNative.prprActivityOnDestroy();
    }

    /** 供 Rust 端打开网页（prpr::ext::open_url） */
    public void openUrl(final String url) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Throwable t) {
                    Log.e(TAG, "openUrl failed: " + url, t);
                }
            }
        });
    }

    /** 供 Rust 端选择文件（prpr::scene::request_file） */
    public void chooseFile() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    startActivityForResult(intent, PICK_REQUEST);
                } catch (Throwable t) {
                    Log.e(TAG, "chooseFile failed", t);
                }
            }
        });
    }

    private void handlePickedFile(Uri uri) {
        try {
            String name = "import.bin";
            try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) {
                        String display = cursor.getString(idx);
                        if (display != null && display.length() > 0) {
                            name = display;
                        }
                    }
                }
            }
            File target = new File(getCacheDir(), name.replaceAll("[^A-Za-z0-9._-]", "_"));
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            java.io.OutputStream out = new java.io.FileOutputStream(target);
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            in.close();
            out.close();
            QuadNative.setChosenFile(target.getAbsolutePath());
        } catch (Throwable t) {
            Log.e(TAG, "import file copy failed", t);
        }
    }

    /** 由 Rust 端通过 JNI 调用：弹出“另存为”对话框 */
    public void showExportDialog(final String filename) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/octet-stream");
                intent.putExtra(Intent.EXTRA_TITLE, filename);
                startActivityForResult(intent, EXPORT_REQUEST);
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_REQUEST) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                handlePickedFile(data.getData());
            }
            return;
        }
        if (requestCode != EXPORT_REQUEST || resultCode != RESULT_OK || data == null) {
            return;
        }
        final Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        try {
            ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(uri, "w");
            if (pfd != null) {
                // detachFd: 把文件描述符所有权交给 Rust，避免重复关闭
                QuadNative.processExportFd(uri, pfd.detachFd());
            }
        } catch (Exception e) {
            Log.e(TAG, "export failed", e);
        }
    }

    /** 供 Rust 端复制文本（miniquad 的 clipboard_set 会调用 copy） */
    public void copy(final String text) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("text", text));
            }
        });
    }

    public void setFullScreen(final boolean fullscreen) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                View decorView = getWindow().getDecorView();

                if (fullscreen) {
                    getWindow().setFlags(LayoutParams.FLAG_LAYOUT_NO_LIMITS, LayoutParams.FLAG_LAYOUT_NO_LIMITS);
                    getWindow().getAttributes().layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                    if (Build.VERSION.SDK_INT >= 30) {
                        getWindow().setDecorFitsSystemWindows(false);
                    } else {
                        decorView.setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                    }
                } else {
                    if (Build.VERSION.SDK_INT >= 30) {
                        getWindow().setDecorFitsSystemWindows(true);
                    } else {
                        decorView.setSystemUiVisibility(0);
                    }
                }
            }
        });
    }

    public void showKeyboard(final boolean show) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (show) {
                    imm.showSoftInput(view, 0);
                } else {
                    imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
                }
            }
        });
    }
}
