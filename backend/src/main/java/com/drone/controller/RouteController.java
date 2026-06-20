package com.drone.controller;

import com.drone.model.FlightPlan;
import com.drone.model.SharePreview;
import com.drone.model.Waypoint;
import com.drone.service.RouteService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class RouteController {

    private final RouteService routeService;

    public RouteController(RouteService routeService) {
        this.routeService = routeService;
    }

    @PostMapping("/route/plan")
    public List<Waypoint> planRoute(@RequestBody Map<String, Object> request) {
        double startLat = ((Number) request.get("startLat")).doubleValue();
        double startLng = ((Number) request.get("startLng")).doubleValue();
        double goalLat = ((Number) request.get("goalLat")).doubleValue();
        double goalLng = ((Number) request.get("goalLng")).doubleValue();
        String algorithm = (String) request.getOrDefault("algorithm", "astar");

        return routeService.planRoute(startLat, startLng, goalLat, goalLng, algorithm);
    }

    @GetMapping("/noflyzones")
    public List<Map<String, Object>> getNoFlyZones() {
        return routeService.getNoFlyZones();
    }

    @GetMapping("/terrain")
    public List<Map<String, Object>> getTerrain() {
        return routeService.getTerrain();
    }

    @PostMapping("/route/export")
    public Map<String, String> exportRoute(@RequestBody Map<String, Object> request) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> wpData = (List<Map<String, Object>>) request.get("waypoints");
        String name = (String) request.getOrDefault("name", "Flight Plan");

        List<Waypoint> waypoints = new ArrayList<>();
        for (Map<String, Object> w : wpData) {
            waypoints.add(new Waypoint(
                (String) w.get("id"),
                ((Number) w.get("lat")).doubleValue(),
                ((Number) w.get("lng")).doubleValue(),
                ((Number) w.get("altitude")).doubleValue(),
                ((Number) w.get("speed")).doubleValue(),
                (String) w.get("action")
            ));
        }

        String kml = routeService.exportKML(waypoints, name);
        return Map.of("kml", kml);
    }

    // ─── Share Preview APIs ──────────────────────────────────────────────────

    @PostMapping("/share/generate")
    public ResponseEntity<SharePreview> generateShare(@RequestBody Map<String, Object> request) {
        try {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> wpData = (List<Map<String, Object>>) request.get("waypoints");
            String id = (String) request.getOrDefault("id", "plan-" + System.currentTimeMillis());
            String name = (String) request.getOrDefault("name", "Flight Plan");
            double totalDistance = request.get("totalDistance") != null ?
                ((Number) request.get("totalDistance")).doubleValue() : 0;
            double estimatedTime = request.get("estimatedTime") != null ?
                ((Number) request.get("estimatedTime")).doubleValue() : 0;
            double batteryUsage = request.get("batteryUsage") != null ?
                ((Number) request.get("batteryUsage")).doubleValue() : 0;
            String algorithm = (String) request.getOrDefault("algorithm", "astar");

            List<Waypoint> waypoints = new ArrayList<>();
            if (wpData != null) {
                for (Map<String, Object> w : wpData) {
                    waypoints.add(new Waypoint(
                        (String) w.get("id"),
                        ((Number) w.get("lat")).doubleValue(),
                        ((Number) w.get("lng")).doubleValue(),
                        ((Number) w.get("altitude")).doubleValue(),
                        ((Number) w.get("speed")).doubleValue(),
                        (String) w.getOrDefault("action", "none")
                    ));
                }
            }

            FlightPlan plan = new FlightPlan(id, name, waypoints, totalDistance, estimatedTime, batteryUsage, algorithm);
            SharePreview preview = routeService.generateSharePreview(plan);
            return ResponseEntity.ok(preview);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
    }

    @GetMapping("/share/{token}")
    public ResponseEntity<SharePreview> getShare(@PathVariable String token) {
        SharePreview preview = routeService.getSharePreview(token);
        if (preview == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(preview);
    }
}
