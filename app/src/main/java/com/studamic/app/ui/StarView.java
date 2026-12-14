package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;

/**
 * The sky's star, drawn as the design draws it: a hand-drawn four-point body, a dashed ring and
 * a soft glow. It is a shape, not a glyph, so it never mirrors and never depends on a font.
 */
public class StarView extends View {

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public StarView(Context context) {
        super(context);
        init();
    }

    public StarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public StarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        body.setColor(Tok.color(R.attr.tok_star_body));
        // on paper the star is a stroked shape; on dark it is filled and stroked by nothing
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(Tok.color(R.attr.tok_star_stroke));
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(Tok.color(R.attr.tok_star_ring));
        ring.setStrokeCap(Paint.Cap.ROUND);
        glow.setColor(Tok.color(R.attr.tok_star_glow));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight());
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        // The design's viewBox is 200 wide; everything below is that box scaled to the view.
        float k = size / 200f;

        // glow: a soft radial halo behind the body, never a hard edge
        int glowColor = Tok.color(getContext(), R.attr.tok_star_glow);
        glow.setShader(new RadialGradient(cx, cy, 70f * k, new int[]{glowColor, glowColor & 0x00FFFFFF},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, 70f * k, glow);

        ring.setStrokeWidth(Math.max(1f, 1f * k));
        ring.setPathEffect(new DashPathEffect(new float[]{2f * k, 8f * k}, 0f));
        canvas.drawCircle(cx, cy, 58f * k, ring);

        path.reset();
        path.moveTo(cx, cy - 44f * k);
        path.cubicTo(cx + 4.5f * k, cy - 15f * k, cx + 13f * k, cy - 5.5f * k, cx + 43f * k, cy);
        path.cubicTo(cx + 13f * k, cy + 5.5f * k, cx + 4.5f * k, cy + 15f * k, cx, cy + 44f * k);
        path.cubicTo(cx - 5f * k, cy + 15f * k, cx - 13.5f * k, cy + 5.5f * k, cx - 43f * k, cy);
        path.cubicTo(cx - 13.5f * k, cy - 5.5f * k, cx - 5f * k, cy - 15f * k, cx, cy - 44f * k);
        path.close();
        canvas.drawPath(path, body);
        float strokeWidth = getResources().getDimension(R.dimen.star_stroke);
        if (strokeWidth > 0f) {
            stroke.setStrokeWidth(strokeWidth);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(path, stroke);
        }
    }
}
