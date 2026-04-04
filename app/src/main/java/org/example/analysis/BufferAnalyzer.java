package org.example.analysis;

import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import com.esri.arcgisruntime.concurrent.ListenableFuture;
import com.esri.arcgisruntime.data.Feature;
import com.esri.arcgisruntime.data.FeatureQueryResult;
import com.esri.arcgisruntime.data.QueryParameters;
import com.esri.arcgisruntime.data.ServiceFeatureTable;
import com.esri.arcgisruntime.geometry.Geometry;

public class BufferAnalyzer {

    public interface StatusListener {
        void onLibrariesResult(boolean hasValue, int count);
        void onParksResult(boolean hasValue, int count);
        void onMedicalResult(boolean hasValue, int count);
        void onBikeResult(boolean hasValue, int count);
    }

    public void analyze(
            Geometry bufferGeometryWgs84,
            ServiceFeatureTable librariesTable,
            ServiceFeatureTable parksTable,
            ServiceFeatureTable medicalTable,
            List<ServiceFeatureTable> bikePathTables,
            int totalEssentials,
            StatusListener statusListener,
            Consumer<AnalysisSummary> onComplete
    ) {
        AtomicInteger completed = new AtomicInteger(0);

        boolean[] hasLibraries = {false};
        boolean[] hasParks = {false};
        boolean[] hasMedical = {false};
        boolean[] hasBike = {false};

        int[] libraryCount = {0};
        int[] parksCount = {0};
        int[] medicalCount = {0};
        int[] bikeCount = {0};

        Runnable finalizeIfDone = () -> {
            AnalysisSummary summary = ScoreCalculator.calculate(
                    hasLibraries[0],
                    hasParks[0],
                    hasMedical[0],
                    hasBike[0],
                    libraryCount[0],
                    parksCount[0],
                    medicalCount[0],
                    bikeCount[0],
                    totalEssentials
            );
            onComplete.accept(summary);
        };

        queryCount(librariesTable, bufferGeometryWgs84, count -> {
            libraryCount[0] = count;
            hasLibraries[0] = count > 0;
            statusListener.onLibrariesResult(hasLibraries[0], count);
        }, completed, finalizeIfDone);

        queryCount(parksTable, bufferGeometryWgs84, count -> {
            parksCount[0] = count;
            hasParks[0] = count > 0;
            statusListener.onParksResult(hasParks[0], count);
        }, completed, finalizeIfDone);

        queryCount(medicalTable, bufferGeometryWgs84, count -> {
            medicalCount[0] = count;
            hasMedical[0] = count > 0;
            statusListener.onMedicalResult(hasMedical[0], count);
        }, completed, finalizeIfDone);

        queryBikePathCount(bikePathTables, bufferGeometryWgs84, count -> {
            bikeCount[0] = count;
            hasBike[0] = count > 0;
            statusListener.onBikeResult(hasBike[0], count);
        }, completed, finalizeIfDone);
    }

    private interface CountHandler {
        void accept(int count);
    }

    private void queryCount(
            ServiceFeatureTable table,
            Geometry geometryWgs84,
            CountHandler handler,
            AtomicInteger completed,
            Runnable allDone
    ) {
        QueryParameters qp = new QueryParameters();
        qp.setGeometry(geometryWgs84);
        qp.setSpatialRelationship(QueryParameters.SpatialRelationship.INTERSECTS);
        qp.setReturnGeometry(false);
        qp.setWhereClause("1=1");

        ListenableFuture<FeatureQueryResult> future = table.queryFeaturesAsync(qp);
        future.addDoneListener(() -> {
            try {
                int count = countFeatures(future.get());
                handler.accept(count);
            } catch (InterruptedException | ExecutionException ex) {
                handler.accept(0);
            } finally {
                if (completed.incrementAndGet() == 4) {
                    allDone.run();
                }
            }
        });
    }

    private void queryBikePathCount(
            List<ServiceFeatureTable> bikePathTables,
            Geometry geometryWgs84,
            CountHandler handler,
            AtomicInteger completed,
            Runnable allDone
    ) {
        if (bikePathTables.isEmpty()) {
            handler.accept(0);
            if (completed.incrementAndGet() == 4) {
                allDone.run();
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
                        handler.accept(total.get());
                        if (completed.incrementAndGet() == 4) {
                            allDone.run();
                        }
                    }
                }
            });
        }
    }

    private int countFeatures(FeatureQueryResult result) {
        if (result == null) {
            return 0;
        }

        int n = 0;
        for (Iterator<Feature> it = result.iterator(); it.hasNext();) {
            it.next();
            n++;
        }
        return n;
    }
}