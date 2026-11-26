package com.textflow.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class OverlaySelectionView extends View {
    private final List<PaddleTextLine> lines = new ArrayList<>();
    private final int sourceWidth, sourceHeight;
    private final Runnable closeAction;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF closeRect = new RectF();
    private final RectF copyRect = new RectF();
    private final List<PaddleTextLine> selected = new ArrayList<>();
    private float lastX, lastY;
    private boolean dragging = false;

    public OverlaySelectionView(Context context, List<PaddleTextLine> detected,
                                int w, int h, Runnable close) {
        super(context);
        sourceWidth = w; sourceHeight = h; closeAction = close;
        lines.addAll(detected);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setClickable(true);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float sx = getWidth() / (float)Math.max(1, sourceWidth);
        float sy = getHeight() / (float)Math.max(1, sourceHeight);
        paint.setColor(0x33000000);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x224D8DFF);
        for (PaddleTextLine line : lines) {
            canvas.drawRoundRect(new RectF(line.getLeft()*sx, line.getTop()*sy,
                line.getRight()*sx, line.getBottom()*sy), 4, 4, paint);
        }
        paint.setColor(0xB52D7DFF);
        for (PaddleTextLine line : selected) {
            canvas.drawRoundRect(new RectF(line.getLeft()*sx, line.getTop()*sy,
                line.getRight()*sx, line.getBottom()*sy), 5, 5, paint);
        }
        float d = getResources().getDisplayMetrics().density;
        float button = 42*d;
        closeRect.set(getWidth()-button-12*d, 12*d, getWidth()-12*d, 12*d+button);
        copyRect.set(getWidth()-button*2-22*d, 12*d, getWidth()-button-18*d, 12*d+button);
        paint.setColor(0xFF20242D);
        canvas.drawRoundRect(closeRect, button/2, button/2, paint);
        canvas.drawRoundRect(copyRect, button/2, button/2, paint);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(25*d);
        canvas.drawText("×", closeRect.centerX(), closeRect.centerY()+9*d, paint);
        paint.setTextSize(14*d);
        canvas.drawText("نسخ", copyRect.centerX(), copyRect.centerY()+5*d, paint);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(12*d);
        canvas.drawText("اسحب فوق الأسطر لتحديدها", 16*d, getHeight()-22*d, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x=event.getX(), y=event.getY();
        if (event.getAction()==MotionEvent.ACTION_DOWN) {
            lastX=x; lastY=y; dragging=true; selected.clear();
            selectAlongPath(x,y,x,y); invalidate(); return true;
        }
        if (event.getAction()==MotionEvent.ACTION_MOVE && dragging) {
            selectAlongPath(lastX,lastY,x,y); lastX=x; lastY=y; invalidate(); return true;
        }
        if (event.getAction()==MotionEvent.ACTION_UP) {
            dragging=false;
            if (closeRect.contains(x,y)) { closeAction.run(); return true; }
            if (copyRect.contains(x,y)) { copySelected(); return true; }
            invalidate(); return true;
        }
        if (event.getAction()==MotionEvent.ACTION_CANCEL) { dragging=false; return true; }
        return true;
    }

    private void selectAlongPath(float x1,float y1,float x2,float y2) {
        float dx=x2-x1, dy=y2-y1;
        int steps=Math.max(1,(int)(Math.hypot(dx,dy)/(6f*getResources().getDisplayMetrics().density)));
        float sx=sourceWidth/(float)Math.max(1,getWidth());
        float sy=sourceHeight/(float)Math.max(1,getHeight());
        float padX=7f*sx, padY=7f*sy;
        for(int i=0;i<=steps;i++) {
            float t=i/(float)steps, ax=(x1+dx*t)*sx, ay=(y1+dy*t)*sy;
            for(PaddleTextLine line:lines) {
                if(selected.contains(line)) continue;
                RectF box=new RectF(line.getLeft()-padX,line.getTop()-padY,
                    line.getRight()+padX,line.getBottom()+padY);
                if(box.contains(ax,ay)) selected.add(line);
            }
        }
    }

    private void copySelected() {
        if(selected.isEmpty()) {
            Toast.makeText(getContext(),"حدد الأسطر أولاً",Toast.LENGTH_SHORT).show(); return;
        }
        StringBuilder text=new StringBuilder();
        for(PaddleTextLine line:lines) if(selected.contains(line)) {
            if(text.length()>0) text.append('\n');
            text.append(line.getText());
        }
        ClipboardManager cm=(ClipboardManager)getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("TextFlow",text.toString()));
        Toast.makeText(getContext(),"تم نسخ النص",Toast.LENGTH_SHORT).show();
        closeAction.run();
    }
}
