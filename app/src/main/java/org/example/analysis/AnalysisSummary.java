package org.example.analysis;

public class AnalysisSummary {
    private final boolean hasLibraries;
    private final boolean hasParks;
    private final boolean hasMedical;
    private final boolean hasBikeAccess;

    private final int libraryCount;
    private final int parksCount;
    private final int medicalCount;
    private final int bikeCount;

    private final int hits;
    private final int totalEssentials;
    private final int percent;
    private final String verdict;
    private final String colorHex;

    public AnalysisSummary(
            boolean hasLibraries,
            boolean hasParks,
            boolean hasMedical,
            boolean hasBikeAccess,
            int libraryCount,
            int parksCount,
            int medicalCount,
            int bikeCount,
            int hits,
            int totalEssentials,
            int percent,
            String verdict,
            String colorHex
    ) {
        this.hasLibraries = hasLibraries;
        this.hasParks = hasParks;
        this.hasMedical = hasMedical;
        this.hasBikeAccess = hasBikeAccess;
        this.libraryCount = libraryCount;
        this.parksCount = parksCount;
        this.medicalCount = medicalCount;
        this.bikeCount = bikeCount;
        this.hits = hits;
        this.totalEssentials = totalEssentials;
        this.percent = percent;
        this.verdict = verdict;
        this.colorHex = colorHex;
    }

    public boolean hasLibraries() { return hasLibraries; }
    public boolean hasParks() { return hasParks; }
    public boolean hasMedical() { return hasMedical; }
    public boolean hasBikeAccess() { return hasBikeAccess; }

    public int getLibraryCount() { return libraryCount; }
    public int getParksCount() { return parksCount; }
    public int getMedicalCount() { return medicalCount; }
    public int getBikeCount() { return bikeCount; }

    public int getHits() { return hits; }
    public int getTotalEssentials() { return totalEssentials; }
    public int getPercent() { return percent; }
    public String getVerdict() { return verdict; }
    public String getColorHex() { return colorHex; }
}