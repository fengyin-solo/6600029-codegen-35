package com.drone.model;

import java.util.ArrayList;
import java.util.List;

public class RiskSummary {
    private String overallLevel;
    private double overallScore;
    private List<RiskItem> risks;
    private int terrainCollisionCount;
    private int noFlyZoneProximityCount;
    private double maxAltitude;
    private double minClearance;
    private String batteryStatus;
    private String notes;

    public RiskSummary() {
        this.risks = new ArrayList<>();
        this.overallLevel = "safe";
        this.overallScore = 0;
    }

    public RiskSummary(String overallLevel, double overallScore, List<RiskItem> risks,
                     int terrainCollisionCount, int noFlyZoneProximityCount,
                     double maxAltitude, double minClearance,
                     String batteryStatus, String notes) {
        this.overallLevel = overallLevel;
        this.overallScore = overallScore;
        this.risks = risks;
        this.terrainCollisionCount = terrainCollisionCount;
        this.noFlyZoneProximityCount = noFlyZoneProximityCount;
        this.maxAltitude = maxAltitude;
        this.minClearance = minClearance;
        this.batteryStatus = batteryStatus;
        this.notes = notes;
    }

    public void addRisk(RiskItem risk) {
        this.risks.add(risk);
    }

    public String getOverallLevel() { return overallLevel; }
    public void setOverallLevel(String overallLevel) { this.overallLevel = overallLevel; }
    public double getOverallScore() { return overallScore; }
    public void setOverallScore(double overallScore) { this.overallScore = overallScore; }
    public List<RiskItem> getRisks() { return risks; }
    public void setRisks(List<RiskItem> risks) { this.risks = risks; }
    public int getTerrainCollisionCount() { return terrainCollisionCount; }
    public void setTerrainCollisionCount(int terrainCollisionCount) { this.terrainCollisionCount = terrainCollisionCount; }
    public int getNoFlyZoneProximityCount() { return noFlyZoneProximityCount; }
    public void setNoFlyZoneProximityCount(int noFlyZoneProximityCount) { this.noFlyZoneProximityCount = noFlyZoneProximityCount; }
    public double getMaxAltitude() { return maxAltitude; }
    public void setMaxAltitude(double maxAltitude) { this.maxAltitude = maxAltitude; }
    public double getMinClearance() { return minClearance; }
    public void setMinClearance(double minClearance) { this.minClearance = minClearance; }
    public String getBatteryStatus() { return batteryStatus; }
    public void setBatteryStatus(String batteryStatus) { this.batteryStatus = batteryStatus; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
