package org.example.analysis;

public final class ScoreCalculator {

    private ScoreCalculator() {
    }

    public static AnalysisSummary calculate(
            boolean hasLibraries,
            boolean hasParks,
            boolean hasMedical,
            boolean hasBikeAccess,
            int libraryCount,
            int parksCount,
            int medicalCount,
            int bikeCount,
            int totalEssentials
    ) {
        int hits = (hasLibraries ? 1 : 0)
                + (hasParks ? 1 : 0)
                + (hasMedical ? 1 : 0)
                + (hasBikeAccess ? 1 : 0);

        int percent = (hits * 100) / totalEssentials;

        String verdict;
        String colorHex;

        if (percent == 100) {
            verdict = "All essential categories are reachable within the current threshold.";
            colorHex = "#22C55E";
        } else if (percent >= 75) {
            verdict = "Mostly accessible. One essential category is missing within the selected threshold.";
            colorHex = "#F59E0B";
        } else if (percent >= 50) {
            verdict = "Partially accessible. Multiple essential categories are missing within the selected threshold.";
            colorHex = "#F59E0B";
        } else {
            verdict = "This location does not meet the current essential-service threshold.";
            colorHex = "#EF4444";
        }

        return new AnalysisSummary(
                hasLibraries,
                hasParks,
                hasMedical,
                hasBikeAccess,
                libraryCount,
                parksCount,
                medicalCount,
                bikeCount,
                hits,
                totalEssentials,
                percent,
                verdict,
                colorHex
        );
    }
}