package com.studamic.app.ui;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

/**
 * A list that reports its full height so it can live inside a page scroll instead of
 * scrolling on its own. Without this a list inside a scroll view measures as zero and
 * the rows silently disappear.
 */
public class WrapRecyclerView extends RecyclerView {

    public WrapRecyclerView(@NonNull Context context) {
        super(context);
    }

    public WrapRecyclerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public WrapRecyclerView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int unbounded = MeasureSpec.makeMeasureSpec(
                MeasureSpec.getSize(heightSpec) == 0
                        ? Integer.MAX_VALUE >> 2 : Integer.MAX_VALUE >> 2,
                MeasureSpec.AT_MOST);
        super.onMeasure(widthSpec, unbounded);
    }
}
