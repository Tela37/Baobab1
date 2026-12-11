package td.teladoum.baobab.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

public class WaveformView extends View {

    private final List<Float> amplitudes = new ArrayList<>();

    private final Paint playedPaint;
    private final Paint unplayedPaint;
    private final Paint cursorPaint;

    private int progressIndex = -1;
    private MediaPlayer mediaPlayer;
    private boolean isDragging = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer == null) return;

            if (!isDragging && mediaPlayer.isPlaying()) {
                updateWaveProgress();
            }

            if (mediaPlayer.isPlaying()) {
                handler.postDelayed(this, 50);
            }
        }
    };

    public WaveformView(Context context, AttributeSet attrs) {
        super(context, attrs);

        playedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        playedPaint.setColor(Color.parseColor("#25D366"));
        playedPaint.setStrokeWidth(8f);
        playedPaint.setStrokeCap(Paint.Cap.ROUND);

        unplayedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        unplayedPaint.setColor(Color.LTGRAY);
        unplayedPaint.setStrokeWidth(8f);
        unplayedPaint.setStrokeCap(Paint.Cap.ROUND);

        cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cursorPaint.setColor(Color.parseColor("#25D366"));
    }

    public void attachPlayer(MediaPlayer player) {
        this.mediaPlayer = player;
        if (player != null) {
            startProgressTracking();
        } else {
            stopProgressTracking();
        }
    }

    public void startProgressTracking() {
        handler.removeCallbacks(progressRunnable);
        handler.post(progressRunnable);
    }

    public void stopProgressTracking() {
        handler.removeCallbacks(progressRunnable);
    }

    public boolean isDragging() {
        return isDragging;
    }

    public void setWaveform(List<Float> data) {
        amplitudes.clear();
        if (data != null) {
            amplitudes.addAll(data);
        }
        invalidate();
    }

    public void setProgress(int index) {
        if (!isDragging) {
            progressIndex = index;
            invalidate();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float y = event.getY();
        if (y < -20 || y > getHeight() + 20) {
            return false;
        }

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                isDragging = true;
                seekToWavePosition(event.getX());
                return true;

            case MotionEvent.ACTION_MOVE:
                seekToWavePosition(event.getX());
                return true;

            case MotionEvent.ACTION_UP:
                isDragging = false;
                seekToWavePosition(event.getX());
                performClick();
                // Reprendre le suivi après le drag
                if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                    startProgressTracking();
                }
                return true;
        }

        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void seekToWavePosition(float x) {
        if (mediaPlayer == null) return;

        try {
            float percent = x / getWidth();
            percent = Math.max(0f, Math.min(percent, 1f));

            int duration = mediaPlayer.getDuration();
            int seekPosition = (int) (duration * percent);

            mediaPlayer.seekTo(seekPosition);

            // Mise à jour immédiate de la vue sans attendre le cycle du Handler (pas de saut visuel)
            updateCursor(percent);
        } catch (Exception ignored) {}
    }

    private void updateWaveProgress() {
        if (mediaPlayer == null || amplitudes.isEmpty()) return;

        try {
            int position = mediaPlayer.getCurrentPosition();
            int duration = mediaPlayer.getDuration();
            if (duration > 0) {
                float percent = (float) position / duration;
                percent = Math.max(0f, Math.min(percent, 1f));
                updateCursor(percent);
            }
        } catch (Exception ignored) {}
    }

    private void updateCursor(float percent) {
        if (amplitudes.isEmpty()) return;

        progressIndex = (int) (percent * amplitudes.size());
        progressIndex = Math.max(0, Math.min(progressIndex, amplitudes.size() - 1));
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopProgressTracking();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        if (amplitudes.isEmpty()) return;

        float centerY = getHeight() / 2f;
        float spacing = 12f;

        for (int idx = 0; idx < amplitudes.size(); idx++) {

            float x = idx * spacing;
            float amp = amplitudes.get(idx);

            Paint paint =
                    (idx <= progressIndex)
                            ? playedPaint
                            : unplayedPaint;

            canvas.drawLine(
                    x,
                    centerY - amp,
                    x,
                    centerY + amp,
                    paint
            );
        }

        // Curseur
        if (progressIndex >= 0 &&
                progressIndex < amplitudes.size()) {

            float cursorX = progressIndex * spacing;

            canvas.drawCircle(
                    cursorX,
                    centerY,
                    10f,
                    cursorPaint
                );
        }
    }
}
