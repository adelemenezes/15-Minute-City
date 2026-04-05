package org.example.map;

import java.util.List;
import java.util.function.Consumer;

import com.esri.arcgisruntime.data.ServiceFeatureTable;
import com.esri.arcgisruntime.layers.ArcGISMapImageLayer;
import com.esri.arcgisruntime.layers.ArcGISMapImageSublayer;
import com.esri.arcgisruntime.layers.FeatureLayer;
import com.esri.arcgisruntime.loadable.LoadStatus;
import com.esri.arcgisruntime.mapping.ArcGISMap;
import com.esri.arcgisruntime.mapping.BasemapStyle;
import com.esri.arcgisruntime.mapping.Viewpoint;
import com.esri.arcgisruntime.mapping.view.MapView;
import com.esri.arcgisruntime.symbology.SimpleFillSymbol;
import com.esri.arcgisruntime.symbology.SimpleLineSymbol;
import com.esri.arcgisruntime.symbology.SimpleMarkerSymbol;
import com.esri.arcgisruntime.symbology.SimpleRenderer;

public class MapManager {

    public LayerBundle setupMapAndLayers(
            MapView mapView,
            List<ServiceFeatureTable> bikePathTables,
            Runnable refreshReadinessState,
            Consumer<ServiceFeatureTable> onBoundaryTableReady
    ) {
        ArcGISMap map = new ArcGISMap(BasemapStyle.ARCGIS_DARK_GRAY);
        mapView.setMap(map);
        mapView.setViewpoint(new Viewpoint(30.4383, -84.2807, 180000));

        ServiceFeatureTable boundaryTable = new ServiceFeatureTable(LayerConfig.BOUNDARY_URL);
        FeatureLayer boundaryLayer = new FeatureLayer(boundaryTable);
        SimpleLineSymbol boundaryOutline = new SimpleLineSymbol(
                SimpleLineSymbol.Style.SOLID,
                LayerConfig.BOUNDARY_OUTLINE,
                2.0f
        );
        SimpleFillSymbol boundaryFill = new SimpleFillSymbol(
                SimpleFillSymbol.Style.NULL,
                0x00000000,
                boundaryOutline
        );
        boundaryLayer.setRenderer(new SimpleRenderer(boundaryFill));
        map.getOperationalLayers().add(boundaryLayer);

        ServiceFeatureTable librariesTable = new ServiceFeatureTable(LayerConfig.LIBRARIES_URL);
        FeatureLayer librariesLayer = new FeatureLayer(librariesTable);
        librariesLayer.setRenderer(new SimpleRenderer(
                new SimpleMarkerSymbol(
                        SimpleMarkerSymbol.Style.TRIANGLE,
                        LayerConfig.LIBRARY_COLOR,
                        10
                )
        ));
        map.getOperationalLayers().add(librariesLayer);

        ServiceFeatureTable medicalTable = new ServiceFeatureTable(LayerConfig.MEDICAL_URL);
        FeatureLayer medicalLayer = new FeatureLayer(medicalTable);
        medicalLayer.setRenderer(new SimpleRenderer(
                new SimpleMarkerSymbol(
                        SimpleMarkerSymbol.Style.CROSS,
                        LayerConfig.MEDICAL_COLOR,
                        12
                )
        ));
        map.getOperationalLayers().add(medicalLayer);

        ServiceFeatureTable parksTable = new ServiceFeatureTable(LayerConfig.PARKS_URL);
        FeatureLayer parksLayer = new FeatureLayer(parksTable);
        SimpleLineSymbol parksOutline = new SimpleLineSymbol(
                SimpleLineSymbol.Style.SOLID,
                LayerConfig.PARK_OUTLINE,
                2.0f
        );
        SimpleFillSymbol parksFill = new SimpleFillSymbol(
                SimpleFillSymbol.Style.SOLID,
                LayerConfig.PARK_FILL,
                parksOutline
        );
        parksLayer.setRenderer(new SimpleRenderer(parksFill));
        parksLayer.setMinScale(0);
        parksLayer.setMaxScale(0);
        map.getOperationalLayers().add(parksLayer);
        parksTable.addDoneLoadingListener(refreshReadinessState);

        ArcGISMapImageLayer bikePathsImageLayer = new ArcGISMapImageLayer(LayerConfig.BIKE_MAPSERVER_URL);
        map.getOperationalLayers().add(bikePathsImageLayer);

        bikePathsImageLayer.addDoneLoadingListener(() -> {
            if (bikePathsImageLayer.getLoadStatus() != LoadStatus.LOADED) {
                refreshReadinessState.run();
                return;
            }

            bikePathTables.clear();

            for (int i = 0; i < bikePathsImageLayer.getSublayers().size(); i++) {
                ArcGISMapImageSublayer sublayer =
                        (ArcGISMapImageSublayer) bikePathsImageLayer.getSublayers().get(i);

                sublayer.loadAsync();

                sublayer.addDoneLoadingListener(() -> {
                    if (sublayer.getLoadStatus() == LoadStatus.LOADED) {
                        ServiceFeatureTable table = sublayer.getTable();
                        if (table != null) {
                            bikePathTables.add(table);
                        }

                        SimpleLineSymbol line = new SimpleLineSymbol(
                                SimpleLineSymbol.Style.SOLID,
                                LayerConfig.BIKE_COLOR,
                                2.0f
                        );
                        sublayer.setRenderer(new SimpleRenderer(line));
                        sublayer.setVisible(true);
                    }

                    refreshReadinessState.run();
                });
            }
        });

        boundaryTable.addDoneLoadingListener(() -> {
            onBoundaryTableReady.accept(boundaryTable);
            refreshReadinessState.run();
        });

        librariesTable.addDoneLoadingListener(refreshReadinessState);
        medicalTable.addDoneLoadingListener(refreshReadinessState);

        return new LayerBundle(
                boundaryTable,
                librariesTable,
                medicalTable,
                parksTable,
                bikePathTables,
                bikePathsImageLayer
        );
    }
}