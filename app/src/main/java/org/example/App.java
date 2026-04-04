package org.example;

import java.util.Iterator;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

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
import com.esri.arcgisruntime.geometry.SpatialReference;
import com.esri.arcgisruntime.geometry.SpatialReferences;
import com.esri.arcgisruntime.layers.ArcGISMapImageLayer;
import com.esri.arcgisruntime.layers.ArcGISMapImageSublayer;
import com.esri.arcgisruntime.layers.FeatureLayer;
import com.esri.arcgisruntime.loadable.LoadStatus;
import com.esri.arcgisruntime.mapping.ArcGISMap;
import com.esri.arcgisruntime.mapping.BasemapStyle;
import com.esri.arcgisruntime.mapping.Viewpoint;
import com.esri.arcgisruntime.mapping.view.Graphic;
import com.esri.arcgisruntime.mapping.view.GraphicsOverlay;
import com.esri.arcgisruntime.mapping.view.MapView;
import com.esri.arcgisruntime.symbology.SimpleFillSymbol;
import com.esri.arcgisruntime.symbology.SimpleLineSymbol;
import com.esri.arcgisruntime.symbology.SimpleMarkerSymbol;
import com.esri.arcgisruntime.symbology.SimpleRenderer;

import javafx.animation.FadeTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

public class App extends Application {

    private MapView mapView;
    private GraphicsOverlay originOverlay;
    private GraphicsOverlay analysisOverlay;

    private Geometry leonBoundaryWgs84;
    private Geometry leonBoundaryMapSr;

    private ServiceFeatureTable boundaryTable;
    private ServiceFeatureTable librariesTable;
    private ServiceFeatureTable medicalTable;

    private ArcGISMapImageLayer bikePathsImageLayer;
    private ServiceFeatureTable parksTable;
    private final java.util.List<ServiceFeatureTable> bikePathTables = new java.util.ArrayList<>();

    private Point originPointWgs84;
    private Graphic bufferGraphic;
    private boolean resultsEverShown = false;

    private TextField bufferDistanceField;
    private Button walkModeButton;
    private Button routingStubButton;
    private Button analyzeBtn;

    private VBox legendOverlay;
    private VBox kpiOverlay;
    private VBox detailOverlay;
    private VBox emptyStateOverlay;
    private HBox statusChipsOverlay;

    private Label scoreValueLabel;
    private Label scoreSubtitleLabel;
    private Label scoreVerdictLabel;

    private Label librariesStatusLabel;
    private Label parksStatusLabel;
    private Label medicalStatusLabel;
    private Label bikeStatusLabel;
    private Label radiusDetailLabel;
    private Label originDetailLabel;
    private Label studyAreaDetailLabel;

    private Label studyAreaChipLabel;
    private Label originChipLabel;
    private Label radiusChipLabel;

    private static final int BUFFER_FILL = 0x3014B8A0;
    private static final int BUFFER_STROKE = 0xFF0D9488;
    private static final int ORIGIN_COLOR = 0xFFF59E0B;
    private static final int LIBRARY_COLOR = 0xFF38BDF8;
    private static final int MEDICAL_COLOR = 0xFFEF4444;
    private static final int BOUNDARY_OUTLINE = 0xFF94A3B8;

    private static final String BOUNDARY_URL =
            "https://services.arcgis.com/ptvDyBs1KkcwzQNJ/arcgis/rest/services/Leon_County_Boundary/FeatureServer/1";
    private static final String LIBRARIES_URL =
            "https://services.arcgis.com/ptvDyBs1KkcwzQNJ/arcgis/rest/services/library2/FeatureServer/0";
    private static final String MEDICAL_URL =
            "https://services6.arcgis.com/Do88DoK2xjTUCXd1/arcgis/rest/services/OSM_NA_Medical/FeatureServer/0";
    private static final String PARKS_URL =
        "https://intervector.leoncountyfl.gov/intervector/rest/services/MapServices/TLC_OverlayParks_D_WM/MapServer/1";
    private static final String BIKE_MAPSERVER_URL =
            "https://intervector.leoncountyfl.gov/intervector/rest/services/MapServices/TLC_OverlayBikeTallahasseeRoutes_D_WM/MapServer";

    private static final String STUDY_AREA_LABEL = "Leon County, Florida";
    private static final int TOTAL_ESSENTIAL_CATEGORIES = 4;

    @Override
    public void start(Stage stage) {
        String apiKey = System.getenv("ARCGIS_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Missing ARCGIS_API_KEY environment variable. Set it in your shell or IDE run configuration.");
        }
        ArcGISRuntimeEnvironment.setApiKey(apiKey);

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #020617;");

        mapView = new MapView();
        originOverlay = new GraphicsOverlay();
        analysisOverlay = new GraphicsOverlay();
        mapView.getGraphicsOverlays().add(analysisOverlay);
        mapView.getGraphicsOverlays().add(originOverlay);

        root.setTop(buildTopToolbar());
        root.setCenter(buildMapStack());

        setupMapAndLayers();
        wireMapClickForOrigin();

        Scene scene = new Scene(root, 1400, 860);
        stage.setTitle("Leon County Accessibility Analyzer");
        stage.setScene(scene);
        stage.show();

        refreshDashboardState();
    }

    private HBox buildTopToolbar() {
        Label appTitle = new Label("Is Tallahassee a 15-Minute City?");
        appTitle.setStyle(
                "-fx-font-family: 'Georgia';" +
                "-fx-font-size: 22px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #F8FAFC;");

        Label appSub = new Label("Leon County 15-Minute City Accessibility Simulator");
        appSub.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B;");

        VBox branding = new VBox(2, appTitle, appSub);
        branding.setMinWidth(250);

        Label fixedAreaLabel = new Label(STUDY_AREA_LABEL);
        fixedAreaLabel.setStyle(
                "-fx-font-size: 13px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #E2E8F0;" +
                "-fx-background-color: #0B1220;" +
                "-fx-border-color: #1E293B;" +
                "-fx-border-radius: 10;" +
                "-fx-background-radius: 10;" +
                "-fx-padding: 10 12 10 12;");

        Button zoomBtn = new Button("Zoom to County");
        styleToolbarPrimaryButton(zoomBtn, "#2563EB");
        zoomBtn.setOnAction(e -> zoomToLeonCounty());

        HBox areaBox = new HBox(8, fixedAreaLabel, zoomBtn);
        areaBox.setAlignment(Pos.CENTER_LEFT);

        walkModeButton = new Button("Walk");
        routingStubButton = new Button("Routing");

        styleSegmentButton(walkModeButton, true);
        styleSegmentButton(routingStubButton, false);

        walkModeButton.setOnAction(e -> {
            styleSegmentButton(walkModeButton, true);
            styleSegmentButton(routingStubButton, false);
        });


        routingStubButton.setDisable(true);

        HBox modeControl = new HBox(0, walkModeButton, routingStubButton);
        modeControl.setStyle(
                "-fx-background-color: #0F172A;" +
                "-fx-background-radius: 10;" +
                "-fx-border-color: #1E293B;" +
                "-fx-border-radius: 10;");

        bufferDistanceField = new TextField("1200");
        styleToolbarTextField(bufferDistanceField);
        bufferDistanceField.setPrefWidth(120);

        Label metersLabel = new Label("meters");
        metersLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #94A3B8;");

        HBox radiusBox = new HBox(8, bufferDistanceField, metersLabel);
        radiusBox.setAlignment(Pos.CENTER_LEFT);

        analyzeBtn = new Button("Run Analysis");
        styleToolbarPrimaryButton(analyzeBtn, "#0D9488");
        analyzeBtn.setOnAction(e -> onRunAnalysis());
        analyzeBtn.setDisable(true);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        VBox areaGroup = buildToolbarGroup("Study Area", areaBox);
        VBox modeGroup = buildToolbarGroup("Travel Mode", modeControl);
        VBox radiusGroup = buildToolbarGroup("Threshold", radiusBox);

        HBox toolbar = new HBox(18, branding, areaGroup, modeGroup, radiusGroup, spacer, analyzeBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(14, 18, 14, 18));
        toolbar.setStyle(
                "-fx-background-color: rgba(15, 23, 42, 0.98);" +
                "-fx-border-color: transparent transparent #1E293B transparent;" +
                "-fx-border-width: 1;");

        return toolbar;
    }

    private VBox buildToolbarGroup(String title, HBox content) {
        Label titleLabel = new Label(title);
        titleLabel.setStyle(
                "-fx-font-size: 10px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #64748B;");
        VBox box = new VBox(6, titleLabel, content);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private StackPane buildMapStack() {
        legendOverlay = buildLegendOverlay();
        kpiOverlay = buildKpiOverlay();
        detailOverlay = buildDetailOverlay();
        emptyStateOverlay = buildEmptyStateOverlay();
        statusChipsOverlay = buildStatusChipsOverlay();

        configureOverlay(legendOverlay);
        configureOverlay(kpiOverlay);
        configureOverlay(detailOverlay);
        configureOverlay(emptyStateOverlay);
        configureOverlay(statusChipsOverlay);

        StackPane.setAlignment(legendOverlay, Pos.BOTTOM_LEFT);
        StackPane.setMargin(legendOverlay, new Insets(0, 0, 18, 18));
        StackPane.setAlignment(kpiOverlay, Pos.TOP_RIGHT);
        StackPane.setMargin(kpiOverlay, new Insets(18, 18, 0, 0));
        StackPane.setAlignment(detailOverlay, Pos.TOP_RIGHT);
        StackPane.setMargin(detailOverlay, new Insets(188, 18, 0, 0));
        StackPane.setAlignment(statusChipsOverlay, Pos.TOP_LEFT);
        StackPane.setMargin(statusChipsOverlay, new Insets(18, 0, 0, 18));
        StackPane.setAlignment(emptyStateOverlay, Pos.CENTER);

        StackPane mapStack = new StackPane(mapView, statusChipsOverlay, kpiOverlay, detailOverlay, legendOverlay,
                emptyStateOverlay);
        mapStack.setStyle("-fx-background-color: #020617;");
        return mapStack;
    }

    private VBox buildKpiOverlay() {
        Label scoreTitleLabel = new Label("Accessibility Score");
        scoreTitleLabel.setStyle(
                "-fx-font-size: 12px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #94A3B8;");

        scoreValueLabel = new Label("—");
        scoreValueLabel.setStyle(
                "-fx-font-size: 56px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #F8FAFC;");

        scoreSubtitleLabel = new Label("Run analysis to score this location");
        scoreSubtitleLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #CBD5E1;");
        scoreSubtitleLabel.setWrapText(true);

        scoreVerdictLabel = new Label("Loading Leon County layers");
        scoreVerdictLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #64748B;");
        scoreVerdictLabel.setWrapText(true);

        VBox box = new VBox(8, scoreTitleLabel, scoreValueLabel, scoreSubtitleLabel, scoreVerdictLabel);
        box.setPrefWidth(280);
        box.setPadding(new Insets(18));
        box.setStyle(cardStyle());
        return box;
    }

    private VBox buildDetailOverlay() {
        Label title = new Label("Analysis Details");
        title.setStyle(
                "-fx-font-size: 12px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #94A3B8;");

        librariesStatusLabel = buildDetailRowLabel("Libraries", "Waiting");
        parksStatusLabel = buildDetailRowLabel("Parks", "Waiting");
        medicalStatusLabel = buildDetailRowLabel("Medical", "Waiting");
        bikeStatusLabel = buildDetailRowLabel("Bike Paths", "Waiting");
        radiusDetailLabel = buildDetailRowLabel("Radius", "1200 m");
        originDetailLabel = buildDetailRowLabel("Origin", "No point set");
        studyAreaDetailLabel = buildDetailRowLabel("Study Area", STUDY_AREA_LABEL);

        VBox box = new VBox(10, title, librariesStatusLabel, parksStatusLabel, medicalStatusLabel,
                bikeStatusLabel, radiusDetailLabel, originDetailLabel, studyAreaDetailLabel);
        box.setPrefWidth(300);
        box.setPadding(new Insets(18));
        box.setStyle(cardStyle());
        return box;
    }

    private VBox buildLegendOverlay() {
        Label title = new Label("Map Key");
        title.setStyle(
                "-fx-font-size: 11px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #94A3B8;");

        VBox legendRows = new VBox(6,
                legendRow("▱", "Leon County boundary"),
                legendRow("■", "Parks"),
                legendRow("▲", "Libraries"),
                legendRow("+", "Medical"),
                legendRow("━", "Bike paths"));

        VBox box = new VBox(8, title, legendRows);
        box.setPadding(new Insets(12));
        box.setPrefWidth(190);
        box.setStyle(
                "-fx-background-color: rgba(15, 23, 42, 0.88);" +
                "-fx-background-radius: 12;" +
                "-fx-border-color: rgba(51, 65, 85, 0.7);" +
                "-fx-border-radius: 12;" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.30), 18, 0.20, 0, 6);");
        return box;
    }

    private VBox buildEmptyStateOverlay() {
        Label title = new Label("Set an Origin Point");
        title.setStyle(
                "-fx-font-size: 22px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #F8FAFC;");

        Label subtitle = new Label("Click inside Leon County to place the origin, then run the accessibility analysis.");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(420);
        subtitle.setStyle(
                "-fx-font-size: 13px;" +
                "-fx-text-fill: #CBD5E1;" +
                "-fx-alignment: center;");

        VBox box = new VBox(10, title, subtitle);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(20, 24, 20, 24));
        box.setStyle(
                "-fx-background-color: rgba(15, 23, 42, 0.80);" +
                "-fx-background-radius: 16;" +
                "-fx-border-color: rgba(51, 65, 85, 0.6);" +
                "-fx-border-radius: 16;" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.35), 24, 0.25, 0, 8);");
        return box;
    }

    private HBox buildStatusChipsOverlay() {
        studyAreaChipLabel = buildChip("Study Area: " + STUDY_AREA_LABEL);
        originChipLabel = buildChip("Origin: Not set");
        radiusChipLabel = buildChip("Radius: 1200 m");
        HBox chips = new HBox(10, studyAreaChipLabel, originChipLabel, radiusChipLabel);
        chips.setAlignment(Pos.CENTER_LEFT);
        return chips;
    }

    private void setupMapAndLayers() {
        ArcGISMap map = new ArcGISMap(BasemapStyle.ARCGIS_DARK_GRAY);
        mapView.setMap(map);
        mapView.setViewpoint(new Viewpoint(30.4383, -84.2807, 180000));

        boundaryTable = new ServiceFeatureTable(BOUNDARY_URL);
        FeatureLayer boundaryLayer = new FeatureLayer(boundaryTable);
        SimpleLineSymbol boundaryOutline = new SimpleLineSymbol(SimpleLineSymbol.Style.SOLID, BOUNDARY_OUTLINE, 2.0f);
        SimpleFillSymbol boundaryFill = new SimpleFillSymbol(SimpleFillSymbol.Style.NULL, 0x00000000, boundaryOutline);
        boundaryLayer.setRenderer(new SimpleRenderer(boundaryFill));
        map.getOperationalLayers().add(boundaryLayer);

        librariesTable = new ServiceFeatureTable(LIBRARIES_URL);
        FeatureLayer librariesLayer = new FeatureLayer(librariesTable);
        librariesLayer.setRenderer(new SimpleRenderer(
                new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.TRIANGLE, LIBRARY_COLOR, 10)));
        map.getOperationalLayers().add(librariesLayer);

        medicalTable = new ServiceFeatureTable(MEDICAL_URL);
        FeatureLayer medicalLayer = new FeatureLayer(medicalTable);
        medicalLayer.setRenderer(new SimpleRenderer(
                new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.CROSS, MEDICAL_COLOR, 12)));
        map.getOperationalLayers().add(medicalLayer);

    parksTable = new ServiceFeatureTable(PARKS_URL);
    FeatureLayer parksLayer = new FeatureLayer(parksTable);

    SimpleLineSymbol parksOutline =
            new SimpleLineSymbol(SimpleLineSymbol.Style.SOLID, 0xFF22C55E, 2.0f);
    SimpleFillSymbol parksFill =
            new SimpleFillSymbol(SimpleFillSymbol.Style.SOLID, 0x2200FF88, parksOutline);

    parksLayer.setRenderer(new SimpleRenderer(parksFill));
    parksLayer.setMinScale(0);
    parksLayer.setMinScale(0);
    map.getOperationalLayers().add(parksLayer);

    parksTable.addDoneLoadingListener(this::refreshReadinessState);

bikePathsImageLayer = new ArcGISMapImageLayer(BIKE_MAPSERVER_URL);
map.getOperationalLayers().add(bikePathsImageLayer);

bikePathsImageLayer.addDoneLoadingListener(() -> {
    if (bikePathsImageLayer.getLoadStatus() != LoadStatus.LOADED) {
        refreshReadinessState();
        return;
    }

    bikePathTables.clear();

    int bikeColor = 0xFFF472B6; 

    for (int i = 0; i < bikePathsImageLayer.getSublayers().size(); i++) {
        ArcGISMapImageSublayer sublayer =
                (ArcGISMapImageSublayer) bikePathsImageLayer.getSublayers().get(i);

        sublayer.loadAsync();

        final int idx = i;

        sublayer.addDoneLoadingListener(() -> {
            if (sublayer.getLoadStatus() == LoadStatus.LOADED) {

                ServiceFeatureTable table = sublayer.getTable();
                if (table != null) {
                    bikePathTables.add(table);
                }

                SimpleLineSymbol line = new SimpleLineSymbol(
                        SimpleLineSymbol.Style.SOLID,
                        bikeColor,
                        2.0f
                );

                sublayer.setRenderer(new SimpleRenderer(line));
                sublayer.setVisible(true);
            }

            refreshReadinessState();
        });
    }
});

        boundaryTable.addDoneLoadingListener(() -> {
            if (boundaryTable.getLoadStatus() == LoadStatus.LOADED) {
                loadLeonCountyBoundaryGeometry();
            } else {
                Platform.runLater(() -> showAlert("Boundary load error", safeError(boundaryTable.getLoadError())));
            }
            refreshReadinessState();
        });

        librariesTable.addDoneLoadingListener(this::refreshReadinessState);
        medicalTable.addDoneLoadingListener(this::refreshReadinessState);
    }

    private void refreshReadinessState() {
        boolean baseReady = boundaryTable != null && boundaryTable.getLoadStatus() == LoadStatus.LOADED
                && librariesTable != null && librariesTable.getLoadStatus() == LoadStatus.LOADED
                && medicalTable != null && medicalTable.getLoadStatus() == LoadStatus.LOADED
                && leonBoundaryWgs84 != null;

        boolean queryReady = baseReady && parksTable != null && !bikePathTables.isEmpty();

        Platform.runLater(() -> {
            analyzeBtn.setDisable(!queryReady || originPointWgs84 == null);

            if (!baseReady) {
                scoreVerdictLabel.setText("Loading Leon County boundary and core feature services");
            } else if (!queryReady) {
                scoreVerdictLabel.setText("Boundary loaded. Waiting for parks and bike-path sublayers.");
            } else if (originPointWgs84 == null) {
                scoreVerdictLabel.setText("Layers loaded. Click inside Leon County to place the origin.");
            }
        });
    }

    private void loadLeonCountyBoundaryGeometry() {
        QueryParameters qp = new QueryParameters();
        qp.setWhereClause("1=1");
        qp.setReturnGeometry(true);
        ListenableFuture<FeatureQueryResult> future = boundaryTable.queryFeaturesAsync(qp);
        future.addDoneListener(() -> {
            try {
                Feature feature = firstFeatureOrNull(future.get());
                if (feature == null || feature.getGeometry() == null) {
                    Platform.runLater(() -> showAlert("Boundary error", "Leon County boundary geometry was not found."));
                    return;
                }
                leonBoundaryWgs84 = normalizeToWgs84(feature.getGeometry());
                leonBoundaryMapSr = normalizeToMapSpatialReference(feature.getGeometry());
                Platform.runLater(() -> {
                    zoomToLeonCounty();
                    refreshDashboardState();
                    refreshReadinessState();
                });
            } catch (InterruptedException | ExecutionException e) {
                Platform.runLater(() -> showAlert("Boundary query error", e.getMessage()));
            }
        });
    }

    private void zoomToLeonCounty() {
        if (leonBoundaryMapSr != null) {
            zoomToGeometry(leonBoundaryMapSr, 1.08);
        }
    }

private void wireMapClickForOrigin() {
    final double DRAG_THRESHOLD_PX = 8.0;

    final Point2D[] pressPoint = new Point2D[1];
    final boolean[] dragging = {false};

    mapView.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
        if (e.getButton() != MouseButton.PRIMARY) {
            return;
        }

        pressPoint[0] = new Point2D(e.getX(), e.getY());
        dragging[0] = false;
    });

    mapView.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_DRAGGED, e -> {
        if (pressPoint[0] == null || e.getButton() != MouseButton.PRIMARY) {
            return;
        }

        double dx = e.getX() - pressPoint[0].getX();
        double dy = e.getY() - pressPoint[0].getY();
        double distance = Math.hypot(dx, dy);

        if (distance > DRAG_THRESHOLD_PX) {
            dragging[0] = true;
        }
    });

    mapView.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_RELEASED, e -> {
        if (e.getButton() != MouseButton.PRIMARY || pressPoint[0] == null) {
            pressPoint[0] = null;
            dragging[0] = false;
            return;
        }

        Point2D releasePoint = new Point2D(e.getX(), e.getY());
        double dx = releasePoint.getX() - pressPoint[0].getX();
        double dy = releasePoint.getY() - pressPoint[0].getY();
        double distance = Math.hypot(dx, dy);

        boolean isClick = !dragging[0] && distance <= DRAG_THRESHOLD_PX;

        pressPoint[0] = null;
        dragging[0] = false;

        if (!isClick) {
            return;
        }

        Point mapPoint = mapView.screenToLocation(releasePoint);
        if (mapPoint == null || leonBoundaryWgs84 == null) {
            return;
        }

        Point clickedWgs84 = (Point) GeometryEngine.project(mapPoint, SpatialReferences.getWgs84());
        if (!GeometryEngine.contains(leonBoundaryWgs84, clickedWgs84)) {
            showAlert("Outside study area", "Choose an origin point inside Leon County.");
            return;
        }

        originPointWgs84 = clickedWgs84;
        originOverlay.getGraphics().clear();
        originOverlay.getGraphics().add(new Graphic(
                mapPoint,
                new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.CIRCLE, 0x40F59E0B, 28)
        ));
        originOverlay.getGraphics().add(new Graphic(
                mapPoint,
                new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.CIRCLE, ORIGIN_COLOR, 12)
        ));

        refreshDashboardState();
        refreshReadinessState();

        if (bufferGraphic != null) {
            runBuffer();
        }
    });
}

    private void onRunAnalysis() {
        if (originPointWgs84 == null) {
            showAlert("No origin", "Click inside Leon County to drop an origin point first.");
            return;
        }
        if (!isAnalysisReady()) {
            showAlert("Layers still loading", "Wait for the parks and bike-path layers to finish loading.");
            return;
        }

        double meters;
        try {
            meters = Double.parseDouble(safeTrim(bufferDistanceField.getText()));
            if (meters <= 0) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            showAlert("Bad distance", "Enter a positive number for the buffer distance in meters.");
            return;
        }

        radiusChipLabel.setText("Radius: " + formatMeters(meters));
        radiusDetailLabel.setText(detailRowText("Radius", formatMeters(meters)));
        runBuffer();
    }

    private boolean isAnalysisReady() {
        return leonBoundaryWgs84 != null && librariesTable != null && medicalTable != null
                && parksTable != null && !bikePathTables.isEmpty();
    }

    private void runBuffer() {
        double meters;
        try {
            meters = Double.parseDouble(safeTrim(bufferDistanceField.getText()));
            if (meters <= 0) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            showAlert("Bad distance", "Enter a positive number for the buffer distance in meters.");
            return;
        }

        Point originMapSr = (Point) GeometryEngine.project(originPointWgs84, mapSpatialReference());
        Geometry bufferMapSr = GeometryEngine.buffer(originMapSr, meters);
        Geometry bufferWgs84 = GeometryEngine.project(bufferMapSr, SpatialReferences.getWgs84());

        analysisOverlay.getGraphics().clear();
        bufferGraphic = new Graphic(bufferMapSr,
                new SimpleFillSymbol(SimpleFillSymbol.Style.SOLID, BUFFER_FILL,
                        new SimpleLineSymbol(SimpleLineSymbol.Style.SOLID, BUFFER_STROKE, 2)));
        analysisOverlay.getGraphics().add(bufferGraphic);

        Platform.runLater(() -> {
            scoreValueLabel.setText("…");
            scoreSubtitleLabel.setText("Checking selected categories within " + formatMeters(meters));
            scoreVerdictLabel.setText("Querying libraries, parks, medical facilities, and bike paths");
            setScoreAccent("#94A3B8");
            librariesStatusLabel.setText(detailRowText("Libraries", "Checking"));
            parksStatusLabel.setText(detailRowText("Parks", "Checking"));
            medicalStatusLabel.setText(detailRowText("Medical", "Checking"));
            bikeStatusLabel.setText(detailRowText("Bike Paths", "Checking"));
            revealResultCardsIfNeeded();
        });

        AtomicInteger completed = new AtomicInteger(0);
        boolean[] hasLibraries = {false};
        boolean[] hasParks = {false};
        boolean[] hasMedical = {false};
        boolean[] hasBike = {false};
        int[] libraryCount = {0};
        int[] parksCount = {0};
        int[] medicalCount = {0};
        int[] bikeCount = {0};

        queryCount(librariesTable, bufferWgs84, count -> {
            libraryCount[0] = count;
            hasLibraries[0] = count > 0;
            librariesStatusLabel.setText(detailRowText("Libraries", hasLibraries[0] ? "Available (" + count + ")" : "Not found"));
        }, completed, () -> updateScore(hasLibraries[0], hasParks[0], hasMedical[0], hasBike[0],
                libraryCount[0], parksCount[0], medicalCount[0], bikeCount[0], meters));

        queryCount(parksTable, bufferWgs84, count -> {
            parksCount[0] = count;
            hasParks[0] = count > 0;
            parksStatusLabel.setText(detailRowText("Parks", hasParks[0] ? "Available (" + count + ")" : "Not found"));
        }, completed, () -> updateScore(hasLibraries[0], hasParks[0], hasMedical[0], hasBike[0],
                libraryCount[0], parksCount[0], medicalCount[0], bikeCount[0], meters));

        queryCount(medicalTable, bufferWgs84, count -> {
            medicalCount[0] = count;
            hasMedical[0] = count > 0;
            medicalStatusLabel.setText(detailRowText("Medical", hasMedical[0] ? "Available (" + count + ")" : "Not found"));
        }, completed, () -> updateScore(hasLibraries[0], hasParks[0], hasMedical[0], hasBike[0],
                libraryCount[0], parksCount[0], medicalCount[0], bikeCount[0], meters));

        queryBikePathCount(bufferWgs84, count -> {
            bikeCount[0] = count;
            hasBike[0] = count > 0;
            bikeStatusLabel.setText(detailRowText("Bike Paths", hasBike[0] ? "Connected (" + count + ")" : "No route segment found"));
        }, completed, () -> updateScore(hasLibraries[0], hasParks[0], hasMedical[0], hasBike[0],
                libraryCount[0], parksCount[0], medicalCount[0], bikeCount[0], meters));
    }

    private interface CountHandler { void accept(int count); }

    private void queryCount(ServiceFeatureTable table, Geometry geometryWgs84, CountHandler handler,
                            AtomicInteger completed, Runnable allDone) {
        QueryParameters qp = new QueryParameters();
        qp.setGeometry(geometryWgs84);
        qp.setSpatialRelationship(QueryParameters.SpatialRelationship.INTERSECTS);
        qp.setReturnGeometry(false);
        qp.setWhereClause("1=1");

        ListenableFuture<FeatureQueryResult> future = table.queryFeaturesAsync(qp);
        future.addDoneListener(() -> {
            try {
                int count = countFeatures(future.get());
                Platform.runLater(() -> handler.accept(count));
            } catch (InterruptedException | ExecutionException ex) {
                Platform.runLater(() -> handler.accept(0));
            } finally {
                if (completed.incrementAndGet() == 4) {
                    Platform.runLater(allDone);
                }
            }
        });
    }

    private void queryBikePathCount(Geometry geometryWgs84, CountHandler handler,
                               AtomicInteger completed, Runnable allDone) {

    if (bikePathTables.isEmpty()) {
        Platform.runLater(() -> handler.accept(0));
        if (completed.incrementAndGet() == 4) {
            Platform.runLater(allDone);
        }
        return;
    }

    AtomicInteger remaining = new AtomicInteger(bikePathTables.size());
    AtomicInteger total = new AtomicInteger(0);

    for (ServiceFeatureTable table : bikePathTables) {
        QueryParameters qp = new QueryParameters();
        qp.setGeometry(geometryWgs84);
        qp.setSpatialRelationship(QueryParameters.SpatialRelationship.INTERSECTS);
        qp.setReturnGeometry(false);
        qp.setWhereClause("1=1");

        ListenableFuture<FeatureQueryResult> future = table.queryFeaturesAsync(qp);

        future.addDoneListener(() -> {
            try {
                total.addAndGet(countFeatures(future.get()));
            } catch (Exception ignored) {
            } finally {
                if (remaining.decrementAndGet() == 0) {
                    Platform.runLater(() -> handler.accept(total.get()));
                    if (completed.incrementAndGet() == 4) {
                        Platform.runLater(allDone);
                    }
                }
            }
        });
    }
}

private void updateScore(boolean hasLibraries, boolean hasParks, boolean hasMedical, boolean hasBikeAccess,
                         int librariesCount, int parksCount, int medicalCount, int bikeCount, double meters) {
    int hits = (hasLibraries ? 1 : 0)
            + (hasParks ? 1 : 0)
            + (hasMedical ? 1 : 0)
            + (hasBikeAccess ? 1 : 0);

    int pct = (hits * 100) / TOTAL_ESSENTIAL_CATEGORIES;

    String verdict;
    String color;

    if (pct == 100) {
        verdict = "All essential categories are reachable within the current threshold.";
        color = "#22C55E";
    } else if (pct >= 75) {
        verdict = "Mostly accessible. One essential category is missing within the selected threshold.";
        color = "#F59E0B";
    } else if (pct >= 50) {
        verdict = "Partially accessible. Multiple essential categories are missing within the selected threshold.";
        color = "#F59E0B";
    } else {
        verdict = "This location does not meet the current essential-service threshold.";
        color = "#EF4444";
    }

    scoreValueLabel.setText(String.valueOf(pct));
    scoreSubtitleLabel.setText(hits + " / " + TOTAL_ESSENTIAL_CATEGORIES + " essentials reachable within " + formatMeters(meters));
    scoreVerdictLabel.setText(verdict);
    setScoreAccent(color);

    librariesStatusLabel.setText(detailRowText("Libraries", hasLibraries ? "Available (" + librariesCount + ")" : "Not found"));
    parksStatusLabel.setText(detailRowText("Parks", hasParks ? "Available (" + parksCount + ")" : "Not found"));
    medicalStatusLabel.setText(detailRowText("Medical", hasMedical ? "Available (" + medicalCount + ")" : "Not found"));
    bikeStatusLabel.setText(detailRowText("Bike Paths", hasBikeAccess ? "Connected (" + bikeCount + ")" : "Not found"));
}

    private void refreshDashboardState() {
        studyAreaChipLabel.setText("Study Area: " + STUDY_AREA_LABEL);
        studyAreaDetailLabel.setText(detailRowText("Study Area", STUDY_AREA_LABEL));
        double meters = parseDistanceOrDefault();
        radiusChipLabel.setText("Radius: " + formatMeters(meters));
        radiusDetailLabel.setText(detailRowText("Radius", formatMeters(meters)));

        if (originPointWgs84 == null) {
            originChipLabel.setText("Origin: Not set");
            originDetailLabel.setText(detailRowText("Origin", "No point set"));
            emptyStateOverlay.setVisible(true);
            emptyStateOverlay.setManaged(true);
        } else {
            originChipLabel.setText("Origin: Active");
            originDetailLabel.setText(detailRowText("Origin",
                    String.format("%.5f, %.5f", originPointWgs84.getY(), originPointWgs84.getX())));
            emptyStateOverlay.setVisible(false);
            emptyStateOverlay.setManaged(false);
        }
    }

    private void revealResultCardsIfNeeded() {
        if (resultsEverShown) return;
        resultsEverShown = true;
        animateCardIn(kpiOverlay);
        animateCardIn(detailOverlay);
    }

    private void animateCardIn(VBox node) {
        node.setOpacity(0);
        node.setTranslateY(-10);
        node.setScaleX(0.98);
        node.setScaleY(0.98);
        FadeTransition fade = new FadeTransition(Duration.millis(180), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition translate = new TranslateTransition(Duration.millis(180), node);
        translate.setFromY(-10);
        translate.setToY(0);
        ScaleTransition scale = new ScaleTransition(Duration.millis(180), node);
        scale.setFromX(0.98);
        scale.setFromY(0.98);
        scale.setToX(1.0);
        scale.setToY(1.0);
        fade.play();
        translate.play();
        scale.play();
    }

    private void setScoreAccent(String color) {
        scoreValueLabel.setStyle("-fx-font-size: 56px;-fx-font-weight: bold;-fx-text-fill: " + color + ";");
        scoreVerdictLabel.setStyle("-fx-font-size: 12px;-fx-text-fill: " + color + ";");
    }

    private Label buildDetailRowLabel(String key, String value) {
        Label label = new Label(detailRowText(key, value));
        label.setWrapText(true);
        label.setStyle("-fx-font-size: 12px; -fx-text-fill: #E2E8F0;");
        return label;
    }

    private String detailRowText(String key, String value) { return key + "  ·  " + value; }

    private Label buildChip(String text) {
        Label chip = new Label(text);
        chip.setStyle(
                "-fx-font-size: 11px;" +
                "-fx-text-fill: #E2E8F0;" +
                "-fx-background-color: rgba(15, 23, 42, 0.88);" +
                "-fx-background-radius: 999;" +
                "-fx-border-color: rgba(51, 65, 85, 0.75);" +
                "-fx-border-radius: 999;" +
                "-fx-padding: 7 12 7 12;" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.18), 10, 0.15, 0, 3);");
        return chip;
    }

    private HBox legendRow(String icon, String label) {
        Label iconLabel = new Label(icon);
        iconLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #CBD5E1;");
        Label textLabel = new Label(label);
        textLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #94A3B8;");
        return new HBox(8, iconLabel, textLabel);
    }

    private String cardStyle() {
        return "-fx-background-color: rgba(15, 23, 42, 0.92);" +
               "-fx-background-radius: 16;" +
               "-fx-border-color: rgba(51, 65, 85, 0.70);" +
               "-fx-border-radius: 16;" +
               "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.35), 22, 0.22, 0, 8);";
    }

    private void styleToolbarTextField(TextField tf) {
        String base = "-fx-background-color: #0B1220;" +
                "-fx-text-fill: #E2E8F0;" +
                "-fx-prompt-text-fill: #475569;" +
                "-fx-border-color: #1E293B;" +
                "-fx-border-radius: 10;" +
                "-fx-background-radius: 10;" +
                "-fx-padding: 9 12 9 12;" +
                "-fx-font-size: 12px;";
        tf.setStyle(base);
        tf.focusedProperty().addListener((obs, wasFocused, isFocused) ->
                tf.setStyle(isFocused ? base.replace("-fx-border-color: #1E293B;", "-fx-border-color: #2563EB;") : base));
    }

    private void styleToolbarPrimaryButton(Button btn, String hex) {
        String base = String.format(
                "-fx-background-color: %s;-fx-text-fill: white;-fx-font-size: 12px;-fx-font-weight: bold;" +
                "-fx-background-radius: 10;-fx-cursor: hand;-fx-padding: 10 16 10 16;", hex);
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> btn.setStyle(base + "-fx-opacity: 0.90;"));
        btn.setOnMouseExited(e -> btn.setStyle(base));
    }

    private void styleSegmentButton(Button btn, boolean selected) {
        String bg = selected ? "#0D9488" : "#0B1220";
        String text = selected ? "#FFFFFF" : "#CBD5E1";
        btn.setStyle("-fx-background-color: " + bg + ";" +
                "-fx-text-fill: " + text + ";" +
                "-fx-font-size: 12px;" +
                "-fx-font-weight: bold;" +
                "-fx-background-radius: 10;" +
                "-fx-border-radius: 10;" +
                "-fx-border-color: #1E293B;" +
                "-fx-padding: 9 14 9 14;");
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
        double w = (env.getXMax() - env.getXMin()) * factor;
        double h = (env.getYMax() - env.getYMin()) * factor;
        return new Envelope(cx - w / 2.0, cy - h / 2.0, cx + w / 2.0, cy + h / 2.0, env.getSpatialReference());
    }

    private int countFeatures(FeatureQueryResult result) {
        if (result == null) return 0;
        int n = 0;
        for (Iterator<Feature> it = result.iterator(); it.hasNext();) { it.next(); n++; }
        return n;
    }

    private Feature firstFeatureOrNull(FeatureQueryResult result) {
        if (result == null) return null;
        Iterator<Feature> it = result.iterator();
        return it.hasNext() ? it.next() : null;
    }

    private double parseDistanceOrDefault() {
        try {
            double meters = Double.parseDouble(safeTrim(bufferDistanceField.getText()));
            return meters > 0 ? meters : 1200;
        } catch (Exception e) {
            return 1200;
        }
    }

    private String formatMeters(double meters) {
        return meters == Math.rint(meters) ? String.format("%.0f m", meters) : String.format("%.1f m", meters);
    }

    private String safeTrim(String s) { return s == null ? "" : s.trim(); }

    private void showAlert(String title, String msg) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.show();
    }

    private void configureOverlay(VBox overlay) {
        overlay.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE);
        overlay.setPickOnBounds(false);
        overlay.setMouseTransparent(true);
    }

    private void configureOverlay(HBox overlay) {
        overlay.setMaxSize(HBox.USE_PREF_SIZE, HBox.USE_PREF_SIZE);
        overlay.setPickOnBounds(false);
        overlay.setMouseTransparent(true);
    }

    private SpatialReference mapSpatialReference() {
        return mapView.getSpatialReference() != null ? mapView.getSpatialReference() : SpatialReferences.getWebMercator();
    }

    private Geometry normalizeToWgs84(Geometry geometry) {
        if (geometry == null) return null;
        SpatialReference sr = geometry.getSpatialReference();
        return (sr != null && sr.equals(SpatialReferences.getWgs84())) ? geometry : GeometryEngine.project(geometry, SpatialReferences.getWgs84());
    }

    private Geometry normalizeToMapSpatialReference(Geometry geometry) {
        if (geometry == null) return null;
        SpatialReference mapSr = mapSpatialReference();
        SpatialReference sr = geometry.getSpatialReference();
        return (sr != null && sr.equals(mapSr)) ? geometry : GeometryEngine.project(geometry, mapSr);
    }

    private String safeError(Throwable t) {
        return t == null || t.getMessage() == null ? "Unknown error" : t.getMessage();
    }

    @Override
    public void stop() {
        if (mapView != null) mapView.dispose();
    }
}
