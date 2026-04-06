package org.example.ui;

import com.esri.arcgisruntime.mapping.view.MapView;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class Dashboard {

    private final String studyAreaLabel;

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

    public Dashboard(String studyAreaLabel) {
        this.studyAreaLabel = studyAreaLabel;
    }

    public void buildRoot(BorderPane root, MapView mapView, Runnable onZoomToCounty, Runnable onRunAnalysis) {
        root.setTop(buildTopToolbar(onZoomToCounty, onRunAnalysis));
        root.setCenter(buildMapStack(mapView));
    }

    public TextField getBufferDistanceField() {
        return bufferDistanceField;
    }

    public Button getAnalyzeBtn() {
        return analyzeBtn;
    }

    public Label getScoreValueLabel() {
        return scoreValueLabel;
    }

    public Label getScoreSubtitleLabel() {
        return scoreSubtitleLabel;
    }

    public Label getScoreVerdictLabel() {
        return scoreVerdictLabel;
    }

    public Label getLibrariesStatusLabel() {
        return librariesStatusLabel;
    }

    public Label getParksStatusLabel() {
        return parksStatusLabel;
    }

    public Label getMedicalStatusLabel() {
        return medicalStatusLabel;
    }

    public Label getBikeStatusLabel() {
        return bikeStatusLabel;
    }

    public Label getRadiusDetailLabel() {
        return radiusDetailLabel;
    }

    public Label getOriginDetailLabel() {
        return originDetailLabel;
    }

    public Label getStudyAreaDetailLabel() {
        return studyAreaDetailLabel;
    }

    public Label getStudyAreaChipLabel() {
        return studyAreaChipLabel;
    }

    public Label getOriginChipLabel() {
        return originChipLabel;
    }

    public Label getRadiusChipLabel() {
        return radiusChipLabel;
    }

    public VBox getKpiOverlay() {
        return kpiOverlay;
    }

    public VBox getDetailOverlay() {
        return detailOverlay;
    }

    public VBox getEmptyStateOverlay() {
        return emptyStateOverlay;
    }

    private HBox buildTopToolbar(Runnable onZoomToCounty, Runnable onRunAnalysis) {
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

        Label fixedAreaLabel = new Label(studyAreaLabel);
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
        zoomBtn.setOnAction(e -> onZoomToCounty.run());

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
        analyzeBtn.setOnAction(e -> onRunAnalysis.run());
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

    private StackPane buildMapStack(MapView mapView) {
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
        StackPane.setAlignment(detailOverlay, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(detailOverlay, new Insets(188, 18, 18, 18));
        StackPane.setAlignment(statusChipsOverlay, Pos.TOP_LEFT);
        StackPane.setMargin(statusChipsOverlay, new Insets(18, 0, 0, 18));
        StackPane.setAlignment(emptyStateOverlay, Pos.CENTER);

        StackPane mapStack = new StackPane(
                mapView,
                statusChipsOverlay,
                kpiOverlay,
                detailOverlay,
                legendOverlay,
                emptyStateOverlay
        );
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
        studyAreaDetailLabel = buildDetailRowLabel("Study Area", studyAreaLabel);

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
                legendRow("+", "National Medical"),
                legendRow("━", "Tallahassee Bike paths"));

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
        studyAreaChipLabel = buildChip("Study Area: " + studyAreaLabel);
        originChipLabel = buildChip("Origin: Not set");
        radiusChipLabel = buildChip("Radius: 1200 m");
        HBox chips = new HBox(10, studyAreaChipLabel, originChipLabel, radiusChipLabel);
        chips.setAlignment(Pos.CENTER_LEFT);
        return chips;
    }

    private Label buildDetailRowLabel(String key, String value) {
        Label label = new Label(key + "  ·  " + value);
        label.setWrapText(true);
        label.setStyle("-fx-font-size: 12px; -fx-text-fill: #E2E8F0;");
        return label;
    }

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
}