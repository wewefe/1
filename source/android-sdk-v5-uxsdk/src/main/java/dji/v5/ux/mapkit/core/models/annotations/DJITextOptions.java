package dji.v5.ux.mapkit.core.models.annotations;

import java.util.List;

import dji.v5.ux.mapkit.core.models.DJILatLng;

public class DJITextOptions {
    public static final String ANCHOR_CENTER = "center";
    public static final String ANCHOR_TOP = "top";
    public static final String ANCHOR_BOTTOM = "bottom";
    public static final String ANCHOR_LEFT = "left";
    public static final String ANCHOR_RIGHT = "right";
    public static final String ANCHOR_TOP_LEFT = "top_left";
    public static final String ANCHOR_TOP_RIGHT = "top_right";
    public static final String ANCHOR_BOTTOM_LEFT = "bottom_left";
    public static final String ANCHOR_BOTTOM_RIGHT = "bottom_right";
    private String mText;
    private DJILatLng mPosition;

    private int mFontSize;

    private int mFontColor;

    private int mBackgroundColor;

    private float mZIndex;

    private String mAnchor = ANCHOR_CENTER;

    private List<Double> mOffset;

    public DJITextOptions() {

    }
    public String getAnchor() {
        return mAnchor;
    }
    public List<Double> getOffset() {
        return mOffset;
    }


    public DJITextOptions offset(List<Double> mOffset) {
        this.mOffset = mOffset;
        return this;
    }

    public DJITextOptions anchor(String mAnchor) {
        this.mAnchor = mAnchor;
        return this;
    }

    public DJILatLng getPosition() {
        return mPosition;
    }

    public String getText() {
        return mText;
    }

    public DJITextOptions text(String mText) {
        this.mText = mText;
        return this;
    }

    public DJITextOptions position(DJILatLng mPosition) {
        this.mPosition = mPosition;
        return this;
    }

    public int getFontSize() {
        return mFontSize;
    }

    public DJITextOptions fontSize(int mFontSize) {
        this.mFontSize = mFontSize;
        return this;
    }

    public int getFontColor() {
        return mFontColor;
    }

    public DJITextOptions fontColor(int mFontColor) {
        this.mFontColor = mFontColor;
        return this;
    }

    public int getBackgroundColor() {
        return mBackgroundColor;
    }

    public DJITextOptions backgroundColor(int mBackgroundColor) {
        this.mBackgroundColor = mBackgroundColor;
        return this;
    }

    public float getZIndex() {
        return mZIndex;
    }

    public DJITextOptions zIndex(float mZIndex) {
        this.mZIndex = mZIndex;
        return this;
    }
}
