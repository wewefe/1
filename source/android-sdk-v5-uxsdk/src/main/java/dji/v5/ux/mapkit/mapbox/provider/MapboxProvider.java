package dji.v5.ux.mapkit.mapbox.provider;

import android.content.Context;

import androidx.annotation.NonNull;

import com.amap.api.services.core.AMapException;
import com.mapbox.maps.MapInitOptions;
import com.mapbox.maps.plugin.Plugin;

import java.util.List;

import dji.v5.ux.mapkit.core.Mapkit;
import dji.v5.ux.mapkit.core.MapkitOptions;
import dji.v5.ux.mapkit.core.maps.DJIMapViewInternal;
import dji.v5.ux.mapkit.core.places.IInternalPlacesClient;
import dji.v5.ux.mapkit.core.providers.MapProvider;
import dji.v5.ux.mapkit.mapbox.map.MapboxMapView;

public class MapboxProvider extends MapProvider {
    @Override
    protected DJIMapViewInternal requestMapView(@NonNull Context context, @NonNull MapkitOptions mapkitOptions) {
        DJIMapViewInternal mapView = null;

        final int mapType = mapkitOptions.getMapType();
        Mapkit.mapType(mapType);
        Mapkit.mapProvider(providerType);
//        MapLibre.getInstance(context.getApplicationContext());

        MapInitOptions mapInitOptions = new MapInitOptions(context);
        mapInitOptions.setPlugins(List.of(
                new Plugin.Mapbox(Plugin.MAPBOX_CAMERA_PLUGIN_ID),
                new Plugin.Mapbox(Plugin.MAPBOX_GESTURES_PLUGIN_ID),
//                new Plugin.Mapbox(Plugin.MAPBOX_ATTRIBUTION_PLUGIN_ID),
                new Plugin.Mapbox(Plugin.MAPBOX_LOCATION_COMPONENT_PLUGIN_ID),
//                new Plugin.Mapbox(Plugin.MAPBOX_SCALEBAR_PLUGIN_ID),
                new Plugin.Mapbox(Plugin.MAPBOX_ANNOTATION_PLUGIN_ID),
                new Plugin.Mapbox(Plugin.MAPBOX_LIFECYCLE_PLUGIN_ID),
                new Plugin.Mapbox(Plugin.MAPBOX_MAP_OVERLAY_PLUGIN_ID),
                new Plugin.Mapbox(Plugin.MAPBOX_VIEWPORT_PLUGIN_ID)
        ));
//        mapInitOptions.setCameraOptions(new CameraOptions.Builder().zoom(12d).build());
        mapView = new MapboxMapView(context, mapInitOptions);
//        Mapbox.getInstance(context.getApplicationContext(), Mapkit.getMapboxAccessToken());
//        MapLibreMapOptions options = MapLibreMapOptions.createFromAttributes(context);
//        options.textureMode(true);
//        options.attributionGravity(Gravity.BOTTOM | Gravity.RIGHT);
//        options.logoGravity(Gravity.BOTTOM | Gravity.RIGHT);
//        options.logoMargins(new int[]{0, 0, 75, 12});
//        mapView = new MaplibreMapView(context, options);

        return mapView;
    }

    @Override
    protected IInternalPlacesClient requestGeocodingClient(Context context, MapkitOptions mapkitOptions) throws AMapException {
        return null;
    }
}
