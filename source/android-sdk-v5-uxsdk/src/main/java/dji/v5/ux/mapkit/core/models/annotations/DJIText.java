package dji.v5.ux.mapkit.core.models.annotations;

import dji.v5.ux.mapkit.core.models.DJILatLng;

public interface DJIText {

    void remove();

    void setPosition(DJILatLng position);

    void setText(String text);
}
