package org.example;

import org.example.analysis.AnalysisSummary;
import org.example.analysis.BufferAnalyzer;
import org.example.map.LayerBundle;
import org.example.map.MapManager;
import org.example.model.AppState;
import org.example.ui.Dashboard;

import com.esri.arcgisruntime.ArcGISRuntimeEnvironment;
import com.esri.arcgisruntime.concurrent.ListenableFuture;
import com.esri.arcgisruntime.data.Feature;
import com.esri.arcgisruntime.data.FeatureQueryResult;
import com.esri.arcgisruntime.data.ServiceFeatureTable;
import com.esri.arcgisruntime.geometry.Envelope;
import com.esri.arcgisruntime.geometry.Geometry;
import com.esri.arcgisruntime.geometry.GeometryEngine;
import com.esri.arcgisruntime.geometry.Point;
import com.esri.arcgisruntime.geometry.SpatialReference;
import com.esri.arcgisruntime.geometry.SpatialReferences;
import com.esri.arcgisruntime.loadable.LoadStatus;
import com.esri.arcgisruntime.mapping.view.Graphic;
import com.esri.arcgisruntime.mapping.view.GraphicsOverlay;
import com.esri.arcgisruntime.mapping.view.MapView;
import com.esri.arcgisruntime.symbology.SimpleFillSymbol;
import com.esri.arcgisruntime.symbology.SimpleLineSymbol;
import com.esri.arcgisruntime.symbology.SimpleMarkerSymbol;
import com.esri.arcgisruntime.data.QueryParameters;

import javafx.animation.FadeTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import java.util.Iterator;
import java.util.concurrent.ExecutionException;
import javafx.util.Duration;

public class App extends Application {

    private MapView mapView;
    private GraphicsOverlay originOverlay;
    private GraphicsOverlay analysisOverlay;

    private ServiceFeatureTable boundaryTable;
    private ServiceFeatureTable librariesTable;
    private ServiceFeatureTable medicalTable;

    private ServiceFeatureTable parksTable;
    private final java.util.List<ServiceFeatureTable> bikePathTables = new java.util.ArrayList<>();

    private Graphic bufferGraphic;

    private static final int BUFFER_FILL = 0x3014B8A0;
    private static final int BUFFER_STROKE = 0xFF0D9488;
    private static final int ORIGIN_COLOR = 0xFFF59E0B;
    private static final String STUDY_AREA_LABEL = "Leon County, Florida";
    private static final int TOTAL_ESSENTIAL_CATEGORIES = 4;

    private final BufferAnalyzer bufferAnalyzer = new BufferAnalyzer();
    private final MapManager mapManager = new MapManager();
    private final AppState appState = new AppState();
    private final Dashboard dashboardUI = new Dashboard(STUDY_AREA_LABEL);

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

        dashboardUI.buildRoot(root, mapView, this::zoomToLeonCounty, this::onRunAnalysis);

        setupMapAndLayers();
        wireMapClickForOrigin();

        Scene scene = new Scene(root, 1400, 860);
        stage.setTitle("Leon County Accessibility Analyzer");
        stage.setScene(scene);
        stage.show();

        refreshDashboardState();
    }
    
    private void setupMapAndLayers() {
        LayerBundle bundle = mapManager.setupMapAndLayers(
                mapView,
                bikePathTables,
                this::refreshReadinessState,
                boundary -> {
                    boundaryTable = boundary;
                    if (boundaryTable.getLoadStatus() == LoadStatus.LOADED) {
                        loadLeonCountyBoundaryGeometry();
                    } else {
                        Platform.runLater(() ->
                                showAlert("Boundary load error", safeError(boundaryTable.getLoadError()))
                        );
                    }
                }
        );

        boundaryTable = bundle.getBoundaryTable();
        librariesTable = bundle.getLibrariesTable();
        medicalTable = bundle.getMedicalTable();
        parksTable = bundle.getParksTable();
    }
   

    private void refreshReadinessState() {
        boolean baseReady = boundaryTable != null && boundaryTable.getLoadStatus() == LoadStatus.LOADED
                && librariesTable != null && librariesTable.getLoadStatus() == LoadStatus.LOADED
                && medicalTable != null && medicalTable.getLoadStatus() == LoadStatus.LOADED
                && appState.getLeonBoundaryWgs84() != null;

        boolean queryReady = baseReady && parksTable != null && !bikePathTables.isEmpty();

        Platform.runLater(() -> {
            dashboardUI.getAnalyzeBtn().setDisable(!queryReady || appState.getLeonBoundaryWgs84() == null);

            if (!baseReady) {
                dashboardUI.getScoreVerdictLabel().setText("Loading Leon County boundary and core feature services");
            } else if (!queryReady) {
                dashboardUI.getScoreVerdictLabel().setText("Boundary loaded. Waiting for parks and bike-path sublayers.");
            } else if (appState.getLeonBoundaryWgs84() == null) {
                dashboardUI.getScoreVerdictLabel().setText("Layers loaded. Click inside Leon County to place the origin.");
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
                appState.setLeonBoundaryWgs84(normalizeToWgs84(feature.getGeometry()));
                appState.setLeonBoundaryMapSr(normalizeToMapSpatialReference(feature.getGeometry()));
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
        if (appState.getLeonBoundaryMapSr() != null) {
            zoomToGeometry(appState.getLeonBoundaryMapSr(), 1.08);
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
        if (mapPoint == null || appState.getLeonBoundaryWgs84() == null) {
            return;
        }

        Point clickedWgs84 = (Point) GeometryEngine.project(mapPoint, SpatialReferences.getWgs84());
        if (!GeometryEngine.contains(appState.getLeonBoundaryWgs84(), clickedWgs84)) {
            showAlert("Outside study area", "Choose an origin point inside Leon County.");
            return;
        }

        appState.setOriginPointWgs84(clickedWgs84);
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
        if (appState.getOriginPointWgs84() == null) {
            showAlert("No origin", "Click inside Leon County to drop an origin point first.");
            return;
        }
        if (!isAnalysisReady()) {
            showAlert("Layers still loading", "Wait for the parks and bike-path layers to finish loading.");
            return;
        }

        double meters;
        try {
            meters = Double.parseDouble(safeTrim(dashboardUI.getBufferDistanceField().getText()));
            if (meters <= 0) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            showAlert("Bad distance", "Enter a positive number for the buffer distance in meters.");
            return;
        }

        dashboardUI.getRadiusChipLabel().setText("Radius: " + formatMeters(meters));
        dashboardUI.getRadiusDetailLabel().setText(detailRowText("Radius", formatMeters(meters)));
        runBuffer();
    }

    private boolean isAnalysisReady() {
        return appState.getLeonBoundaryWgs84() != null && librariesTable != null && medicalTable != null
                && parksTable != null && !bikePathTables.isEmpty();
    }

    private void runBuffer() {
        double meters;
        try {
            meters = Double.parseDouble(safeTrim(dashboardUI.getBufferDistanceField().getText()));
            if (meters <= 0) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            showAlert("Bad distance", "Enter a positive number for the buffer distance in meters.");
            return;
        }

        Point originMapSr = (Point) GeometryEngine.project(appState.getOriginPointWgs84(), mapSpatialReference());
        Geometry bufferMapSr = GeometryEngine.buffer(originMapSr, meters);
        Geometry bufferWgs84 = GeometryEngine.project(bufferMapSr, SpatialReferences.getWgs84());

        analysisOverlay.getGraphics().clear();
        bufferGraphic = new Graphic(bufferMapSr,
                new SimpleFillSymbol(SimpleFillSymbol.Style.SOLID, BUFFER_FILL,
                        new SimpleLineSymbol(SimpleLineSymbol.Style.SOLID, BUFFER_STROKE, 2)));
        analysisOverlay.getGraphics().add(bufferGraphic);

        Platform.runLater(() -> {
            dashboardUI.getScoreValueLabel().setText("…");
            dashboardUI.getScoreSubtitleLabel().setText("Checking selected categories within " + formatMeters(meters));
            dashboardUI.getScoreVerdictLabel().setText("Querying libraries, parks, medical facilities, and bike paths");

            dashboardUI.getLibrariesStatusLabel().setText(detailRowText("Libraries", "Checking"));
            dashboardUI.getParksStatusLabel().setText(detailRowText("Parks", "Checking"));
            dashboardUI.getMedicalStatusLabel().setText(detailRowText("Medical", "Checking"));
            dashboardUI.getBikeStatusLabel().setText(detailRowText("Bike Paths", "Checking"));
        });

        bufferAnalyzer.analyze(
        bufferWgs84,
        librariesTable,
        parksTable,
        medicalTable,
        bikePathTables,
        TOTAL_ESSENTIAL_CATEGORIES,
        new BufferAnalyzer.StatusListener() {
            @Override
            public void onLibrariesResult(boolean hasValue, int count) {
                Platform.runLater(() -> dashboardUI.getLibrariesStatusLabel().setText(
                        detailRowText("Libraries", hasValue ? "Available (" + count + ")" : "Not found")
                ));
            }

            @Override
            public void onParksResult(boolean hasValue, int count) {
                Platform.runLater(() -> dashboardUI.getParksStatusLabel().setText(
                        detailRowText("Parks", hasValue ? "Available (" + count + ")" : "Not found")
                ));
            }

            @Override
            public void onMedicalResult(boolean hasValue, int count) {
                Platform.runLater(() -> dashboardUI.getMedicalStatusLabel().setText(
                        detailRowText("Medical", hasValue ? "Available (" + count + ")" : "Not found")
                ));
            }

            @Override
            public void onBikeResult(boolean hasValue, int count) {
                Platform.runLater(() -> dashboardUI.getBikeStatusLabel().setText(
                        detailRowText("Bike Paths", hasValue ? "Connected (" + count + ")" : "Not found")
                ));
            }
        },
        summary -> Platform.runLater(() -> applyAnalysisSummary(summary, meters))
);
    }

    private void applyAnalysisSummary(AnalysisSummary summary, double meters) {
        dashboardUI.getScoreValueLabel().setText(String.valueOf(summary.getPercent()));
        dashboardUI.getScoreSubtitleLabel().setText(
                summary.getHits() + " / " + summary.getTotalEssentials()
                        + " essentials reachable within " + formatMeters(meters)
        );
        dashboardUI.getScoreVerdictLabel().setText(summary.getVerdict());
        setScoreAccent(summary.getColorHex());

        dashboardUI.getLibrariesStatusLabel().setText(detailRowText(
                "Libraries",
                summary.hasLibraries() ? "Available (" + summary.getLibraryCount() + ")" : "Not found"
        ));

        dashboardUI.getParksStatusLabel().setText(detailRowText(
                "Parks",
                summary.hasParks() ? "Available (" + summary.getParksCount() + ")" : "Not found"
        ));

        dashboardUI.getMedicalStatusLabel().setText(detailRowText(
                "Medical",
                summary.hasMedical() ? "Available (" + summary.getMedicalCount() + ")" : "Not found"
        ));

        dashboardUI.getBikeStatusLabel().setText(detailRowText(
                "Bike Paths",
                summary.hasBikeAccess() ? "Connected (" + summary.getBikeCount() + ")" : "Not found"
        ));
    }

    private void refreshDashboardState() {
        dashboardUI.getStudyAreaChipLabel().setText("Study Area: " + STUDY_AREA_LABEL);
        dashboardUI.getStudyAreaDetailLabel().setText(detailRowText("Study Area", STUDY_AREA_LABEL));
        double meters = parseDistanceOrDefault();
        dashboardUI.getRadiusChipLabel().setText("Radius: " + formatMeters(meters));
        dashboardUI.getRadiusDetailLabel().setText(detailRowText("Radius", formatMeters(meters)));

        if (appState.getOriginPointWgs84() == null) {
            dashboardUI.getOriginChipLabel().setText("Origin: Not set");
            dashboardUI.getOriginDetailLabel().setText(detailRowText("Origin", "No point set"));
            dashboardUI.getEmptyStateOverlay().setVisible(true);
            dashboardUI.getEmptyStateOverlay().setManaged(true);
        } else {
            dashboardUI.getOriginChipLabel().setText("Origin: Active");
            dashboardUI.getOriginDetailLabel().setText(detailRowText("Origin",
                    String.format("%.5f, %.5f", appState.getOriginPointWgs84().getY(), appState.getOriginPointWgs84().getX())));
            dashboardUI.getEmptyStateOverlay().setVisible(false);
            dashboardUI.getEmptyStateOverlay().setManaged(false);
        }
    }

    private void revealResultCardsIfNeeded() {
        if (appState.isResultsEverShown()) return;
        appState.setResultsEverShown(true);
        animateCardIn(dashboardUI.getKpiOverlay());
        animateCardIn(dashboardUI.getDetailOverlay());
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
        dashboardUI.getScoreValueLabel().setStyle("-fx-font-size: 56px;-fx-font-weight: bold;-fx-text-fill: " + color + ";");
        dashboardUI.getScoreVerdictLabel().setStyle("-fx-font-size: 12px;-fx-text-fill: " + color + ";");
    }


    private String detailRowText(String key, String value) { return key + "  ·  " + value; }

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

    private Feature firstFeatureOrNull(FeatureQueryResult result) {
        if (result == null) return null;
        Iterator<Feature> it = result.iterator();
        return it.hasNext() ? it.next() : null;
    }

    private double parseDistanceOrDefault() {
        try {
            double meters = Double.parseDouble(safeTrim(dashboardUI.getBufferDistanceField().getText()));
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
