package com.drone.model;

public class RiskItem {
    private String type;
    private String level;
    private String description;
    private double lat;
    private double lng;
    private double value;
    private String suggestion;

    public RiskItem() {}

    public RiskItem(String type, String level, String description,
                    double lat, double lng, double value, String suggestion) {
        this.type = type;
        this.level = level;
        this.description = description;
        this.lat = lat;
        this.lng = lng;
        this.value = value;
        this.suggestion = suggestion;
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public double getLat() { return lat; }
    public void setLat(double lat) { this.lat = lat; }
    public double getLng() { return lng; }
    public void setLng(double lng) { this.lng = lng; }
    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }
    public String getSuggestion() { return suggestion; }
    public void setSuggestion(String suggestion) { this.suggestion = suggestion; }
}
