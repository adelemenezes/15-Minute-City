package org.example.map;

public final class LayerConfig {

    private LayerConfig() {
    }

    public static final int LIBRARY_COLOR = 0xFF38BDF8;
    public static final int MEDICAL_COLOR = 0xFFEF4444;
    public static final int BOUNDARY_OUTLINE = 0xFF94A3B8;
    public static final int PARK_OUTLINE = 0xFF22C55E;
    public static final int PARK_FILL = 0x2200FF88;
    public static final int BIKE_COLOR = 0xFFF472B6;

    public static final String BOUNDARY_URL =
            "https://services.arcgis.com/ptvDyBs1KkcwzQNJ/arcgis/rest/services/Leon_County_Boundary/FeatureServer/1";
    public static final String LIBRARIES_URL =
            "https://services.arcgis.com/ptvDyBs1KkcwzQNJ/arcgis/rest/services/library2/FeatureServer/0";
    public static final String MEDICAL_URL =
            "https://services6.arcgis.com/Do88DoK2xjTUCXd1/arcgis/rest/services/OSM_NA_Medical/FeatureServer/0";
    public static final String PARKS_URL =
            "https://intervector.leoncountyfl.gov/intervector/rest/services/MapServices/TLC_OverlayParks_D_WM/MapServer/1";
    public static final String BIKE_MAPSERVER_URL =
            "https://intervector.leoncountyfl.gov/intervector/rest/services/MapServices/TLC_OverlayBikeTallahasseeRoutes_D_WM/MapServer";
}