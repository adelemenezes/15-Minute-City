package org.example;

import java.util.List;
import java.util.concurrent.ExecutionException;

import com.esri.arcgisruntime.ArcGISRuntimeEnvironment;
import com.esri.arcgisruntime.concurrent.ListenableFuture;
import com.esri.arcgisruntime.data.ServiceFeatureTable;
import com.esri.arcgisruntime.geometry.Point;
import com.esri.arcgisruntime.layers.FeatureLayer;
import com.esri.arcgisruntime.mapping.ArcGISMap;
import com.esri.arcgisruntime.mapping.BasemapStyle;
import com.esri.arcgisruntime.mapping.Viewpoint;
import com.esri.arcgisruntime.mapping.view.Graphic;
import com.esri.arcgisruntime.mapping.view.GraphicsOverlay;
import com.esri.arcgisruntime.mapping.view.MapView;
import com.esri.arcgisruntime.symbology.SimpleMarkerSymbol;
import com.esri.arcgisruntime.tasks.geocode.GeocodeParameters;
import com.esri.arcgisruntime.tasks.geocode.GeocodeResult;
import com.esri.arcgisruntime.tasks.geocode.LocatorTask;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class App extends Application {

  // --- UI ---
  private MapView mapView;
  private TextField searchBox;

  // --- Geocoding ---
  private LocatorTask locatorTask;
  private GeocodeParameters geocodeParameters;

  // --- Graphics ---
  private GraphicsOverlay graphicsOverlay;

  // --- Constants ---
  private static final String WORLD_GEOCODE_SERVICE =
      "https://geocode-api.arcgis.com/arcgis/rest/services/World/GeocodeServer";

  private static final String STATES_URL =
      "https://services.arcgis.com/P3ePLMYs2RVChkJx/arcgis/rest/services/USA_States_Generalized_Boundaries/FeatureServer/0";
  private static final String CITIES_URL =
      "https://services.arcgis.com/P3ePLMYs2RVChkJx/arcgis/rest/services/USA_Major_Cities_/FeatureServer/0";

  @Override
  public void start(Stage stage) {
    // 1) Auth via environment variable (no hard-coded key)
    String apiKey = System.getenv("ARCGIS_API_KEY");
    if (apiKey == null || apiKey.isBlank()) {
      throw new IllegalStateException(
          "Missing ARCGIS_API_KEY environment variable. " +
          "Set it in your shell (export ARCGIS_API_KEY=...) or in your IDE Run Configuration.");
    }
    ArcGISRuntimeEnvironment.setApiKey(apiKey);

    // 2) Build UI shell
    BorderPane root = new BorderPane();
    root.setPadding(new Insets(10));

    // 3) Map + overlays
    mapView = new MapView();
    graphicsOverlay = new GraphicsOverlay();
    mapView.getGraphicsOverlays().add(graphicsOverlay);
    root.setCenter(mapView);

    // 4) Search UI
    searchBox = buildSearchBox();
    root.setTop(searchBox);

    // 5) Map contents
    setupMap();
    addOperationalLayers();

    // 6) Geocoding
    setupGeocoding();
    wireSearchHandler();

    // 7) Stage
    Scene scene = new Scene(root, 800, 700);
    stage.setTitle("Search for an address");
    stage.setScene(scene);
    stage.show();
  }

  private TextField buildSearchBox() {
    TextField tf = new TextField();
    tf.setPromptText("Search for an address or place");
    tf.setMaxWidth(450);
    return tf;
  }

  private void setupMap() {
    ArcGISMap map = new ArcGISMap(BasemapStyle.ARCGIS_TOPOGRAPHIC);
    mapView.setMap(map);

    // Your viewpoint (Tallahassee-ish)
    mapView.setViewpoint(new Viewpoint(30.442803, -84.298185, 144447.638572));
  }

  private void addOperationalLayers() {
    ArcGISMap map = mapView.getMap();
    if (map == null) return;

    ServiceFeatureTable statesTable = new ServiceFeatureTable(STATES_URL);
    ServiceFeatureTable citiesTable = new ServiceFeatureTable(CITIES_URL);

    map.getOperationalLayers().add(new FeatureLayer(citiesTable));
    map.getOperationalLayers().add(new FeatureLayer(statesTable));
  }

  private void setupGeocoding() {
    locatorTask = new LocatorTask(WORLD_GEOCODE_SERVICE);

    geocodeParameters = new GeocodeParameters();
    geocodeParameters.setMaxResults(5);
  }

  private void wireSearchHandler() {
    searchBox.setOnAction(evt -> {
      String query = searchBox.getText();
      if (query == null || query.trim().isEmpty()) return;
      geocodeAndDisplay(query.trim());
    });
  }

  private void geocodeAndDisplay(String query) {
    ListenableFuture<List<GeocodeResult>> future = locatorTask.geocodeAsync(query, geocodeParameters);

    future.addDoneListener(() -> {
      try {
        List<GeocodeResult> results = future.get();
        if (results == null || results.isEmpty()) {
          showAlert("No results", "No matching address/place found.");
          return;
        }

        GeocodeResult best = results.get(0);
        Point location = best.getDisplayLocation();

        // Clear old marker(s)
        graphicsOverlay.getGraphics().clear();

        // Add marker
        SimpleMarkerSymbol pin =
            new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.CIRCLE, 0xFF1E90FF, 12);
        Graphic g = new Graphic(location, pin);
        graphicsOverlay.getGraphics().add(g);

        // Zoom
        mapView.setViewpointCenterAsync(location, 10000);

      } catch (InterruptedException | ExecutionException e) {
        showAlert("Geocode error", e.getMessage());
      }
    });
  }

  private void showAlert(String title, String msg) {
    Alert alert = new Alert(Alert.AlertType.INFORMATION);
    alert.setTitle(title);
    alert.setHeaderText(null);
    alert.setContentText(msg);
    alert.show();
  }

  @Override
  public void stop() {
    if (mapView != null) mapView.dispose();
  }
}