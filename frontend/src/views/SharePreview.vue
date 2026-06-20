<script setup lang="ts">
import { onMounted, onUnmounted, ref, computed, nextTick } from 'vue';
import { useRoute } from 'vue-router';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useDroneStore } from '../store/drone';
import type { RiskItem } from '../types';

const route = useRoute();
const store = useDroneStore();

const loading = ref(true);
const error = ref<string | null>(null);
const mapContainer = ref<HTMLElement>();
let map: L.Map | null = null;
let waypointLayer: L.LayerGroup | null = null;
let routeLayer: L.Polyline | null = null;
let zoneLayer: L.LayerGroup | null = null;
let riskLayer: L.LayerGroup | null = null;

const flightPlan = computed(() => store.sharePreview?.flightPlan);
const riskSummary = computed(() => store.sharePreview?.riskSummary);
const noFlyZones = computed(() => store.sharePreview?.noFlyZones ?? []);
const terrainData = computed(() => store.sharePreview?.terrainData ?? []);
const expiresAt = computed(() => store.sharePreview?.expiresAt);

function formatTime(seconds: number): string {
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = Math.floor(seconds % 60);
  if (h > 0) return `${h}h ${m}m ${s}s`;
  return `${m}:${s.toString().padStart(2, '0')}`;
}

function formatDateTime(ts: number): string {
  const d = new Date(ts);
  const pad = (n: number) => n.toString().padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function batteryColor(pct: number): string {
  if (pct < 50) return '#22c55e';
  if (pct < 80) return '#eab308';
  return '#ef4444';
}

function riskLevelColor(level: string): string {
  switch (level) {
    case 'safe': return 'bg-green-500/20 text-green-400 border-green-500/40';
    case 'medium': return 'bg-yellow-500/20 text-yellow-400 border-yellow-500/40';
    case 'high': return 'bg-orange-500/20 text-orange-400 border-orange-500/40';
    case 'critical': return 'bg-red-500/20 text-red-400 border-red-500/40';
    default: return 'bg-slate-500/20 text-slate-400 border-slate-500/40';
  }
}

function riskLevelBadgeColor(level: string): string {
  switch (level) {
    case 'safe': return 'bg-green-600';
    case 'medium': return 'bg-yellow-600';
    case 'high': return 'bg-orange-600';
    case 'critical': return 'bg-red-600';
    default: return 'bg-slate-600';
  }
}

function riskItemColor(risk: RiskItem): string {
  switch (risk.level) {
    case 'critical': return '#ef4444';
    case 'high': return '#f97316';
    case 'medium': return '#eab308';
    default: return '#22c55e';
  }
}

function riskTypeLabel(type: string): string {
  switch (type) {
    case 'terrain': return '🌄 地形';
    case 'noflyzone': return '🚫 禁飞区';
    case 'battery': return '🔋 电量';
    default: return type;
  }
}

function initMap() {
  if (!mapContainer.value || map || !flightPlan.value) return;

  const waypoints = flightPlan.value.waypoints;
  let center: [number, number] = [39.9, 116.4];
  if (waypoints.length > 0) {
    const lats = waypoints.map(w => w.lat);
    const lngs = waypoints.map(w => w.lng);
    center = [(Math.min(...lats) + Math.max(...lats)) / 2, (Math.min(...lngs) + Math.max(...lngs)) / 2];
  }

  map = L.map(mapContainer.value).setView(center, 12);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    attribution: '© OpenStreetMap',
    maxZoom: 18,
  }).addTo(map);

  waypointLayer = L.layerGroup().addTo(map);
  zoneLayer = L.layerGroup().addTo(map);
  riskLayer = L.layerGroup().addTo(map);

  drawNoFlyZones();
  drawWaypoints();
  drawRoute();
  drawRiskMarkers();

  if (waypoints.length > 1) {
    const bounds = L.latLngBounds(waypoints.map(w => [w.lat, w.lng] as [number, number]));
    map.fitBounds(bounds.pad(0.3));
  }
}

function drawNoFlyZones() {
  if (!zoneLayer) return;
  zoneLayer.clearLayers();
  for (const zone of noFlyZones.value) {
    const color =
      zone.type === 'airport' ? '#ef4444' :
      zone.type === 'military' ? '#f97316' : '#a855f7';
    L.circle([zone.center[0], zone.center[1]], {
      radius: zone.radius,
      color,
      fillColor: color,
      fillOpacity: 0.12,
      weight: 2,
      dashArray: '6,4',
    })
      .bindPopup(`<b>${zone.name}</b><br>类型: ${zone.type}<br>半径: ${zone.radius}m`)
      .addTo(zoneLayer);
  }
}

function drawWaypoints() {
  if (!waypointLayer || !flightPlan.value) return;
  waypointLayer.clearLayers();
  flightPlan.value.waypoints.forEach((wp, idx) => {
    const isStart = idx === 0;
    const isEnd = idx === flightPlan.value!.waypoints.length - 1;
    const marker = L.circleMarker([wp.lat, wp.lng], {
      radius: isStart || isEnd ? 9 : 6,
      color: isStart ? '#22c55e' : isEnd ? '#3b82f6' : '#60a5fa',
      fillColor: isStart ? '#22c55e' : isEnd ? '#3b82f6' : '#60a5fa',
      fillOpacity: 0.9,
      weight: 2,
    });
    marker.bindTooltip(
      isStart ? `起点 WP${idx + 1}` : isEnd ? `终点 WP${idx + 1}` : `WP${idx + 1}`,
      { permanent: true, direction: 'top', className: 'wp-tooltip-preview' }
    );
    marker.bindPopup(`
      <div style="min-width:180px">
        <b>航点 ${idx + 1}${isStart ? ' (起点)' : isEnd ? ' (终点)' : ''}</b><br>
        纬度: ${wp.lat.toFixed(6)}<br>
        经度: ${wp.lng.toFixed(6)}<br>
        高度: ${wp.altitude}m<br>
        速度: ${wp.speed} m/s
      </div>
    `);
    marker.addTo(waypointLayer!);
  });
}

function drawRoute() {
  if (routeLayer && map) {
    map.removeLayer(routeLayer);
    routeLayer = null;
  }
  if (!flightPlan.value || flightPlan.value.waypoints.length < 2 || !map) return;

  const latlngs = flightPlan.value.waypoints.map(w => [w.lat, w.lng] as [number, number]);
  routeLayer = L.polyline(latlngs, {
    color: '#3b82f6',
    weight: 4,
    opacity: 0.85,
  }).addTo(map);
}

function drawRiskMarkers() {
  if (!riskLayer || !riskSummary.value) return;
  riskLayer.clearLayers();
  riskSummary.value.risks.forEach((risk) => {
    const color = riskItemColor(risk);
    const icon = L.divIcon({
      className: 'risk-marker',
      html: `<div style="background:${color};width:14px;height:14px;border-radius:50%;border:2px solid #fff;box-shadow:0 0 0 2px ${color}40"></div>`,
      iconSize: [14, 14],
      iconAnchor: [7, 7],
    });
    L.marker([risk.lat, risk.lng], { icon })
      .bindPopup(`
        <div style="min-width:220px">
          <b style="color:${color}">${riskTypeLabel(risk.type)} / ${risk.level.toUpperCase()}</b><br>
          ${risk.description}<br><br>
          <b>建议:</b> ${risk.suggestion}
        </div>
      `)
      .addTo(riskLayer);
  });
}

const terrainProfile = computed(() => {
  if (!flightPlan.value) return [];
  const waypoints = flightPlan.value.waypoints;
  return waypoints.map((wp) => {
    let nearestElev = 0;
    let minDist = Infinity;
    for (const tp of terrainData.value) {
      const d = (tp.lat - wp.lat) ** 2 + (tp.lng - wp.lng) ** 2;
      if (d < minDist) {
        minDist = d;
        nearestElev = tp.elevation;
      }
    }
    return {
      index: waypoints.indexOf(wp) + 1,
      altitude: wp.altitude,
      terrainElevation: nearestElev,
      clearance: wp.altitude - nearestElev,
    };
  });
});

const profileMaxAlt = computed(() => {
  if (terrainProfile.value.length === 0) return 200;
  const maxes = terrainProfile.value.map(p => Math.max(p.altitude, p.terrainElevation));
  return Math.max(...maxes) * 1.15;
});

const sortedRisks = computed(() => {
  const order: Record<string, number> = { critical: 0, high: 1, medium: 2, safe: 3 };
  return [...(riskSummary.value?.risks ?? [])].sort((a, b) => (order[a.level] ?? 9) - (order[b.level] ?? 9));
});

onMounted(async () => {
  const token = route.params.token as string;
  if (!token) {
    error.value = '无效的分享链接';
    loading.value = false;
    return;
  }

  const result = await store.loadSharePreview(token);
  if (!result) {
    error.value = '分享链接不存在或已过期';
    loading.value = false;
    return;
  }

  await nextTick();
  initMap();
  loading.value = false;
});

onUnmounted(() => {
  if (map) {
    map.remove();
    map = null;
  }
});
</script>

<template>
  <div class="min-h-screen bg-slate-950 text-slate-100">
    <!-- Header -->
    <header class="bg-slate-900 border-b border-slate-800 px-6 py-3 flex items-center justify-between sticky top-0 z-50">
      <div class="flex items-center gap-3">
        <h1 class="text-lg font-bold text-sky-400">
          🛸 航线任务摘要 · 远程评审
        </h1>
        <span
          v-if="riskSummary"
          class="text-xs px-2 py-0.5 rounded border font-semibold"
          :class="riskLevelColor(riskSummary.overallLevel)"
        >
          风险: {{ riskSummary.overallLevel.toUpperCase() }} · {{ riskSummary.overallScore.toFixed(0) }} 分
        </span>
      </div>
      <div class="text-xs text-slate-500 flex items-center gap-4">
        <span>🔗 分享链接</span>
        <span v-if="expiresAt">⏰ 有效期至 {{ formatDateTime(expiresAt) }}</span>
      </div>
    </header>

    <!-- Loading / Error -->
    <div v-if="loading" class="flex items-center justify-center h-[60vh]">
      <div class="text-center">
        <div class="text-4xl mb-4 animate-pulse">🛸</div>
        <div class="text-slate-400 text-sm">正在加载航线数据...</div>
      </div>
    </div>

    <div v-else-if="error" class="flex items-center justify-center h-[60vh]">
      <div class="text-center bg-slate-900 border border-red-800/40 rounded-xl p-8 max-w-md">
        <div class="text-4xl mb-4">⚠️</div>
        <div class="text-red-400 text-lg font-semibold mb-2">{{ error }}</div>
        <div class="text-slate-500 text-sm">请检查链接是否正确，或联系分享人重新生成。</div>
      </div>
    </div>

    <!-- Main Content -->
    <div v-else-if="flightPlan && riskSummary" class="p-6 max-w-[1600px] mx-auto">
      <!-- Overview Cards -->
      <section class="grid grid-cols-2 md:grid-cols-4 lg:grid-cols-6 gap-3 mb-6">
        <div class="bg-slate-900 border border-slate-800 rounded-lg p-4">
          <div class="text-xs text-slate-500 mb-1">任务名称</div>
          <div class="text-slate-100 font-semibold truncate" :title="flightPlan.name">
            {{ flightPlan.name }}
          </div>
        </div>
        <div class="bg-slate-900 border border-slate-800 rounded-lg p-4">
          <div class="text-xs text-slate-500 mb-1">总距离</div>
          <div class="text-sky-400 font-bold text-xl">
            {{ (flightPlan.totalDistance / 1000).toFixed(2) }}
            <span class="text-xs text-slate-500 font-normal">km</span>
          </div>
        </div>
        <div class="bg-slate-900 border border-slate-800 rounded-lg p-4">
          <div class="text-xs text-slate-500 mb-1">预计时间</div>
          <div class="text-sky-400 font-bold text-xl">{{ formatTime(flightPlan.estimatedTime) }}</div>
        </div>
        <div class="bg-slate-900 border border-slate-800 rounded-lg p-4">
          <div class="text-xs text-slate-500 mb-1">电量消耗</div>
          <div class="font-bold text-xl" :style="{ color: batteryColor(flightPlan.batteryUsage) }">
            {{ flightPlan.batteryUsage.toFixed(1) }}%
          </div>
        </div>
        <div class="bg-slate-900 border border-slate-800 rounded-lg p-4">
          <div class="text-xs text-slate-500 mb-1">航点数量</div>
          <div class="text-sky-400 font-bold text-xl">{{ flightPlan.waypoints.length }}</div>
        </div>
        <div class="bg-slate-900 border border-slate-800 rounded-lg p-4">
          <div class="text-xs text-slate-500 mb-1">规划算法</div>
          <div class="text-purple-400 font-bold text-xl uppercase">
            {{ flightPlan.algorithm ?? 'A*' }}
          </div>
        </div>
      </section>

      <!-- Map + Sidebar -->
      <section class="grid grid-cols-1 lg:grid-cols-3 gap-6 mb-6">
        <!-- Map -->
        <div class="lg:col-span-2 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden">
          <div class="px-4 py-3 border-b border-slate-800 flex items-center justify-between">
            <h2 class="font-semibold text-slate-200">🗺️ 航线地图</h2>
            <div class="flex items-center gap-3 text-xs">
              <span class="flex items-center gap-1"><span class="w-3 h-3 rounded-full bg-green-500 inline-block"></span>起点</span>
              <span class="flex items-center gap-1"><span class="w-3 h-3 rounded-full bg-blue-500 inline-block"></span>终点/航点</span>
              <span class="flex items-center gap-1"><span class="w-3 h-3 rounded-full bg-red-500 inline-block"></span>风险点</span>
              <span class="flex items-center gap-1"><span class="w-4 h-1 rounded bg-red-500/60 inline-block"></span>禁飞区</span>
            </div>
          </div>
          <div ref="mapContainer" class="h-[520px] w-full"></div>
        </div>

        <!-- Risk Summary Panel -->
        <div class="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden">
          <div class="px-4 py-3 border-b border-slate-800">
            <h2 class="font-semibold text-slate-200">⚠️ 风险评估总览</h2>
          </div>
          <div class="p-4 space-y-4">
            <!-- Overall Level -->
            <div class="text-center">
              <div
                class="inline-block w-24 h-24 rounded-full flex items-center justify-center text-white text-2xl font-bold shadow-lg"
                :class="riskLevelBadgeColor(riskSummary.overallLevel)"
              >
                {{ riskSummary.overallLevel === 'safe' ? '✓' : '!' }}
              </div>
              <div class="mt-2 text-lg font-bold"
                :class="{
                  'text-green-400': riskSummary.overallLevel === 'safe',
                  'text-yellow-400': riskSummary.overallLevel === 'medium',
                  'text-orange-400': riskSummary.overallLevel === 'high',
                  'text-red-400': riskSummary.overallLevel === 'critical',
                }"
              >
                {{ riskSummary.overallLevel === 'safe' ? '安全' :
                   riskSummary.overallLevel === 'medium' ? '中度风险' :
                   riskSummary.overallLevel === 'high' ? '高风险' : '严重风险' }}
              </div>
              <div class="text-xs text-slate-500 mt-1">风险分数: {{ riskSummary.overallScore.toFixed(0) }} / 100</div>
            </div>

            <!-- Score Bar -->
            <div>
              <div class="w-full bg-slate-800 rounded-full h-3 overflow-hidden">
                <div
                  class="h-full rounded-full transition-all"
                  :class="{
                    'bg-green-500': riskSummary.overallScore < 10,
                    'bg-yellow-500': riskSummary.overallScore >= 10 && riskSummary.overallScore < 30,
                    'bg-orange-500': riskSummary.overallScore >= 30 && riskSummary.overallScore < 60,
                    'bg-red-500': riskSummary.overallScore >= 60,
                  }"
                  :style="{ width: Math.min(100, riskSummary.overallScore) + '%' }"
                ></div>
              </div>
              <div class="flex justify-between text-[10px] text-slate-600 mt-1">
                <span>0 安全</span>
                <span>30</span>
                <span>60</span>
                <span>100 危险</span>
              </div>
            </div>

            <!-- Stats -->
            <div class="grid grid-cols-2 gap-2 text-xs">
              <div class="bg-slate-800 rounded p-2">
                <div class="text-slate-500">地形碰撞风险</div>
                <div class="font-bold text-lg"
                  :class="riskSummary.terrainCollisionCount > 0 ? 'text-orange-400' : 'text-green-400'">
                  {{ riskSummary.terrainCollisionCount }}
                </div>
              </div>
              <div class="bg-slate-800 rounded p-2">
                <div class="text-slate-500">禁飞区接近</div>
                <div class="font-bold text-lg"
                  :class="riskSummary.noFlyZoneProximityCount > 0 ? 'text-red-400' : 'text-green-400'">
                  {{ riskSummary.noFlyZoneProximityCount }}
                </div>
              </div>
              <div class="bg-slate-800 rounded p-2">
                <div class="text-slate-500">最大高度</div>
                <div class="font-bold text-lg text-sky-400">{{ riskSummary.maxAltitude.toFixed(0) }}m</div>
              </div>
              <div class="bg-slate-800 rounded p-2">
                <div class="text-slate-500">最小净空</div>
                <div class="font-bold text-lg"
                  :class="riskSummary.minClearance < 30 ? 'text-red-400' : 'text-green-400'">
                  {{ riskSummary.minClearance.toFixed(1) }}m
                </div>
              </div>
            </div>

            <!-- Battery Status -->
            <div class="bg-slate-800 rounded p-3">
              <div class="flex justify-between items-center mb-1">
                <span class="text-xs text-slate-400">🔋 电量状态</span>
                <span
                  class="text-xs px-2 py-0.5 rounded font-semibold"
                  :class="{
                    'bg-green-500/20 text-green-400': riskSummary.batteryStatus === 'safe',
                    'bg-yellow-500/20 text-yellow-400': riskSummary.batteryStatus === 'warning',
                    'bg-red-500/20 text-red-400': riskSummary.batteryStatus === 'danger',
                  }"
                >
                  {{ riskSummary.batteryStatus === 'safe' ? '充足' :
                     riskSummary.batteryStatus === 'warning' ? '注意' : '危险' }}
                </span>
              </div>
              <div class="w-full bg-slate-700 rounded-full h-2">
                <div
                  class="h-full rounded-full"
                  :style="{
                    width: flightPlan.batteryUsage + '%',
                    backgroundColor: batteryColor(flightPlan.batteryUsage),
                  }"
                ></div>
              </div>
              <div class="text-[10px] text-slate-500 mt-1 text-right">
                已用 {{ flightPlan.batteryUsage.toFixed(1) }}%
              </div>
            </div>

            <!-- Notes -->
            <div
              class="rounded-lg p-3 text-xs border"
              :class="{
                'bg-green-500/10 border-green-500/30 text-green-300': riskSummary.overallLevel === 'safe',
                'bg-yellow-500/10 border-yellow-500/30 text-yellow-300': riskSummary.overallLevel === 'medium',
                'bg-orange-500/10 border-orange-500/30 text-orange-300': riskSummary.overallLevel === 'high',
                'bg-red-500/10 border-red-500/30 text-red-300': riskSummary.overallLevel === 'critical',
              }"
            >
              💡 <strong>评审建议：</strong>{{ riskSummary.notes }}
            </div>
          </div>
        </div>
      </section>

      <!-- Terrain Profile -->
      <section class="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden mb-6">
        <div class="px-4 py-3 border-b border-slate-800">
          <h2 class="font-semibold text-slate-200">📊 地形剖面分析</h2>
        </div>
        <div class="p-4">
          <div class="relative h-[180px] bg-slate-950 rounded-lg border border-slate-800 overflow-hidden">
            <!-- SVG Terrain Chart -->
            <svg class="absolute inset-0 w-full h-full" preserveAspectRatio="none" viewBox="0 0 1000 180">
              <!-- Grid lines -->
              <line x1="0" y1="45" x2="1000" y2="45" stroke="#334155" stroke-width="0.5" stroke-dasharray="4,4"/>
              <line x1="0" y1="90" x2="1000" y2="90" stroke="#334155" stroke-width="0.5" stroke-dasharray="4,4"/>
              <line x1="0" y1="135" x2="1000" y2="135" stroke="#334155" stroke-width="0.5" stroke-dasharray="4,4"/>

              <!-- Terrain area -->
              <defs>
                <linearGradient id="terrainGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stop-color="#78716c" stop-opacity="0.8"/>
                  <stop offset="100%" stop-color="#44403c" stop-opacity="0.3"/>
                </linearGradient>
                <linearGradient id="flightGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stop-color="#0ea5e9" stop-opacity="0.5"/>
                  <stop offset="100%" stop-color="#0ea5e9" stop-opacity="0.05"/>
                </linearGradient>
              </defs>

              <!-- Terrain fill -->
              <path
                v-if="terrainProfile.length > 1"
                :d="(() => {
                  const n = terrainProfile.length;
                  let d = '';
                  terrainProfile.forEach((p, i) => {
                    const x = (i / (n - 1)) * 1000;
                    const y = 180 - (p.terrainElevation / profileMaxAlt) * 160 - 10;
                    d += (i === 0 ? 'M' : 'L') + x + ',' + y + ' ';
                  });
                  d += 'L1000,180 L0,180 Z';
                  return d;
                })()"
                fill="url(#terrainGrad)"
              />

              <!-- Terrain line -->
              <polyline
                v-if="terrainProfile.length > 1"
                :points="terrainProfile.map((p, i) => {
                  const n = terrainProfile.length;
                  const x = (i / (n - 1)) * 1000;
                  const y = 180 - (p.terrainElevation / profileMaxAlt) * 160 - 10;
                  return `${x},${y}`;
                }).join(' ')"
                fill="none"
                stroke="#a8a29e"
                stroke-width="2"
              />

              <!-- Flight altitude fill -->
              <path
                v-if="terrainProfile.length > 1"
                :d="(() => {
                  const n = terrainProfile.length;
                  let d = '';
                  terrainProfile.forEach((p, i) => {
                    const x = (i / (n - 1)) * 1000;
                    const y = 180 - (p.altitude / profileMaxAlt) * 160 - 10;
                    d += (i === 0 ? 'M' : 'L') + x + ',' + y + ' ';
                  });
                  d += 'L1000,180 L0,180 Z';
                  return d;
                })()"
                fill="url(#flightGrad)"
              />

              <!-- Flight line -->
              <polyline
                v-if="terrainProfile.length > 1"
                :points="terrainProfile.map((p, i) => {
                  const n = terrainProfile.length;
                  const x = (i / (n - 1)) * 1000;
                  const y = 180 - (p.altitude / profileMaxAlt) * 160 - 10;
                  return `${x},${y}`;
                }).join(' ')"
                fill="none"
                stroke="#38bdf8"
                stroke-width="3"
              />

              <!-- Waypoint dots -->
              <g v-for="(p, i) in terrainProfile" :key="i">
                <circle
                  :cx="terrainProfile.length > 1 ? (i / (terrainProfile.length - 1)) * 1000 : 500"
                  :cy="180 - (p.altitude / profileMaxAlt) * 160 - 10"
                  r="4"
                  fill="#38bdf8"
                  stroke="#fff"
                  stroke-width="1.5"
                />
                <!-- Danger marker for low clearance -->
                <circle
                  v-if="p.clearance < 30"
                  :cx="terrainProfile.length > 1 ? (i / (terrainProfile.length - 1)) * 1000 : 500"
                  :cy="180 - (p.altitude / profileMaxAlt) * 160 - 10"
                  r="8"
                  fill="none"
                  stroke="#ef4444"
                  stroke-width="2"
                  opacity="0.7"
                />
              </g>
            </svg>

            <!-- Y-axis labels -->
            <div class="absolute left-0 top-0 h-full flex flex-col justify-between py-2 pl-1 text-[10px] text-slate-500">
              <span>{{ profileMaxAlt.toFixed(0) }}m</span>
              <span>{{ (profileMaxAlt * 0.75).toFixed(0) }}m</span>
              <span>{{ (profileMaxAlt * 0.5).toFixed(0) }}m</span>
              <span>{{ (profileMaxAlt * 0.25).toFixed(0) }}m</span>
              <span>0m</span>
            </div>

            <!-- Legend -->
            <div class="absolute right-2 top-2 text-[10px] flex flex-col gap-1 bg-slate-900/80 rounded px-2 py-1">
              <span class="flex items-center gap-1"><span class="w-4 h-0.5 bg-sky-400 inline-block"></span>飞行高度</span>
              <span class="flex items-center gap-1"><span class="w-4 h-0.5 bg-stone-500 inline-block"></span>地形高度</span>
              <span class="flex items-center gap-1"><span class="w-3 h-3 rounded-full border-2 border-red-500 inline-block"></span>净空不足</span>
            </div>
          </div>

          <!-- Clearance Stats -->
          <div v-if="terrainProfile.length > 0" class="grid grid-cols-4 gap-2 mt-3 text-xs">
            <div class="bg-slate-800 rounded p-2 text-center">
              <div class="text-slate-500">平均飞行高度</div>
              <div class="font-bold text-sky-400">
                {{ (terrainProfile.reduce((s, p) => s + p.altitude, 0) / terrainProfile.length).toFixed(1) }}m
              </div>
            </div>
            <div class="bg-slate-800 rounded p-2 text-center">
              <div class="text-slate-500">平均地形高度</div>
              <div class="font-bold text-stone-400">
                {{ (terrainProfile.reduce((s, p) => s + p.terrainElevation, 0) / terrainProfile.length).toFixed(1) }}m
              </div>
            </div>
            <div class="bg-slate-800 rounded p-2 text-center">
              <div class="text-slate-500">最小净空</div>
              <div class="font-bold"
                :class="Math.min(...terrainProfile.map(p => p.clearance)) < 30 ? 'text-red-400' : 'text-green-400'">
                {{ Math.min(...terrainProfile.map(p => p.clearance)).toFixed(1) }}m
              </div>
            </div>
            <div class="bg-slate-800 rounded p-2 text-center">
              <div class="text-slate-500">平均净空</div>
              <div class="font-bold text-sky-400">
                {{ (terrainProfile.reduce((s, p) => s + p.clearance, 0) / terrainProfile.length).toFixed(1) }}m
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- Risk Details + Waypoints -->
      <section class="grid grid-cols-1 lg:grid-cols-2 gap-6 mb-6">
        <!-- Risk List -->
        <div class="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden">
          <div class="px-4 py-3 border-b border-slate-800 flex items-center justify-between">
            <h2 class="font-semibold text-slate-200">🔴 风险详情列表</h2>
            <span class="text-xs text-slate-500">共 {{ sortedRisks.length }} 项</span>
          </div>
          <div class="p-4 max-h-[500px] overflow-y-auto space-y-2">
            <div v-if="sortedRisks.length === 0" class="text-center py-12 text-slate-500">
              <div class="text-4xl mb-2">✅</div>
              <div>未检测到任何风险项</div>
            </div>
            <div
              v-for="(risk, idx) in sortedRisks"
              :key="idx"
              class="bg-slate-800/50 rounded-lg p-3 border-l-4 hover:bg-slate-800 transition"
              :style="{ borderColor: riskItemColor(risk) }"
            >
              <div class="flex items-start justify-between gap-2 mb-2">
                <div class="flex items-center gap-2">
                  <span
                    class="text-xs px-2 py-0.5 rounded font-semibold border"
                    :class="riskLevelColor(risk.level)"
                  >
                    {{ risk.level.toUpperCase() }}
                  </span>
                  <span class="text-xs text-slate-400">{{ riskTypeLabel(risk.type) }}</span>
                </div>
                <span class="text-[10px] text-slate-600">#{{ idx + 1 }}</span>
              </div>
              <div class="text-sm text-slate-200 mb-1">{{ risk.description }}</div>
              <div class="text-xs text-amber-400/90">
                💡 {{ risk.suggestion }}
              </div>
              <div class="mt-1 text-[10px] text-slate-600">
                坐标: ({{ risk.lat.toFixed(5) }}, {{ risk.lng.toFixed(5) }})
              </div>
            </div>
          </div>
        </div>

        <!-- Waypoints Table -->
        <div class="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden">
          <div class="px-4 py-3 border-b border-slate-800 flex items-center justify-between">
            <h2 class="font-semibold text-slate-200">📍 航点列表</h2>
            <span class="text-xs text-slate-500">共 {{ flightPlan.waypoints.length }} 个航点</span>
          </div>
          <div class="overflow-x-auto max-h-[500px] overflow-y-auto">
            <table class="w-full text-xs">
              <thead class="bg-slate-800/80 sticky top-0">
                <tr class="text-slate-400">
                  <th class="px-3 py-2 text-left font-medium">#</th>
                  <th class="px-3 py-2 text-left font-medium">纬度</th>
                  <th class="px-3 py-2 text-left font-medium">经度</th>
                  <th class="px-3 py-2 text-right font-medium">高度(m)</th>
                  <th class="px-3 py-2 text-right font-medium">速度(m/s)</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-800">
                <tr
                  v-for="(wp, idx) in flightPlan.waypoints"
                  :key="wp.id"
                  class="hover:bg-slate-800/40 transition"
                  :class="{
                    'bg-green-900/20': idx === 0,
                    'bg-blue-900/20': idx === flightPlan.waypoints.length - 1,
                  }"
                >
                  <td class="px-3 py-2">
                    <span class="font-bold"
                      :class="{
                        'text-green-400': idx === 0,
                        'text-blue-400': idx === flightPlan.waypoints.length - 1,
                        'text-slate-300': idx > 0 && idx < flightPlan.waypoints.length - 1,
                      }"
                    >
                      {{ idx === 0 ? '起' : idx === flightPlan.waypoints.length - 1 ? '终' : idx + 1 }}
                    </span>
                  </td>
                  <td class="px-3 py-2 text-slate-300 font-mono">{{ wp.lat.toFixed(6) }}</td>
                  <td class="px-3 py-2 text-slate-300 font-mono">{{ wp.lng.toFixed(6) }}</td>
                  <td class="px-3 py-2 text-right font-mono text-sky-400">{{ wp.altitude.toFixed(1) }}</td>
                  <td class="px-3 py-2 text-right font-mono text-slate-400">{{ wp.speed.toFixed(1) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <!-- Footer -->
      <footer class="text-center text-xs text-slate-600 pb-6 pt-2 border-t border-slate-800">
        <div>🛸 Drone 3D Route Planner · 任务摘要预览页 · 链接有效期 7 天</div>
        <div class="mt-1" v-if="flightPlan.createdAt">
          计划创建时间: {{ formatDateTime(flightPlan.createdAt) }}
        </div>
      </footer>
    </div>
  </div>
</template>

<style scoped>
:deep(.wp-tooltip-preview) {
  background: rgba(30, 41, 59, 0.92);
  color: #e2e8f0;
  border: 1px solid #475569;
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 4px;
  font-weight: 600;
}
</style>
