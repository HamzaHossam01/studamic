package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.util.Frames;

/** A round profile picture with the frame the person picked drawn around it. */
public class FramedAvatarView extends View {

    private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    private AvatarDrawable avatar;
    private String frameId = Frames.NONE;
    private int frameColor;
    private int frameStyle;
    private boolean dimmed;

    public FramedAvatarView(Context context) {
        super(context);
        background.setColor(Tok.color(R.attr.tok_sky_base));
    }

    public void setPhoto(String photoBase64, String name) {
        avatar = new AvatarDrawable(photoBase64, name,
                Tok.color(R.attr.tok_sky_base));
        invalidate();
    }

    public void setPhotoBitmap(android.graphics.Bitmap photo, String name) {
        avatar = new AvatarDrawable(photo, name,
                Tok.color(R.attr.tok_sky_base));
        invalidate();
    }

    /** A plain person shape for frame previews. */
    public void setSilhouette() {
        avatar = AvatarDrawable.silhouette(
                Tok.color(R.attr.tok_surface_alt));
        invalidate();
    }

    public void setFrame(String id) {
        frameId = id == null ? Frames.NONE : id;
        Frames.Frame frame = Frames.byId(frameId);
        if (frame == null) {
            frameColor = 0;
            frameStyle = 0;
        } else {
            frameColor = ContextCompat.getColor(getContext(), frame.colorRes);
            frameStyle = frame.style;
        }
        invalidate();
    }

    public void setDimmed(boolean dimmed) {
        this.dimmed = dimmed;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        // the developer frame keeps a band free above the circle for its crown
        float ring = frameStyle == 0 ? 0f : (frameStyle == 6 ? 13f : 3.5f) * density;
        float radius = Math.min(cx, cy) - ring;
        if (radius <= 0) {
            return;
        }
        if (avatar != null) {
            avatar.setBounds((int) (cx - radius), (int) (cy - radius),
                    (int) (cx + radius), (int) (cy + radius));
            avatar.draw(canvas);
        } else {
            canvas.drawCircle(cx, cy, radius, background);
        }
        if (dimmed) {
            Paint veil = new Paint(Paint.ANTI_ALIAS_FLAG);
            veil.setColor(0x99000000);
            canvas.drawCircle(cx, cy, radius, veil);
        }
        if (frameStyle != 0) {
            int color = dimmed ? (frameColor & 0x00FFFFFF) | 0x8C000000 : frameColor;
            FrameArt.draw(canvas, cx, cy, radius + ring / 2f, color, frameStyle, density);
        }
    }
}
