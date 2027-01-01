<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import BaseTextarea from '@/components/ui/BaseTextarea.vue'
import { useLocale } from '@/i18n'

/**
 * Text written in English, French or both, edited in the site's current language: switching it shows the other
 * version, and the model keeps both. Put a `LocaleSwitch` within reach of it.
 */
const props = defineProps<{ label: string; hint?: string; error?: string }>()
const model = defineModel<{ en: string; fr: string }>({ required: true })

const { t } = useI18n()
const { locale } = useLocale()

const text = computed({
  get: () => model.value[locale.value],
  set: (value) => (model.value = { ...model.value, [locale.value]: value }),
})
const otherOnly = computed(
  () => !text.value.trim() && !!model.value[locale.value === 'fr' ? 'en' : 'fr'].trim(),
)
const fullHint = computed(
  () => [props.hint, otherOnly.value && t('locale.otherShown')].filter(Boolean).join(' ') || undefined,
)
</script>

<template>
  <BaseTextarea
    v-model="text"
    :label="t(locale === 'fr' ? 'admin.inFrench' : 'admin.inEnglish', { label })"
    :hint="fullHint"
    :error="error"
    :lang="locale"
  />
</template>
