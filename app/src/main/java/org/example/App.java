package org.example;

import java.util.Iterator;
import java.util.concurrent.ExecutionException;

import com.esri.arcgisruntime.ArcGISRuntimeEnvironment;
import com.esri.arcgisruntime.concurrent.ListenableFuture;
import com.esri.arcgisruntime.data.Feature;
import com.esri.arcgisruntime.data.FeatureQueryResult;
import com.esri.arcgisruntime.data.QueryParameters;
import com.esri.arcgisruntime.data.ServiceFeatureTable;
import com.esri.arcgisruntime.geometry.Envelope;
import com.esri.arcgisruntime.geometry.Geometry;
import com.esri.arcgisruntime.geometry.GeometryEngine;
import com.esri.arcgisruntime.geometry.Point;
import com.esri.arcgisruntime.geometry.SpatialReferences;
import com.esri.arcgisruntime.layers.FeatureLayer;
import com.esri.arcgisruntime.mapping.ArcGISMap;
import com.esri.arcgisruntime.mapping.BasemapStyle;
import com.esri.arcgisruntime.mapping.Viewpoint;
import com.esri.arcgisruntime.mapping.view.Graphic;
import com.esri.arcgisruntime.mapping.view.GraphicsOverlay;
import com.esri.arcgisruntime.mapping.view.MapView;
import com.esri.arcgisruntime.symbology.SimpleFillSymbol;
import com.esri.arcgisruntime.symbology.SimpleLineSymbol;
import com.esri.arcgisruntime.symbology.SimpleMarkerSymbol;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class App extends Application {

    // --- Map ---
    private MapView mapView;
    private GraphicsOverlay originOverlay;
    private GraphicsOverlay analysisOverlay;

    // --- Data sources (tables) ---
    private ServiceFeatureTable statesTable;
    private ServiceFeatureTable countiesTable;

    // --- App state ---
    private Point originPoint;              // persisted origin for later analysis
    private Graphic originGraphic;          // exactly one marker
    private Graphic bufferGraphic;          // exactly one buffer polygon (optional)

    // --- UI controls ---
    private ComboBox<String> searchTypeCombo;   // State / County
    private TextField nameField;               // state or county name
    private TextField countyStateField;        // required if County
    private Label originLabel;

    private RadioButton bufferModeRadio;
    private RadioButton routingModeRadio;
    private TextField bufferDistanceField;

    // --- Constants ---
    // Replace these with your chosen Living Atlas items once you confirm fields.
    // Your existing states URL is OK; you need to add a counties layer URL.
    private static final String STATES_URL
            = "https://services.arcgis.com/P3ePLMYs2RVChkJx/arcgis/rest/services/USA_States_Generalized_Boundaries/FeatureServer/0";

    // You must pick a counties generalized boundaries layer. Put its FeatureServer/0 URL here.
    // Example placeholder (NOT guaranteed): replace with the one you select on Day 1.
    private static final String COUNTIES_URL
            = "https://services.arcgis.com/P3ePLMYs2RVChkJx/arcgis/rest/services/USA_Counties_Generalized_Boundaries/FeatureServer/0";

    // Field names (confirm on Day 1 by inspecting the layer fields)
    private static final String STATES_NAME_FIELD = "STATE_NAME";
    private static final String COUNTIES_NAME_FIELD = "NAME";
    private static final String COUNTIES_STATE_FIELD = "STATE_NAME";

    @Override
    public void start(Stage stage) {
        // Auth via env var
        String apiKey = System.getenv("ARCGIS_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Missing ARCGIS_API_KEY environment variable. Set it in your shell or IDE run configuration.");
        }
        ArcGISRuntimeEnvironment.setApiKey(apiKey);

        // Root layout
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        // Map + overlays
        mapView = new MapView();
        originOverlay = new GraphicsOverlay();
        analysisOverlay = new GraphicsOverlay();
        mapView.getGraphicsOverlays().add(originOverlay);
        mapView.getGraphicsOverlays().add(analysisOverlay);
        root.setCenter(mapView);

        // UI panels
        VBox leftPanel = buildLeftPanel();
        root.setLeft(leftPanel);
        BorderPane.setMargin(leftPanel, new Insets(0, 10, 0, 0));

        setupMapAndLayers();
        wireSearchUI();
        wireMapClickForOrigin();
        wireAnalysisUI();

        Scene scene = new Scene(root, 1100, 700);
        stage.setTitle("DIS Sprint: Search → Zoom → Drop Origin (Buffer scaffold)");
        stage.setScene(scene);
        stage.show();
    }

    private VBox buildLeftPanel() {
        // Search section
        Label searchTitle = new Label("Search → Zoom");
        searchTypeCombo = new ComboBox<>();
        searchTypeCombo.getItems().addAll("State", "County");
        searchTypeCombo.setValue("State");

        nameField = new TextField();
        nameField.setPromptText("Name (e.g., Florida / Leon)");

        countyStateField = new TextField();
        countyStateField.setPromptText("State (required for County)");
        countyStateField.setDisable(true);

        Button zoomButton = new Button("Zoom");

        HBox zoomRow = new HBox(8, zoomButton);
        VBox searchBox = new VBox(8, searchTitle, searchTypeCombo, nameField, countyStateField, zoomRow);
        searchBox.setPadding(new Insets(10));
        searchBox.setStyle("-fx-border-color: #edd490; -fx-border-radius: 4; -fx-background-radius: 4;");

        // Origin section
        Label originTitle = new Label("Origin");
        originLabel = new Label("None");
        Button clearOriginBtn = new Button("Clear");
        HBox originRow = new HBox(8, clearOriginBtn);
        VBox originBox = new VBox(8, originTitle, originLabel, originRow);
        originBox.setPadding(new Insets(10));
        originBox.setStyle("-fx-border-color: #d18c8c; -fx-border-radius: 4; -fx-background-radius: 4;");

        // Analysis section
        Label analysisTitle = new Label("Analysis Mode");
        ToggleGroup modeGroup = new ToggleGroup();
        bufferModeRadio = new RadioButton("Buffer");
        routingModeRadio = new RadioButton("Routing");
        bufferModeRadio.setToggleGroup(modeGroup);
        routingModeRadio.setToggleGroup(modeGroup);
        bufferModeRadio.setSelected(true);

        bufferDistanceField = new TextField("1000");
        bufferDistanceField.setPromptText("Buffer distance (meters)");

        Button runBtn = new Button("Run");

        VBox analysisBox = new VBox(8, analysisTitle, bufferModeRadio, routingModeRadio,
                new Label("Distance (meters)"), bufferDistanceField, runBtn);
        analysisBox.setPadding(new Insets(10));
        analysisBox.setStyle("-fx-border-color: #edd490; -fx-border-radius: 4; -fx-background-radius: 4;");

        // Wire buttons (store references via lambdas calling methods)
        zoomButton.setOnAction(e -> onZoomClicked());
        clearOriginBtn.setOnAction(e -> clearOriginAndAnalysis());
        runBtn.setOnAction(e -> onRunAnalysis());

        VBox panel = new VBox(12, searchBox, originBox, analysisBox);
        panel.setPrefWidth(320);
        return panel;
    }

    private void setupMapAndLayers() {
        ArcGISMap map = new ArcGISMap(BasemapStyle.ARCGIS_TOPOGRAPHIC);
        mapView.setMap(map);
        mapView.setViewpoint(new Viewpoint(39.5, -98.35, 2.5e7)); // continental US

        // Tables + layers
        statesTable = new ServiceFeatureTable(STATES_URL);
        FeatureLayer statesLayer = new FeatureLayer(statesTable);
        map.getOperationalLayers().add(statesLayer);

        if (COUNTIES_URL != null && COUNTIES_URL.startsWith("http")) {
            countiesTable = new ServiceFeatureTable(COUNTIES_URL);
            FeatureLayer countiesLayer = new FeatureLayer(countiesTable);
            map.getOperationalLayers().add(countiesLayer);
        } else {
            countiesTable = null;
        }
    }

    private void wireSearchUI() {
        searchTypeCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean isCounty = "County".equalsIgnoreCase(newVal);
            countyStateField.setDisable(!isCounty);
        });
    }

    private void onZoomClicked() {
        String type = searchTypeCombo.getValue();
        String name = safeTrim(nameField.getText());

        if (name.isEmpty()) {
            showAlert("Missing input", "Enter a state or county name.");
            return;
        }

        if ("State".equalsIgnoreCase(type)) {
            zoomToState(name);
            return;
        }

        // County
        if (countiesTable == null) {
            showAlert("Counties not configured",
                    "COUNTIES_URL is not set yet. Add a counties FeatureServer/0 URL (Day 1).");
            return;
        }

        String state = safeTrim(countyStateField.getText());
        if (state.isEmpty()) {
            showAlert("Need state", "For counties, enter a state name to disambiguate (e.g., Florida).");
            return;
        }
        zoomToCounty(name, state);
    }

    private void zoomToState(String stateName) {
        QueryParameters qp = new QueryParameters();
        // Use UPPER for case-insensitive matching if the service supports it; otherwise exact match.
        qp.setWhereClause("UPPER(" + STATES_NAME_FIELD + ") = UPPER('" + escapeSql(stateName) + "')");
        qp.setReturnGeometry(true);

        ListenableFuture<FeatureQueryResult> future = statesTable.queryFeaturesAsync(qp);
        future.addDoneListener(() -> {
            try {
                FeatureQueryResult result = future.get();
                Feature feature = firstFeatureOrNull(result);
                if (feature == null) {
                    showAlert("No results", "No state matched: " + stateName);
                    return;
                }
                zoomToGeometry(feature.getGeometry(), 1.1);
            } catch (InterruptedException | ExecutionException e) {
                showAlert("State query error", e.getMessage());
            }
        });
    }

    private void zoomToCounty(String countyName, String stateName) {
        QueryParameters qp = new QueryParameters();
        qp.setWhereClause(
                "UPPER(" + COUNTIES_NAME_FIELD + ") = UPPER('" + escapeSql(countyName) + "') AND "
                + "UPPER(" + COUNTIES_STATE_FIELD + ") = UPPER('" + escapeSql(stateName) + "')");
        qp.setReturnGeometry(true);

        ListenableFuture<FeatureQueryResult> future = countiesTable.queryFeaturesAsync(qp);
        future.addDoneListener(() -> {
            try {
                FeatureQueryResult result = future.get();
                Feature feature = firstFeatureOrNull(result);
                if (feature == null) {
                    showAlert("No results", "No county matched: " + countyName + ", " + stateName);
                    return;
                }
                zoomToGeometry(feature.getGeometry(), 1.15);
            } catch (InterruptedException | ExecutionException e) {
                showAlert("County query error", e.getMessage());
            }
        });
    }

    private void zoomToGeometry(Geometry geom, double paddingFactor) {
        if (geom == null) {
            return;
        }
        Envelope extent = geom.getExtent();
        if (extent == null) {
            return;
        }

        Envelope padded = expandEnvelope(extent, paddingFactor);
        mapView.setViewpointGeometryAsync(padded, 50);
    }

    private Envelope expandEnvelope(Envelope env, double factor) {
        double cx = (env.getXMin() + env.getXMax()) / 2.0;
        double cy = (env.getYMin() + env.getYMax()) / 2.0;
        double w = (env.getXMax() - env.getXMin()) * factor;
        double h = (env.getYMax() - env.getYMin()) * factor;

        return new Envelope(cx - w / 2.0, cy - h / 2.0, cx + w / 2.0, cy + h / 2.0, env.getSpatialReference());
    }

    private void wireMapClickForOrigin() {
        mapView.setOnMouseClicked(e -> {
            if (e.getButton() != MouseButton.PRIMARY) {
                return;
            }

            Point2D screen = new Point2D(e.getX(), e.getY());
            Point mapPoint = mapView.screenToLocation(screen);
            if (mapPoint == null) {
                return;
            }

            // Store in app state (persisted)
            originPoint = (Point) GeometryEngine.project(mapPoint, SpatialReferences.getWgs84());

            // Replace marker (exactly one)
            originOverlay.getGraphics().clear();
            originGraphic = new Graphic(mapPoint,
                    new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.CIRCLE, 0xFF1E90FF, 12));
            originOverlay.getGraphics().add(originGraphic);

            updateOriginPanel();

            // If buffer mode is active and a buffer exists, refresh it on new origin
            if (bufferModeRadio.isSelected() && bufferGraphic != null) {
                runBuffer(); // re-runs and replaces polygon
            }
        });
    }

    private void updateOriginPanel() {
        if (originPoint == null) {
            originLabel.setText("None");
            return;
        }
        originLabel.setText(String.format("Lat: %.6f\nLon: %.6f",
                originPoint.getY(), originPoint.getX()));
    }

    private void clearOriginAndAnalysis() {
        originPoint = null;
        originGraphic = null;
        bufferGraphic = null;
        originOverlay.getGraphics().clear();
        analysisOverlay.getGraphics().clear();
        updateOriginPanel();
    }

    private void wireAnalysisUI() {
        routingModeRadio.selectedProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                // Optional: disable distance field when routing selected
            }
        });
    }

    private void onRunAnalysis() {
        if (originPoint == null) {
            showAlert("No origin", "Click the map to drop an origin point before running analysis.");
            return;
        }

        if (routingModeRadio.isSelected()) {
            showAlert("Routing (stub)", "Routing mode is coming next sprint. Switch to Buffer for now.");
            return;
        }

        runBuffer();
    }

    private void runBuffer() {
        double meters;
        try {
            meters = Double.parseDouble(safeTrim(bufferDistanceField.getText()));
            if (meters <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            showAlert("Bad distance", "Enter a positive numeric buffer distance in meters.");
            return;
        }

        // Buffer needs planar units; WebMercator meters is easiest.
        Point originWebMerc = (Point) GeometryEngine.project(
                GeometryEngine.project(originPoint, SpatialReferences.getWgs84()),
                SpatialReferences.getWebMercator());

        Geometry buffer = GeometryEngine.buffer(originWebMerc, meters);

        // Replace polygon (exactly one)
        analysisOverlay.getGraphics().clear();
        SimpleLineSymbol outline = new SimpleLineSymbol(SimpleLineSymbol.Style.SOLID, 0xFF1E90FF, 2);
        SimpleFillSymbol fill = new SimpleFillSymbol(SimpleFillSymbol.Style.SOLID, 0x331E90FF, outline);
        bufferGraphic = new Graphic(buffer, fill);
        analysisOverlay.getGraphics().add(bufferGraphic);
    }

    private Feature firstFeatureOrNull(FeatureQueryResult result) {
        if (result == null) {
            return null;
        }
        Iterator<Feature> it = result.iterator();
        return it.hasNext() ? it.next() : null;
    }

    private String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }

    private String escapeSql(String s) {
        // Simple single-quote escaping for where clauses.
        return s.replace("'", "''");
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
        if (mapView != null) {
            mapView.dispose();
        }
    }
}
