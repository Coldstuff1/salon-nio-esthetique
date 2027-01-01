<script setup lang="ts">
import { useId } from 'vue'
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
// unique per instance: a page can show the icon more than once
const gradientId = useId()
</script>

<template>
  <a
    href="https://www.instagram.com/salonnioesthetique/"
    target="_blank"
    rel="noopener"
    class="inline-block p-2 transition-opacity hover:opacity-75"
    :aria-label="t('brand.instagram')"
    :title="t('brand.instagram')"
  >
    <svg viewBox="0 0 24 24" class="block size-7" aria-hidden="true">
      <defs>
        <radialGradient :id="gradientId" gradientUnits="userSpaceOnUse" cx="7" cy="24" r="24">
          <stop offset="0.05" stop-color="#fd5" />
          <stop offset="0.35" stop-color="#ff543e" />
          <stop offset="0.6" stop-color="#c837ab" />
          <stop offset="1" stop-color="#7a3fe0" />
        </radialGradient>
      </defs>
      <g fill="none" :stroke="`url(#${gradientId})`" stroke-width="2">
        <rect x="2" y="2" width="20" height="20" rx="5.5" />
        <circle cx="12" cy="12" r="4.5" />
      </g>
      <circle cx="17.5" cy="6.5" r="1.3" :fill="`url(#${gradientId})`" />
    </svg>
  </a>
</template>
