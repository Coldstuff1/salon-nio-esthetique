<script setup lang="ts">
import { computed } from 'vue'

/**
 * "PRICE LIST / SALON NIO / PRICE LIST" stripe framing the price-list post. Scrolls slowly unless reduced motion.
 * `repeat` must make one half of the track at least as wide as the screen, or a gap shows before the loop restarts.
 */
const props = withDefaults(defineProps<{ items: string[]; repeat?: number }>(), { repeat: 12 })

const sequence = computed(() => Array.from({ length: props.repeat }, () => props.items).flat())
// tied to the length, so the speed stays the same whatever the repeat
const duration = computed(() => `${props.repeat * 13}s`)
</script>

<template>
  <div class="ticker overflow-hidden border-y border-line-soft bg-blush py-3 text-ink select-none" aria-hidden="true">
    <div class="track flex w-max" :style="{ animationDuration: duration }">
      <!-- two identical halves so the loop is seamless -->
      <div v-for="half in 2" :key="half" class="flex shrink-0">
        <span
          v-for="(item, index) in sequence"
          :key="index"
          class="font-sans text-sm font-semibold tracking-[0.1em] whitespace-nowrap uppercase"
        >
          {{ item }}<span class="px-3 font-normal">/</span>
        </span>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* here rather than in a Tailwind class: Vue renames scoped keyframes, and only follows the name inside this block */
.track {
  animation: marquee linear infinite;
}

.ticker:hover .track {
  animation-play-state: paused;
}

@media (prefers-reduced-motion: reduce) {
  .track {
    animation: none;
  }
}

@keyframes marquee {
  to {
    transform: translateX(-50%);
  }
}
</style>
