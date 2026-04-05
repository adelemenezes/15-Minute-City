package org.example.model;

import com.esri.arcgisruntime.geometry.Geometry;
import com.esri.arcgisruntime.geometry.Point;

public class AppState {
    private Geometry leonBoundaryWgs84;
    private Geometry leonBoundaryMapSr;
    private Point originPointWgs84;
    private boolean resultsEverShown;

    public Geometry getLeonBoundaryWgs84() {
        return leonBoundaryWgs84;
    }

    public void setLeonBoundaryWgs84(Geometry leonBoundaryWgs84) {
        this.leonBoundaryWgs84 = leonBoundaryWgs84;
    }

    public Geometry getLeonBoundaryMapSr() {
        return leonBoundaryMapSr;
    }

    public void setLeonBoundaryMapSr(Geometry leonBoundaryMapSr) {
        this.leonBoundaryMapSr = leonBoundaryMapSr;
    }

    public Point getOriginPointWgs84() {
        return originPointWgs84;
    }

    public void setOriginPointWgs84(Point originPointWgs84) {
        this.originPointWgs84 = originPointWgs84;
    }

    public boolean isResultsEverShown() {
        return resultsEverShown;
    }

    public void setResultsEverShown(boolean resultsEverShown) {
        this.resultsEverShown = resultsEverShown;
    }
}