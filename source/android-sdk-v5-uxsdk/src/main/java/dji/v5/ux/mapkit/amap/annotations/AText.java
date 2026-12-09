package dji.v5.ux.mapkit.amap.annotations;

import com.amap.api.maps.model.Text;

import dji.v5.ux.mapkit.amap.utils.AMapUtils;
import dji.v5.ux.mapkit.core.models.DJILatLng;
import dji.v5.ux.mapkit.core.models.annotations.DJIText;

public class AText implements DJIText {

    private Text mText;

    public AText(Text text) {
        this.mText = text;
    }


    @Override
    public void remove() {
        mText.remove();
    }

    @Override
    public void setPosition(DJILatLng position) {
        mText.setPosition(AMapUtils.fromDJILatLng(position));
    }

    @Override
    public void setText(String text) {
        mText.setText(text);
    }
}
