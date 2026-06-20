package com.drone.model;

import java.util.List;
import java.util.Map;

public class SharePreview {
    private String token;
    private String shareUrl;
    private FlightPlan flightPlan;
    private List<Map<String, Object>> noFlyZones;
    private List<Map<String, Object>> terrainData;
    private RiskSummary riskSummary;
    private Long expiresAt;

    public SharePreview() {}

    public SharePreview(String token, String shareUrl, FlightPlan flightPlan,
                        List<Map<String, Object>> noFlyZones,
                        List<Map<String, Object>> terrainData,
                        RiskSummary riskSummary, Long expiresAt) {
        this.token = token;
        this.shareUrl = shareUrl;
        this.flightPlan = flightPlan;
        this.noFlyZones = noFlyZones;
        this.terrainData = terrainData;
        this.riskSummary = riskSummary;
        this.expiresAt = expiresAt;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getShareUrl() { return shareUrl; }
    public void setShareUrl(String shareUrl) { this.shareUrl = shareUrl; }
    public FlightPlan getFlightPlan() { return flightPlan; }
    public void setFlightPlan(FlightPlan flightPlan) { this.flightPlan = flightPlan; }
    public List<Map<String, Object>> getNoFlyZones() { return noFlyZones; }
    public void setNoFlyZones(List<Map<String, Object>> noFlyZones) { this.noFlyZones = noFlyZones; }
    public List<Map<String, Object>> getTerrainData() { return terrainData; }
    public void setTerrainData(List<Map<String, Object>> terrainData) { this.terrainData = terrainData; }
    public RiskSummary getRiskSummary() { return riskSummary; }
    public void setRiskSummary(RiskSummary riskSummary) { this.riskSummary = riskSummary; }
    public Long getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Long expiresAt) { this.expiresAt = expiresAt; }
}
