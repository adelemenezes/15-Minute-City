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
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class App extends Application {

    // ── Map ──────────────────────────────────────────────────────────────────
    private MapView mapView;
    private GraphicsOverlay originOverlay;
    private GraphicsOverlay analysisOverlay;

    // ── Data sources ─────────────────────────────────────────────────────────
    private ServiceFeatureTable statesTable;
    private ServiceFeatureTable countiesTable;

    // ── App state ────────────────────────────────────────────────────────────
    private Point originPoint;
    private Graphic originGraphic;
    private Graphic bufferGraphic;

    // ── UI controls ──────────────────────────────────────────────────────────
    private ComboBox<String> searchTypeCombo;
    private TextField nameField;
    private TextField countyStateField;
    private Label originLabel;
    private RadioButton bufferModeRadio;
    private RadioButton routingModeRadio;
    private TextField bufferDistanceField;

    // ── Design tokens ────────────────────────────────────────────────────────
    /** Accent blue used for interactive elements and the origin marker. */
    private static final int ACCENT_COLOR    = 0xFF2563EB; // vivid blue
    /** Buffer fill: semi-transparent teal. */
    private static final int BUFFER_FILL     = 0x3014B8A0;
    /** Buffer outline: solid teal. */
    private static final int BUFFER_STROKE   = 0xFF0D9488;
    /** Origin marker: bright amber so it pops against the basemap. */
    private static final int ORIGIN_COLOR    = 0xFFF59E0B;

    // ── Service URLs ─────────────────────────────────────────────────────────
    private static final String STATES_URL
            = "https://services.arcgis.com/P3ePLMYs2RVChkJx/arcgis/rest/services/USA_States_Generalized_Boundaries/FeatureServer/0";
    private static final String COUNTIES_URL
            = "https://services.arcgis.com/P3ePLMYs2RVChkJx/arcgis/rest/services/USA_Counties_Generalized_Boundaries/FeatureServer/0";

    // ── Field names ──────────────────────────────────────────────────────────
    private static final String STATES_NAME_FIELD   = "STATE_NAME";
    private static final String COUNTIES_NAME_FIELD = "NAME";
    private static final String COUNTIES_STATE_FIELD = "STATE_NAME";

    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void start(Stage stage) {
        String apiKey = System.getenv("ARCGIS_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Missing ARCGIS_API_KEY environment variable. Set it in your shell or IDE run configuration.");
        }
        ArcGISRuntimeEnvironment.setApiKey(apiKey);

        // Root layout
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #0F172A;"); // dark navy shell

        // Map + overlays
        mapView = new MapView();
        originOverlay = new GraphicsOverlay();
        analysisOverlay = new GraphicsOverlay();
        mapView.getGraphicsOverlays().add(analysisOverlay); // buffer below origin
        mapView.getGraphicsOverlays().add(originOverlay);
        root.setCenter(mapView);

        // Sidebar
        VBox sidebar = buildSidebar();
        root.setLeft(sidebar);

        setupMapAndLayers();
        wireSearchUI();
        wireMapClickForOrigin();
        wireAnalysisUI();

        Scene scene = new Scene(root, 1200, 760);
        stage.setTitle("GeoSprint · Search · Zoom · Analyze");
        stage.setScene(scene);
        stage.show();
    }

    // ── Sidebar ───────────────────────────────────────────────────────────────

    private VBox buildSidebar() {
        VBox sidebar = new VBox(0);
        sidebar.setPrefWidth(300);
        sidebar.setStyle(
                "-fx-background-color: #1E293B;" +
                "-fx-border-color: #334155;" +
                "-fx-border-width: 0 1 0 0;");

        // Header
        Label appTitle = new Label("GeoSprint");
        appTitle.setStyle(
                "-fx-font-family: 'Georgia';" +
                "-fx-font-size: 20px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #F8FAFC;" +
                "-fx-letter-spacing: 0.5px;");
        Label appSub = new Label("Spatial Analysis Toolkit");
        appSub.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B;");
        VBox header = new VBox(2, appTitle, appSub);
        header.setPadding(new Insets(20, 16, 16, 16));
        header.setStyle("-fx-border-color: transparent transparent #334155 transparent; -fx-border-width: 1;");

        // Sections
        VBox searchSection  = buildSection("🔍  Search & Zoom",  buildSearchContent(), "#2563EB");
        VBox originSection  = buildSection("📍  Origin Point",   buildOriginContent(),  "#F59E0B");
        VBox analysisSection = buildSection("⚙️  Analysis",      buildAnalysisContent(),"#0D9488");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Label footerLabel = new Label("Click map to drop origin");
        footerLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #475569;");
        VBox footer = new VBox(footerLabel);
        footer.setPadding(new Insets(12, 16, 14, 16));
        footer.setStyle("-fx-border-color: #334155 transparent transparent transparent; -fx-border-width: 1;");

        sidebar.getChildren().addAll(header, searchSection, originSection, analysisSection, spacer, footer);
        return sidebar;
    }

    /** Wraps content in a collapsible-style titled card. */
    private VBox buildSection(String title, VBox content, String accentHex) {
        Label titleLabel = new Label(title);
        titleLabel.setStyle(
                "-fx-font-size: 11px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #94A3B8;" +
                "-fx-letter-spacing: 0.8px;");

        VBox card = new VBox(10, titleLabel, content);
        card.setPadding(new Insets(14, 16, 16, 16));
        card.setStyle(
                "-fx-border-color: transparent transparent #334155 transparent;" +
                "-fx-border-width: 1;");
        return card;
    }

    private VBox buildSearchContent() {
        searchTypeCombo = new ComboBox<>();
        searchTypeCombo.getItems().addAll("State", "County");
        searchTypeCombo.setValue("State");
        styleCombo(searchTypeCombo);

        nameField = new TextField();
        nameField.setPromptText("e.g. Florida  /  Leon");
        styleTextField(nameField);

        countyStateField = new TextField();
        countyStateField.setPromptText("State name (County mode only)");
        countyStateField.setDisable(true);
        styleTextField(countyStateField);

        Button zoomBtn = new Button("Zoom to Location");
        stylePrimaryButton(zoomBtn, "#2563EB");
        zoomBtn.setMaxWidth(Double.MAX_VALUE);
        zoomBtn.setOnAction(e -> onZoomClicked());

        return new VBox(8, searchTypeCombo, nameField, countyStateField, zoomBtn);
    }

    private VBox buildOriginContent() {
        originLabel = new Label("No origin set");
        originLabel.setStyle(
                "-fx-font-family: 'Courier New';" +
                "-fx-font-size: 12px;" +
                "-fx-text-fill: #CBD5E1;" +
                "-fx-padding: 8 10 8 10;" +
                "-fx-background-color: #0F172A;" +
                "-fx-background-radius: 6;");
        originLabel.setMaxWidth(Double.MAX_VALUE);

        Button clearBtn = new Button("Clear Origin & Analysis");
        styleSecondaryButton(clearBtn);
        clearBtn.setMaxWidth(Double.MAX_VALUE);
        clearBtn.setOnAction(e -> clearOriginAndAnalysis());

        return new VBox(8, originLabel, clearBtn);
    }

    private VBox buildAnalysisContent() {
        ToggleGroup modeGroup = new ToggleGroup();
        bufferModeRadio  = new RadioButton("Buffer");
        routingModeRadio = new RadioButton("Routing  (coming soon)");
        bufferModeRadio.setToggleGroup(modeGroup);
        routingModeRadio.setToggleGroup(modeGroup);
        bufferModeRadio.setSelected(true);
        styleRadio(bufferModeRadio);
        styleRadio(routingModeRadio);
        routingModeRadio.setDisable(true);

        HBox modeRow = new HBox(16, bufferModeRadio, routingModeRadio);
        modeRow.setStyle(
                "-fx-background-color: #0F172A;" +
                "-fx-background-radius: 6;" +
                "-fx-padding: 8 10 8 10;");

        Label distLabel = new Label("Distance (meters)");
        distLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #94A3B8;");

        bufferDistanceField = new TextField("1000");
        styleTextField(bufferDistanceField);

        Button runBtn = new Button("Run Analysis");
        stylePrimaryButton(runBtn, "#0D9488");
        runBtn.setMaxWidth(Double.MAX_VALUE);
        runBtn.setOnAction(e -> onRunAnalysis());

        return new VBox(8, modeRow, distLabel, bufferDistanceField, runBtn);
    }

    // ── Style helpers ─────────────────────────────────────────────────────────

    private void styleTextField(TextField tf) {
        tf.setStyle(
                "-fx-background-color: #0F172A;" +
                "-fx-text-fill: #E2E8F0;" +
                "-fx-prompt-text-fill: #475569;" +
                "-fx-border-color: #334155;" +
                "-fx-border-radius: 6;" +
                "-fx-background-radius: 6;" +
                "-fx-padding: 7 10 7 10;" +
                "-fx-font-size: 12px;");
        tf.focusedProperty().addListener((obs, wasFocused, isFocused) ->
            tf.setStyle(tf.getStyle().replace(
                    isFocused ? "-fx-border-color: #334155;" : "-fx-border-color: #2563EB;",
                    isFocused ? "-fx-border-color: #2563EB;" : "-fx-border-color: #334155;")));
    }

    private void styleCombo(ComboBox<String> cb) {
        cb.setMaxWidth(Double.MAX_VALUE);
        cb.setStyle(
                "-fx-background-color: #0F172A;" +
                "-fx-border-color: #334155;" +
                "-fx-border-radius: 6;" +
                "-fx-background-radius: 6;" +
                "-fx-text-fill: #E2E8F0;");
    }

    private void stylePrimaryButton(Button btn, String hex) {
        String base = String.format(
                "-fx-background-color: %s;" +
                "-fx-text-fill: white;" +
                "-fx-font-size: 12px;" +
                "-fx-font-weight: bold;" +
                "-fx-background-radius: 6;" +
                "-fx-cursor: hand;" +
                "-fx-padding: 8 14 8 14;", hex);
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> btn.setStyle(base + "-fx-opacity: 0.85;"));
        btn.setOnMouseExited(e  -> btn.setStyle(base));
    }

    private void styleSecondaryButton(Button btn) {
        String base =
                "-fx-background-color: transparent;" +
                "-fx-border-color: #475569;" +
                "-fx-border-radius: 6;" +
                "-fx-text-fill: #94A3B8;" +
                "-fx-font-size: 12px;" +
                "-fx-cursor: hand;" +
                "-fx-padding: 7 14 7 14;";
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> btn.setStyle(base + "-fx-border-color: #94A3B8; -fx-text-fill: #CBD5E1;"));
        btn.setOnMouseExited(e  -> btn.setStyle(base));
    }

    private void styleRadio(RadioButton rb) {
        rb.setStyle("-fx-text-fill: #CBD5E1; -fx-font-size: 12px;");
    }

    // ── Map & layers ──────────────────────────────────────────────────────────

    private void setupMapAndLayers() {
        ArcGISMap map = new ArcGISMap(BasemapStyle.ARCGIS_DARK_GRAY); // dark basemap matches sidebar
        mapView.setMap(map);
        mapView.setViewpoint(new Viewpoint(39.5, -98.35, 2.5e7));

        statesTable = new ServiceFeatureTable(STATES_URL);
        FeatureLayer statesLayer = new FeatureLayer(statesTable);
        statesLayer.setOpacity(0.55f);
        map.getOperationalLayers().add(statesLayer);

        if (COUNTIES_URL != null && COUNTIES_URL.startsWith("http")) {
            countiesTable = new ServiceFeatureTable(COUNTIES_URL);
            FeatureLayer countiesLayer = new FeatureLayer(countiesTable);
            countiesLayer.setOpacity(0.45f);
            map.getOperationalLayers().add(countiesLayer);
        } else {
            countiesTable = null;
        }
    }

    // ── Search wiring ─────────────────────────────────────────────────────────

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

        if (countiesTable == null) {
            showAlert("Counties not configured",
                    "COUNTIES_URL is not set. Add a counties FeatureServer/0 URL.");
            return;
        }

        String state = safeTrim(countyStateField.getText());
        if (state.isEmpty()) {
            showAlert("Need state", "Enter a state name to disambiguate the county (e.g., Florida).");
            return;
        }
        zoomToCounty(name, state);
    }

    private void zoomToState(String stateName) {
        QueryParameters qp = new QueryParameters();
        qp.setWhereClause("UPPER(" + STATES_NAME_FIELD + ") = UPPER('" + escapeSql(stateName) + "')");
        qp.setReturnGeometry(true);

        ListenableFuture<FeatureQueryResult> future = statesTable.queryFeaturesAsync(qp);
        future.addDoneListener(() -> {
            try {
                Feature feature = firstFeatureOrNull(future.get());
                if (feature == null) { showAlert("No results", "No state matched: " + stateName); return; }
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
                Feature feature = firstFeatureOrNull(future.get());
                if (feature == null) { showAlert("No results", "No county matched: " + countyName + ", " + stateName); return; }
                zoomToGeometry(feature.getGeometry(), 1.15);
            } catch (InterruptedException | ExecutionException e) {
                showAlert("County query error", e.getMessage());
            }
        });
    }

    private void zoomToGeometry(Geometry geom, double paddingFactor) {
        if (geom == null) return;
        Envelope extent = geom.getExtent();
        if (extent == null) return;
        mapView.setViewpointGeometryAsync(expandEnvelope(extent, paddingFactor), 50);
    }

    private Envelope expandEnvelope(Envelope env, double factor) {
        double cx = (env.getXMin() + env.getXMax()) / 2.0;
        double cy = (env.getYMin() + env.getYMax()) / 2.0;
        double w  = (env.getXMax() - env.getXMin()) * factor;
        double h  = (env.getYMax() - env.getYMin()) * factor;
        return new Envelope(cx - w / 2.0, cy - h / 2.0, cx + w / 2.0, cy + h / 2.0, env.getSpatialReference());
    }

    // ── Origin wiring ─────────────────────────────────────────────────────────

    private void wireMapClickForOrigin() {
        mapView.setOnMouseClicked(e -> {
            if (e.getButton() != MouseButton.PRIMARY) return;

            Point2D screen = new Point2D(e.getX(), e.getY());
            Point mapPoint = mapView.screenToLocation(screen);
            if (mapPoint == null) return;

            originPoint = (Point) GeometryEngine.project(mapPoint, SpatialReferences.getWgs84());

            // Amber star-style marker: outer halo + inner dot
            originOverlay.getGraphics().clear();
            Graphic halo = new Graphic(mapPoint,
                    new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.CIRCLE, 0x40F59E0B, 26));
            originGraphic = new Graphic(mapPoint,
                    new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.CIRCLE, ORIGIN_COLOR, 12));
            originOverlay.getGraphics().addAll(halo, originGraphic);

            updateOriginPanel();

            if (bufferModeRadio.isSelected() && bufferGraphic != null) {
                runBuffer();
            }
        });
    }

    private void updateOriginPanel() {
        if (originPoint == null) {
            originLabel.setText("No origin set");
            return;
        }
        originLabel.setText(String.format("Lat  %.6f\nLon  %.6f",
                originPoint.getY(), originPoint.getX()));
    }

    private void clearOriginAndAnalysis() {
        originPoint   = null;
        originGraphic = null;
        bufferGraphic = null;
        originOverlay.getGraphics().clear();
        analysisOverlay.getGraphics().clear();
        updateOriginPanel();
    }

    // ── Analysis wiring ───────────────────────────────────────────────────────

    private void wireAnalysisUI() {
        routingModeRadio.selectedProperty().addListener((obs, oldVal, newVal) -> {
            // placeholder for routing mode setup
        });
    }

    private void onRunAnalysis() {
        if (originPoint == null) {
            showAlert("No origin", "Click the map to drop an origin point first.");
            return;
        }
        if (routingModeRadio.isSelected()) {
            showAlert("Routing (stub)", "Routing is coming next sprint. Use Buffer mode for now.");
            return;
        }
        runBuffer();
    }

    private void runBuffer() {
        double meters;
        try {
            meters = Double.parseDouble(safeTrim(bufferDistanceField.getText()));
            if (meters <= 0) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            showAlert("Bad distance", "Enter a positive number for the buffer distance (meters).");
            return;
        }

        Point originWebMerc = (Point) GeometryEngine.project(
                GeometryEngine.project(originPoint, SpatialReferences.getWgs84()),
                SpatialReferences.getWebMercator());

        Geometry buffer = GeometryEngine.buffer(originWebMerc, meters);

        // Teal fill with solid teal outline — clearly distinct from the amber origin marker
        SimpleLineSymbol outline   = new SimpleLineSymbol(SimpleLineSymbol.Style.SOLID, BUFFER_STROKE, 2);
        SimpleFillSymbol fill      = new SimpleFillSymbol(SimpleFillSymbol.Style.SOLID, BUFFER_FILL, outline);

        analysisOverlay.getGraphics().clear();
        bufferGraphic = new Graphic(buffer, fill);
        analysisOverlay.getGraphics().add(bufferGraphic);
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    private Feature firstFeatureOrNull(FeatureQueryResult result) {
        if (result == null) return null;
        Iterator<Feature> it = result.iterator();
        return it.hasNext() ? it.next() : null;
    }

    private String safeTrim(String s) { return s == null ? "" : s.trim(); }

    private String escapeSql(String s) { return s.replace("'", "''"); }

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