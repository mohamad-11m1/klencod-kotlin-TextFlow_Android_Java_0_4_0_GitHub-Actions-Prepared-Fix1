package com.textflow.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(28, 48, 28, 28);
        page.setBackgroundColor(0xFF101114);

        TextView title = new TextView(this);
        title.setText("TextFlow");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(28);
        title.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(title);

        TextView desc = new TextView(this);
        desc.setText("استخراج النص من الشاشة وتحديده ونسخه. أضف TextFlow إلى لوحة الإعدادات السريعة لاستخدامه أثناء الدراسة.");
        desc.setTextColor(0xFFCCCCCC);
        desc.setTextSize(16);
        desc.setPadding(0, 22, 0, 24);
        page.addView(desc);

        Button tile = new Button(this);
        tile.setText("فتح لوحة الإعدادات السريعة");
        tile.setOnClickListener(v -> Toast.makeText(this,
            "اسحب لوحة الإعدادات السريعة من أعلى الشاشة، ثم اضغط تعديل وأضف TextFlow إلى الأزرار.",
            Toast.LENGTH_LONG).show());
        page.addView(tile);

        TextView note = new TextView(this);
        note.setText("ملاحظة: التقاط الشاشة يحتاج موافقتك في كل جلسة، والتطبيقات التي تحمي شاشتها قد تمنع الالتقاط.");
        note.setTextColor(0xFFAAAAAA);
        note.setTextSize(13);
        note.setPadding(0, 24, 0, 0);
        page.addView(note);
        setContentView(page);
    }
}
