<script setup lang="ts">
import { ref } from 'vue';
import { useDroneStore } from '../store/drone';

const store = useDroneStore();
const showShareModal = ref(false);
const copySuccess = ref(false);

function formatTime(seconds: number): string {
  const m = Math.floor(seconds / 60);
  const s = Math.floor(seconds % 60);
  return `${m}:${s.toString().padStart(2, '0')}`;
}

function batteryColor(pct: number): string {
  if (pct < 50) return '#22c55e';
  if (pct < 80) return '#eab308';
  return '#ef4444';
}

function handleExport() {
  const kml = store.exportPlan();
  if (!kml) return;
  const blob = new Blob([kml], { type: 'application/vnd.google-earth.kml+xml' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = 'flight-plan.kml';
  a.click();
  URL.revokeObjectURL(url);
}

async function handleShare() {
  const result = await store.generateShare();
  if (result) {
    showShareModal.value = true;
  }
}

function copyLink() {
  if (!store.shareUrl) return;
  navigator.clipboard.writeText(store.shareUrl).then(() => {
    copySuccess.value = true;
    setTimeout(() => (copySuccess.value = false), 2000);
  });
}

function formatExpireDate(ts: number): string {
  const d = new Date(ts);
  const pad = (n: number) => n.toString().padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function openShare() {
  if (!store.shareUrl) return;
  window.open(store.shareUrl, '_blank');
}
</script>

<template>
  <div class="bg-slate-800 rounded-lg p-4 space-y-3">
    <h3 class="text-sm font-bold text-slate-200 border-b border-slate-700 pb-2">
      飞行统计
    </h3>

    <div class="grid grid-cols-2 gap-2 text-xs">
      <div class="bg-slate-900 rounded p-2">
        <div class="text-slate-400">总距离</div>
        <div class="text-lg font-bold text-sky-400">
          {{ (store.totalDistance / 1000).toFixed(2) }}
          <span class="text-xs text-slate-500">km</span>
        </div>
      </div>
      <div class="bg-slate-900 rounded p-2">
        <div class="text-slate-400">预计时间</div>
        <div class="text-lg font-bold text-sky-400">
          {{ formatTime(store.estimatedTime) }}
        </div>
      </div>
      <div class="bg-slate-900 rounded p-2">
        <div class="text-slate-400">电量消耗</div>
        <div class="text-lg font-bold" :style="{ color: batteryColor(store.batteryPercent) }">
          {{ store.batteryPercent.toFixed(1) }}%
        </div>
        <div class="w-full bg-slate-700 rounded-full h-1.5 mt-1">
          <div
            class="h-1.5 rounded-full transition-all"
            :style="{ width: store.batteryPercent + '%', backgroundColor: batteryColor(store.batteryPercent) }"
          />
        </div>
      </div>
      <div class="bg-slate-900 rounded p-2">
        <div class="text-slate-400">航点数量</div>
        <div class="text-lg font-bold text-sky-400">{{ store.waypoints.length }}</div>
      </div>
      <div class="bg-slate-900 rounded p-2">
        <div class="text-slate-400">最大高度</div>
        <div class="text-lg font-bold text-sky-400">
          {{ store.waypoints.length > 0 ? Math.max(...store.waypoints.map((w) => w.altitude)) : 0 }}
          <span class="text-xs text-slate-500">m</span>
        </div>
      </div>
      <div class="bg-slate-900 rounded p-2">
        <div class="text-slate-400">算法</div>
        <div class="text-lg font-bold text-purple-400 uppercase">
          {{ store.selectedAlgorithm }}
        </div>
      </div>
    </div>

    <div class="border-t border-slate-700 pt-2">
      <h4 class="text-xs text-slate-400 mb-1">无人机配置</h4>
      <div class="grid grid-cols-3 gap-1 text-[10px] text-slate-500">
        <div>最大高度: {{ store.droneConfig.maxAltitude }}m</div>
        <div>最大速度: {{ store.droneConfig.maxSpeed }}m/s</div>
        <div>电池: {{ store.droneConfig.batteryCapacity }}mAh</div>
      </div>
    </div>

    <button
      @click="handleExport"
      :disabled="!store.currentPlan"
      class="w-full py-2 rounded text-xs font-medium bg-indigo-700 text-white hover:bg-indigo-600 disabled:opacity-40 disabled:cursor-not-allowed transition"
    >
      导出 KML
    </button>

    <button
      @click="handleShare"
      :disabled="store.shareLoading || store.waypoints.length < 2"
      class="w-full py-2 rounded text-xs font-medium bg-sky-700 text-white hover:bg-sky-600 disabled:opacity-40 disabled:cursor-not-allowed transition"
    >
      {{ store.shareLoading ? '生成中...' : '🔗 生成分享链接' }}
    </button>
  </div>

  <!-- Share Modal -->
  <div
    v-if="showShareModal"
    class="fixed inset-0 z-[2000] flex items-center justify-center bg-black/60 backdrop-blur-sm"
    @click.self="showShareModal = false"
  >
    <div class="bg-slate-900 border border-slate-700 rounded-xl shadow-2xl p-6 w-[480px] max-w-[90vw]">
      <div class="flex items-center justify-between mb-4">
        <h3 class="text-lg font-bold text-sky-400">🛸 航线分享预览</h3>
        <button
          @click="showShareModal = false"
          class="text-slate-400 hover:text-slate-200 text-xl leading-none"
        >
          ✕
        </button>
      </div>

      <div v-if="store.sharePreview" class="space-y-4">
        <div class="bg-slate-800 rounded-lg p-3 space-y-2">
          <div class="flex justify-between text-xs">
            <span class="text-slate-400">任务名称</span>
            <span class="text-slate-200 font-medium">{{ store.sharePreview.flightPlan.name }}</span>
          </div>
          <div class="flex justify-between text-xs">
            <span class="text-slate-400">航点数</span>
            <span class="text-slate-200">{{ store.sharePreview.flightPlan.waypoints.length }}</span>
          </div>
          <div class="flex justify-between text-xs">
            <span class="text-slate-400">总体风险</span>
            <span
              class="font-bold"
              :class="{
                'text-green-400': store.sharePreview.riskSummary.overallLevel === 'safe',
                'text-yellow-400': store.sharePreview.riskSummary.overallLevel === 'medium',
                'text-orange-400': store.sharePreview.riskSummary.overallLevel === 'high',
                'text-red-400': store.sharePreview.riskSummary.overallLevel === 'critical',
              }"
            >
              {{ store.sharePreview.riskSummary.overallLevel.toUpperCase() }}
              ({{ store.sharePreview.riskSummary.overallScore.toFixed(0) }} 分)
            </span>
          </div>
          <div v-if="store.sharePreview.riskSummary.notes" class="text-[11px] text-slate-400 pt-1 border-t border-slate-700">
            💡 {{ store.sharePreview.riskSummary.notes }}
          </div>
        </div>

        <div class="bg-slate-800 rounded-lg p-3">
          <div class="text-xs text-slate-400 mb-2">分享链接</div>
          <div class="flex gap-2">
            <input
              :value="store.shareUrl"
              readonly
              class="flex-1 bg-slate-900 border border-slate-600 rounded px-2 py-1.5 text-xs text-slate-200 focus:outline-none"
            />
            <button
              @click="copyLink"
              class="px-3 py-1.5 rounded text-xs font-medium bg-sky-600 text-white hover:bg-sky-500 transition"
            >
              {{ copySuccess ? '✓ 已复制' : '复制' }}
            </button>
          </div>
          <div v-if="store.shareExpiresAt" class="mt-2 text-[11px] text-slate-500">
            ⏰ 链接有效期至 {{ formatExpireDate(store.shareExpiresAt) }}（7天）
          </div>
        </div>

        <div class="flex gap-2">
          <button
            @click="openShare"
            class="flex-1 py-2 rounded text-xs font-medium bg-green-700 text-white hover:bg-green-600 transition"
          >
            📋 打开预览页
          </button>
          <button
            @click="showShareModal = false"
            class="flex-1 py-2 rounded text-xs font-medium bg-slate-700 text-white hover:bg-slate-600 transition"
          >
            关闭
          </button>
        </div>
      </div>
    </div>
  </div>
</template>
