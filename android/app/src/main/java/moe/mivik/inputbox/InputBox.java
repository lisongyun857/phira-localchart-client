package moe.mivik.inputbox;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.widget.EditText;

import com.community.phira.MainActivity;

/**
 * inputbox 0.1.5 期望的 Android 实现。
 *
 * 官方客户端通过 inputbox-android 这个 AAR 提供本类；这里给出等价的最小实现，
 * 包名、类名与两个方法的签名必须与 Rust 端完全一致：
 * - Java_moe_mivik_inputbox_InputBox_inputCallback 是 Rust 导出的 native 方法
 * - showInput 由 Rust 通过 JNI 静态调用
 */
public class InputBox {
    private static native void inputCallback(long callback, String text);

    public static String showInput(
            final long callback,
            final String title,
            final String prompt,
            final String defaultText,
            final String okLabel,
            final String cancelLabel,
            final String mode,
            final boolean autoWrap,
            final boolean scrollToEnd) {
        final MainActivity activity = MainActivity.current;
        if (activity == null) {
            inputCallback(callback, null);
            return null;
        }
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                final EditText edit = new EditText(activity);
                edit.setText(defaultText == null ? "" : defaultText);
                edit.setSingleLine(!"multiline".equals(mode));
                if ("password".equals(mode)) {
                    edit.setInputType(
                        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                }
                if (prompt != null && prompt.length() > 0) {
                    edit.setHint(prompt);
                }

                AlertDialog.Builder builder = new AlertDialog.Builder(activity);
                if (title != null && title.length() > 0) {
                    builder.setTitle(title);
                }
                builder.setView(edit);
                builder.setPositiveButton(okLabel == null ? "OK" : okLabel,
                    new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            inputCallback(callback, edit.getText().toString());
                        }
                    });
                builder.setNegativeButton(cancelLabel == null ? "Cancel" : cancelLabel,
                    new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            inputCallback(callback, null);
                        }
                    });
                builder.setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface dialog) {
                        inputCallback(callback, null);
                    }
                });
                builder.show();
            }
        });
        return null;
    }
}
