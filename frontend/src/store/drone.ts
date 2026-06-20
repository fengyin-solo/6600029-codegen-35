import { defineStore } from 'pinia';
import { ref, computed } from 'vue';
import axios from 'axios';
import type {
  Waypoint,
  NoFlyZone,
  TerrainPoint,
  FlightPlan,
  DroneConfig,
  SharePreviewResponse,
} from '../types';
import {
  aStarPathfind,
  rrtPathfind,
  smoothPath,
  calculateFlightStats,
  checkTerrainCollision,
  exportKML,
  mockNoFlyZones,
  mockTerrainData,
} from '../utils/pathfinding';

const API_BASE = 'http://localhost:8080/api';

export const useDroneStore = defineStore('drone', () => {
  const waypoints = ref<Waypoint[]>([]);
  const noFlyZones = ref<NoFlyZone[]>([]);
  const terrainData = ref<TerrainPoint[]>([]);
  const currentPlan = ref<FlightPlan | null>(null);
  const selectedAlgorithm = ref<'astar' | 'rrt'>('astar');
  const isSimulating = ref(false);
  const simProgress = ref(0);
  const mapCenter = ref<[number, number]>([39.9, 116.4]);
  const shareLoading = ref(false);
  const shareToken = ref<string | null>(null);
  const shareUrl = ref<string | null>(null);
  const shareExpiresAt = ref<number | null>(null);
  const sharePreview = ref<SharePreviewResponse | null>(null);

  const droneConfig = ref<DroneConfig>({
    maxAltitude: 500,
    maxSpeed: 20,
    batteryCapacity: 5000,
    consumptionRate: 100,
    safeDistance: 30,
  });

  // ─── Actions ──────────────────────────────────────────────────────────────
  function addWaypoint(
    lat: number,
    lng: number,
    altitude = 100,
    speed = 10,
    action: Waypoint['action'] = 'none'
  ) {
    const id = `wp-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`;
    waypoints.value.push({ id, lat, lng, altitude, speed, action });
  }

  function removeWaypoint(id: string) {
    waypoints.value = waypoints.value.filter((w) => w.id !== id);
  }

  function updateWaypoint(id: string, updates: Partial<Waypoint>) {
    const wp = waypoints.value.find((w) => w.id === id);
    if (wp) Object.assign(wp, updates);
  }

  function planRoute(start: [number, number], goal: [number, number]) {
    const bounds = { minLat: 39.85, maxLat: 39.95, minLng: 116.35, maxLng: 116.45 };
    let raw: Waypoint[];
    if (selectedAlgorithm.value === 'astar') {
      raw = aStarPathfind(start, goal, 30, noFlyZones.value, bounds);
    } else {
      raw = rrtPathfind(start, goal, noFlyZones.value);
    }
    const smoothed = smoothPath(raw);
    waypoints.value = smoothed;
    updatePlan();
  }

  function clearRoute() {
    waypoints.value = [];
    currentPlan.value = null;
    simProgress.value = 0;
  }

  function updatePlan() {
    const stats = calculateFlightStats(waypoints.value, droneConfig.value);
    currentPlan.value = {
      id: `plan-${Date.now()}`,
      name: 'Flight Plan',
      waypoints: [...waypoints.value],
      totalDistance: stats.totalDistance,
      estimatedTime: stats.estimatedTime,
      batteryUsage: stats.batteryUsage,
    };
  }

  let simInterval: ReturnType<typeof setInterval> | null = null;

  function simulateFlight() {
    if (waypoints.value.length < 2 || isSimulating.value) return;
    isSimulating.value = true;
    simProgress.value = 0;
    simInterval = setInterval(() => {
      simProgress.value += 1;
      if (simProgress.value >= 100) {
        simProgress.value = 100;
        isSimulating.value = false;
        if (simInterval) clearInterval(simInterval);
      }
    }, 50);
  }

  function loadMockData() {
    noFlyZones.value = mockNoFlyZones;
    terrainData.value = mockTerrainData;
  }

  function exportPlan(): string {
    if (!currentPlan.value) return '';
    return exportKML(currentPlan.value);
  }

  // ─── Share Preview ────────────────────────────────────────────────────────

  async function generateShare(): Promise<SharePreviewResponse | null> {
    if (!currentPlan.value && waypoints.value.length < 2) return null;
    shareLoading.value = true;
    shareToken.value = null;
    shareUrl.value = null;

    try {
      if (!currentPlan.value) updatePlan();

      const payload = {
        id: currentPlan.value?.id,
        name: currentPlan.value?.name ?? 'Flight Plan',
        waypoints: waypoints.value,
        totalDistance: currentPlan.value?.totalDistance ?? 0,
        estimatedTime: currentPlan.value?.estimatedTime ?? 0,
        batteryUsage: currentPlan.value?.batteryUsage ?? 0,
        algorithm: currentPlan.value?.algorithm ?? selectedAlgorithm.value,
      };

      const { data } = await axios.post<SharePreviewResponse>(
        `${API_BASE}/share/generate`,
        payload
      );
      shareToken.value = data.token;
      shareUrl.value = location.origin + location.pathname + '#' + data.shareUrl;
      shareExpiresAt.value = data.expiresAt;
      sharePreview.value = data;
      return data;
    } catch (e) {
      console.error('Failed to generate share:', e);
      return null;
    } finally {
      shareLoading.value = false;
    }
  }

  async function loadSharePreview(token: string): Promise<SharePreviewResponse | null> {
    shareLoading.value = true;
    sharePreview.value = null;
    try {
      const { data } = await axios.get<SharePreviewResponse>(
        `${API_BASE}/share/${token}`
      );
      sharePreview.value = data;
      shareToken.value = data.token;
      shareExpiresAt.value = data.expiresAt;
      if (data.flightPlan) {
        waypoints.value = data.flightPlan.waypoints ?? [];
        currentPlan.value = data.flightPlan;
      }
      if (data.noFlyZones) noFlyZones.value = data.noFlyZones;
      if (data.terrainData) terrainData.value = data.terrainData;
      return data;
    } catch (e) {
      console.error('Failed to load share preview:', e);
      return null;
    } finally {
      shareLoading.value = false;
    }
  }

  function clearShare() {
    shareToken.value = null;
    shareUrl.value = null;
    shareExpiresAt.value = null;
    sharePreview.value = null;
  }

  // ─── Computed ─────────────────────────────────────────────────────────────
  const totalDistance = computed(() => {
    if (!currentPlan.value) return 0;
    return currentPlan.value.totalDistance;
  });

  const estimatedTime = computed(() => {
    if (!currentPlan.value) return 0;
    return currentPlan.value.estimatedTime;
  });

  const batteryPercent = computed(() => {
    if (!currentPlan.value) return 0;
    return currentPlan.value.batteryUsage;
  });

  const terrainProfile = computed(() => {
    if (waypoints.value.length < 2) return [];
    return waypoints.value.map((wp) => {
      let nearestElev = 0;
      let minDist = Infinity;
      for (const tp of terrainData.value) {
        const d =
          (tp.lat - wp.lat) ** 2 + (tp.lng - wp.lng) ** 2;
        if (d < minDist) {
          minDist = d;
          nearestElev = tp.elevation;
        }
      }
      return {
        lat: wp.lat,
        lng: wp.lng,
        altitude: wp.altitude,
        terrainElevation: nearestElev,
      };
    });
  });

  return {
    waypoints,
    noFlyZones,
    terrainData,
    currentPlan,
    droneConfig,
    selectedAlgorithm,
    isSimulating,
    simProgress,
    mapCenter,
    totalDistance,
    estimatedTime,
    batteryPercent,
    terrainProfile,
    shareLoading,
    shareToken,
    shareUrl,
    shareExpiresAt,
    sharePreview,
    addWaypoint,
    removeWaypoint,
    updateWaypoint,
    planRoute,
    clearRoute,
    simulateFlight,
    loadMockData,
    exportPlan,
    updatePlan,
    generateShare,
    loadSharePreview,
    clearShare,
  };
});
