<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { api, type Schemas } from '@/api/http'
import { problemMessage } from '@/api/problem'
import PageSection from '@/components/layout/PageSection.vue'
import BaseAlert from '@/components/ui/BaseAlert.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import BaseInput from '@/components/ui/BaseInput.vue'
import BaseSelect from '@/components/ui/BaseSelect.vue'
import RequestState from '@/components/ui/RequestState.vue'
import { fieldClasses } from '@/components/ui/fieldClasses'
import { useRequest } from '@/composables/useRequest'
import { useLocale } from '@/i18n'
import { formatWeekday } from '@/utils/format'

/**
 * The employee's usual week: one or more time ranges per day (e.g. around a lunch break), saved all at once.
 * Clients can only book inside these hours; time off removes days from them. How far ahead they can book,
 * the notice they must give and the cooldown after each booking are each saved on their own.
 */
interface Window {
  key: number
  startTime: string
  endTime: string
}

const { t } = useI18n()
const { locale } = useLocale()

const { data: profile, loading, error, reload } = useRequest(() => api.GET('/api/staff/me'))

/** How many days ahead clients can book; 0 stands for the salon's default. */
const horizon = ref(0)
const savedHorizon = ref(0)
const horizonDirty = computed(() => horizon.value !== savedHorizon.value)
function resetHorizon(p: Schemas['StaffProfile']) {
  horizon.value = savedHorizon.value = p.bookingHorizonDays ?? 0
}
const horizonOptions = computed(() => {
  const options = [
    { value: 0, label: t('staff.horizon.default', { days: profile.value?.defaultBookingHorizonDays }) },
    { value: 7, label: t('staff.horizon.weeks', 1) },
    { value: 14, label: t('staff.horizon.weeks', 2) },
    { value: 30, label: t('staff.horizon.months', 1) },
    { value: 60, label: t('staff.horizon.months', 2) },
    { value: 90, label: t('staff.horizon.months', 3) },
    { value: 180, label: t('staff.horizon.months', 6) },
    { value: 365, label: t('staff.horizon.months', 12) },
  ]
  // a limit set through the API may not be one of these
  if (!options.some((o) => o.value === savedHorizon.value)) {
    options.push({ value: savedHorizon.value, label: t('staff.horizon.days', savedHorizon.value) })
  }
  return options
})

const savingHorizon = ref(false)
const horizonNotice = ref<{ tone: 'success' | 'danger'; text: string }>()
async function saveHorizon() {
  savingHorizon.value = true
  horizonNotice.value = undefined
  try {
    const {
      data,
      error: problem,
      response,
    } = await api.PUT('/api/staff/me/booking-horizon', { body: { days: horizon.value || null } })
    if (data) {
      // not `profile`: that would reset hours being edited
      resetHorizon(data)
      horizonNotice.value = { tone: 'success', text: t('staff.horizon.saved') }
    } else {
      horizonNotice.value = { tone: 'danger', text: problemMessage(problem, response) }
    }
  } catch (e) {
    horizonNotice.value = { tone: 'danger', text: problemMessage(e) }
  } finally {
    savingHorizon.value = false
  }
}

const MAX_NOTICE_HOURS = 72
/** How many hours before the start clients must book; an emptied number field gives ''. */
const noticeHours = ref<number | string>(0)
const savedNoticeHours = ref(0)
const noticeHoursDirty = computed(() => noticeHours.value !== savedNoticeHours.value)
const noticeHoursError = computed(() => {
  const hours = noticeHours.value
  const valid =
    typeof hours === 'number' && Number.isInteger(hours) && hours >= 0 && hours <= MAX_NOTICE_HOURS
  return valid ? undefined : t('staff.notice.invalid', { max: MAX_NOTICE_HOURS })
})
function resetNoticeHours(p: Schemas['StaffProfile']) {
  noticeHours.value = savedNoticeHours.value = p.bookingNoticeHours
}

const savingNoticeHours = ref(false)
const noticeHoursResult = ref<{ tone: 'success' | 'danger'; text: string }>()
async function saveNoticeHours() {
  if (noticeHoursError.value) return
  savingNoticeHours.value = true
  noticeHoursResult.value = undefined
  try {
    const {
      data,
      error: problem,
      response,
    } = await api.PUT('/api/staff/me/booking-notice', { body: { hours: Number(noticeHours.value) } })
    if (data) {
      // not `profile`: that would reset hours being edited
      resetNoticeHours(data)
      noticeHoursResult.value = { tone: 'success', text: t('staff.notice.saved') }
    } else {
      noticeHoursResult.value = { tone: 'danger', text: problemMessage(problem, response) }
    }
  } catch (e) {
    noticeHoursResult.value = { tone: 'danger', text: problemMessage(e) }
  } finally {
    savingNoticeHours.value = false
  }
}

const MAX_COOLDOWN_MINUTES = 240
/** How many minutes clients must leave free after each booking; an emptied number field gives ''. */
const cooldown = ref<number | string>(0)
const savedCooldown = ref(0)
const cooldownDirty = computed(() => cooldown.value !== savedCooldown.value)
const cooldownError = computed(() => {
  const minutes = cooldown.value
  const valid =
    typeof minutes === 'number' && Number.isInteger(minutes) && minutes >= 0 && minutes <= MAX_COOLDOWN_MINUTES
  return valid ? undefined : t('staff.cooldown.invalid', { max: MAX_COOLDOWN_MINUTES })
})
function resetCooldown(p: Schemas['StaffProfile']) {
  cooldown.value = savedCooldown.value = p.bookingCooldownMinutes
}

const savingCooldown = ref(false)
const cooldownResult = ref<{ tone: 'success' | 'danger'; text: string }>()
async function saveCooldown() {
  if (cooldownError.value) return
  savingCooldown.value = true
  cooldownResult.value = undefined
  try {
    const {
      data,
      error: problem,
      response,
    } = await api.PUT('/api/staff/me/booking-cooldown', { body: { minutes: Number(cooldown.value) } })
    if (data) {
      // not `profile`: that would reset hours being edited
      resetCooldown(data)
      cooldownResult.value = { tone: 'success', text: t('staff.cooldown.saved') }
    } else {
      cooldownResult.value = { tone: 'danger', text: problemMessage(problem, response) }
    }
  } catch (e) {
    cooldownResult.value = { tone: 'danger', text: problemMessage(e) }
  } finally {
    savingCooldown.value = false
  }
}

const days = [1, 2, 3, 4, 5, 6, 7]
let nextKey = 0
const week = ref<Record<number, Window[]>>({})
const saved = ref('')

const snapshot = () =>
  JSON.stringify(days.map((d) => (week.value[d] ?? []).map((w) => [w.startTime, w.endTime])))

watch(profile, (p) => {
  // saving the hours shouldn't drop a limit, notice or cooldown entered but not saved yet
  if (p && !horizonDirty.value) resetHorizon(p)
  if (p && !noticeHoursDirty.value) resetNoticeHours(p)
  if (p && !cooldownDirty.value) resetCooldown(p)
  const next: Record<number, Window[]> = {}
  for (const window of p?.availability ?? []) {
    ;(next[window.dayOfWeek] ??= []).push({
      key: nextKey++,
      startTime: window.startTime.slice(0, 5),
      endTime: window.endTime.slice(0, 5),
    })
  }
  week.value = next
  saved.value = snapshot()
})

function add(day: number) {
  const windows = (week.value[day] ??= [])
  const last = windows.at(-1)
  // a new range starts where the last one ended, or a typical morning
  windows.push({ key: nextKey++, startTime: last?.endTime ?? '09:00', endTime: last ? '' : '17:00' })
}
function remove(day: number, key: number) {
  week.value[day] = (week.value[day] ?? []).filter((w) => w.key !== key)
}
function copyToWeekdays(from: number) {
  for (const day of [1, 2, 3, 4, 5]) {
    if (day !== from) week.value[day] = (week.value[from] ?? []).map((w) => ({ ...w, key: nextKey++ }))
  }
}

/** Per range: why it can't be saved, if anything. */
const problems = computed(() => {
  const found: Record<number, string> = {}
  for (const day of days) {
    const windows = [...(week.value[day] ?? [])].sort((a, b) => a.startTime.localeCompare(b.startTime))
    windows.forEach((w, i) => {
      if (!w.startTime || !w.endTime) found[w.key] = t('staff.hours.missingTime')
      else if (w.startTime >= w.endTime) found[w.key] = t('staff.hours.endBeforeStart')
      else if (i > 0 && w.startTime < windows[i - 1]!.endTime) found[w.key] = t('staff.hours.overlap')
    })
  }
  return found
})
const dirty = computed(() => snapshot() !== saved.value)

const saving = ref(false)
const notice = ref<{ tone: 'success' | 'danger'; text: string }>()
async function save() {
  saving.value = true
  notice.value = undefined
  try {
    const body = days.flatMap((dayOfWeek) =>
      (week.value[dayOfWeek] ?? []).map((w) => ({ dayOfWeek, startTime: w.startTime, endTime: w.endTime })),
    )
    const { data, error: problem, response } = await api.PUT('/api/staff/me/availability', { body })
    if (data) {
      profile.value = data
      notice.value = { tone: 'success', text: t('staff.hours.saved') }
    } else {
      notice.value = { tone: 'danger', text: problemMessage(problem, response) }
    }
  } catch (e) {
    notice.value = { tone: 'danger', text: problemMessage(e) }
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <PageSection>
    <RequestState :loading="loading" :error="error" @retry="reload">
      <div class="flex max-w-3xl flex-col gap-8">
        <p class="text-ink-muted">{{ t('staff.hours.intro') }}</p>

        <ul class="flex flex-col divide-y divide-line-soft border-y border-line-soft">
          <li v-for="day in days" :key="day" class="grid gap-3 py-5 sm:grid-cols-[9rem_1fr]">
            <div class="flex items-baseline justify-between gap-3 sm:flex-col sm:justify-start">
              <span class="display-caps text-lg">{{ formatWeekday(day, locale) }}</span>
              <span v-if="!week[day]?.length" class="text-sm text-ink-muted">{{
                t('staff.hours.closed')
              }}</span>
            </div>
            <div class="flex flex-col gap-3">
              <div v-for="window in week[day]" :key="window.key" class="flex flex-col gap-1">
                <div class="flex flex-wrap items-center gap-2">
                  <input
                    v-model="window.startTime"
                    type="time"
                    step="900"
                    :aria-label="t('staff.hours.start', { day: formatWeekday(day, locale) })"
                    :class="[fieldClasses(problems[window.key]), '!w-40']"
                  />
                  <span class="text-ink-muted">–</span>
                  <input
                    v-model="window.endTime"
                    type="time"
                    step="900"
                    :aria-label="t('staff.hours.end', { day: formatWeekday(day, locale) })"
                    :class="[fieldClasses(problems[window.key]), '!w-40']"
                  />
                  <BaseButton variant="ghost" size="sm" @click="remove(day, window.key)">
                    {{ t('staff.hours.remove') }}
                  </BaseButton>
                </div>
                <p v-if="problems[window.key]" class="text-sm text-danger">{{ problems[window.key] }}</p>
              </div>
              <div class="flex flex-wrap gap-2">
                <BaseButton variant="outline" size="sm" @click="add(day)"
                  >+ {{ t('staff.hours.add') }}</BaseButton
                >
                <BaseButton
                  v-if="day <= 5 && week[day]?.length"
                  variant="ghost"
                  size="sm"
                  @click="copyToWeekdays(day)"
                >
                  {{ t('staff.hours.copyToWeekdays') }}
                </BaseButton>
              </div>
            </div>
          </li>
        </ul>

        <BaseAlert v-if="notice" :tone="notice.tone">{{ notice.text }}</BaseAlert>
        <div class="flex items-center gap-4">
          <BaseButton :loading="saving" :disabled="!dirty || Object.keys(problems).length > 0" @click="save">
            {{ t('common.save') }}
          </BaseButton>
          <span v-if="dirty" class="text-sm text-ink-muted">{{ t('staff.unsaved') }}</span>
        </div>

        <form
          class="flex flex-col gap-5 border-t border-line-soft pt-8"
          @submit.prevent="saveHorizon"
        >
          <BaseSelect
            v-model="horizon"
            :label="t('staff.horizon.label')"
            :hint="t('staff.horizon.hint')"
            :options="horizonOptions"
            :disabled="savingHorizon"
          />
          <BaseAlert v-if="horizonNotice" :tone="horizonNotice.tone">{{ horizonNotice.text }}</BaseAlert>
          <div class="flex items-center gap-4">
            <BaseButton type="submit" :loading="savingHorizon" :disabled="!horizonDirty">
              {{ t('common.save') }}
            </BaseButton>
            <span v-if="horizonDirty" class="text-sm text-ink-muted">{{ t('staff.unsaved') }}</span>
          </div>
        </form>

        <form
          class="flex flex-col gap-5 border-t border-line-soft pt-8"
          novalidate
          @submit.prevent="saveNoticeHours"
        >
          <BaseInput
            v-model="noticeHours"
            type="number"
            inputmode="numeric"
            :min="0"
            :max="MAX_NOTICE_HOURS"
            :step="1"
            :label="t('staff.notice.label')"
            :hint="t('staff.notice.hint')"
            :error="noticeHoursError"
            :disabled="savingNoticeHours"
          />
          <BaseAlert v-if="noticeHoursResult" :tone="noticeHoursResult.tone">{{
            noticeHoursResult.text
          }}</BaseAlert>
          <div class="flex items-center gap-4">
            <BaseButton
              type="submit"
              :loading="savingNoticeHours"
              :disabled="!noticeHoursDirty || !!noticeHoursError"
            >
              {{ t('common.save') }}
            </BaseButton>
            <span v-if="noticeHoursDirty" class="text-sm text-ink-muted">{{ t('staff.unsaved') }}</span>
          </div>
        </form>

        <form
          class="flex flex-col gap-5 border-t border-line-soft pt-8"
          novalidate
          @submit.prevent="saveCooldown"
        >
          <BaseInput
            v-model="cooldown"
            type="number"
            inputmode="numeric"
            :min="0"
            :max="MAX_COOLDOWN_MINUTES"
            :step="1"
            :label="t('staff.cooldown.label')"
            :hint="t('staff.cooldown.hint')"
            :error="cooldownError"
            :disabled="savingCooldown"
          />
          <BaseAlert v-if="cooldownResult" :tone="cooldownResult.tone">{{
            cooldownResult.text
          }}</BaseAlert>
          <div class="flex items-center gap-4">
            <BaseButton
              type="submit"
              :loading="savingCooldown"
              :disabled="!cooldownDirty || !!cooldownError"
            >
              {{ t('common.save') }}
            </BaseButton>
            <span v-if="cooldownDirty" class="text-sm text-ink-muted">{{ t('staff.unsaved') }}</span>
          </div>
        </form>
      </div>
    </RequestState>
  </PageSection>
</template>
