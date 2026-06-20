package com.drone.model;

import java.util.List;

public class FlightPlan {
    private String id;
    private String name;
    private List<Waypoint> waypoints;
    private double totalDistance;
    private double estimatedTime;
    private double batteryUsage;
    private String algorithm;
    private Long createdAt;

    public FlightPlan() {}

    public FlightPlan(String id, String name, List<Waypoint> waypoints,
                      double totalDistance, double estimatedTime, double batteryUsage,
                      String algorithm) {
        this.id = id;
        this.name = name;
        this.waypoints = waypoints;
        this.totalDistance = totalDistance;
        this.estimatedTime = estimatedTime;
        this.batteryUsage = batteryUsage;
        this.algorithm = algorithm;
        this.createdAt = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public List<Waypoint> getWaypoints() { return waypoints; }
    public void setWaypoints(List<Waypoint> waypoints) { this.waypoints = waypoints; }
    public double getTotalDistance() { return totalDistance; }
    public void setTotalDistance(double totalDistance) { this.totalDistance = totalDistance; }
    public double getEstimatedTime() { return estimatedTime; }
    public void setEstimatedTime(double estimatedTime) { this.estimatedTime = estimatedTime; }
    public double getBatteryUsage() { return batteryUsage; }
    public void setBatteryUsage(double batteryUsage) { this.batteryUsage = batteryUsage; }
    public String getAlgorithm() { return algorithm; }
    public void setAlgorithm(String algorithm) { this.algorithm = algorithm; }
    public Long getCreatedAt() { return createdAt; }
    public void setCreatedAt(Long createdAt) { this.createdAt = createdAt; }
}
