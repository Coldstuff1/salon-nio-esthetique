<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import BaseAlert from '@/components/ui/BaseAlert.vue'
import { useLocale, type BilingualText } from '@/i18n'

/** What an employee wants clients to know about booking with them; nothing when they wrote none. */
const props = defineProps<{ employeeName: string; disclaimer?: BilingualText | null }>()

const { t } = useI18n()
const { localize } = useLocale()
const text = computed(() => localize(props.disclaimer))
</script>

<template>
  <BaseAlert v-if="text">
    <p class="font-medium">{{ t('booking.disclaimerTitle', { name: employeeName }) }}</p>
    <p class="mt-1 wrap-anywhere whitespace-pre-line text-ink-muted">{{ text }}</p>
  </BaseAlert>
</template>
