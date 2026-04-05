package org.example.map;

import java.util.List;

import com.esri.arcgisruntime.data.ServiceFeatureTable;
import com.esri.arcgisruntime.layers.ArcGISMapImageLayer;

public class LayerBundle {
    private final ServiceFeatureTable boundaryTable;
    private final ServiceFeatureTable librariesTable;
    private final ServiceFeatureTable medicalTable;
    private final ServiceFeatureTable parksTable;
    private final List<ServiceFeatureTable> bikePathTables;
    private final ArcGISMapImageLayer bikePathsImageLayer;

    public LayerBundle(
            ServiceFeatureTable boundaryTable,
            ServiceFeatureTable librariesTable,
            ServiceFeatureTable medicalTable,
            ServiceFeatureTable parksTable,
            List<ServiceFeatureTable> bikePathTables,
            ArcGISMapImageLayer bikePathsImageLayer
    ) {
        this.boundaryTable = boundaryTable;
        this.librariesTable = librariesTable;
        this.medicalTable = medicalTable;
        this.parksTable = parksTable;
        this.bikePathTables = bikePathTables;
        this.bikePathsImageLayer = bikePathsImageLayer;
    }

    public ServiceFeatureTable getBoundaryTable() {
        return boundaryTable;
    }

    public ServiceFeatureTable getLibrariesTable() {
        return librariesTable;
    }

    public ServiceFeatureTable getMedicalTable() {
        return medicalTable;
    }

    public ServiceFeatureTable getParksTable() {
        return parksTable;
    }

    public List<ServiceFeatureTable> getBikePathTables() {
        return bikePathTables;
    }

    public ArcGISMapImageLayer getBikePathsImageLayer() {
        return bikePathsImageLayer;
    }
}