export interface Waypoint {
  id: string;
  lat: number;
  lng: number;
  altitude: number;   // meters AGL
  speed: number;      // m/s
  action: 'hover' | 'photo' | 'video' | 'none';
}

export interface FlightPlan {
  id: string;
  name: string;
  waypoints: Waypoint[];
  totalDistance: number;
  estimatedTime: number;
  batteryUsage: number;  // percentage
  algorithm?: string;
  createdAt?: number;
}

export interface NoFlyZone {
  id: string;
  name: string;
  center: [number, number];
  radius: number;  // meters
  type: 'airport' | 'military' | 'restricted';
}

export interface TerrainPoint {
  lat: number;
  lng: number;
  elevation: number;
}

export interface DroneConfig {
  maxAltitude: number;
  maxSpeed: number;
  batteryCapacity: number;  // mAh
  consumptionRate: number;  // mAh/min
  safeDistance: number;     // meters from obstacles
}

export interface RiskItem {
  type: 'terrain' | 'noflyzone' | 'battery';
  level: 'critical' | 'high' | 'medium' | 'safe';
  description: string;
  lat: number;
  lng: number;
  value: number;
  suggestion: string;
}

export interface RiskSummary {
  overallLevel: 'safe' | 'medium' | 'high' | 'critical' | 'unknown';
  overallScore: number;
  risks: RiskItem[];
  terrainCollisionCount: number;
  noFlyZoneProximityCount: number;
  maxAltitude: number;
  minClearance: number;
  batteryStatus: 'safe' | 'warning' | 'danger';
  notes: string;
}

export interface SharePreviewResponse {
  token: string;
  shareUrl: string;
  flightPlan: FlightPlan;
  noFlyZones: NoFlyZone[];
  terrainData: TerrainPoint[];
  riskSummary: RiskSummary;
  expiresAt: number;
}
