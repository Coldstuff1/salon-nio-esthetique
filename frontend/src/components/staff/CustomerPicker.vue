<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { api, type Schemas } from '@/api/http'
import { problemMessage } from '@/api/problem'
import BaseAlert from '@/components/ui/BaseAlert.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import BaseInput from '@/components/ui/BaseInput.vue'

/** Who an employee is booking for: someone found among the salon's customers, or the details of someone new. */
defineProps<{ errors: { displayName?: string; phone?: string; email?: string } }>()
const customer = defineModel<Schemas['CustomerMatch']>('customer')
const entering = defineModel<boolean>('entering', { required: true })
const details = defineModel<{ displayName: string; phone: string; email: string }>('details', {
  required: true,
})

const { t } = useI18n()

const MIN_LENGTH = 3
const text = ref('')
const matches = ref<Schemas['CustomerMatch'][]>()
const searching = ref(false)
const error = ref<string>()
let request = 0
let timer: ReturnType<typeof setTimeout> | undefined

async function search() {
  const current = ++request
  error.value = undefined
  searching.value = true
  try {
    const {
      data,
      error: problem,
      response,
    } = await api.POST('/api/staff/me/customers/search', { body: { text: text.value.trim() } })
    if (current !== request) return // typed on meanwhile
    matches.value = data
    if (!data) error.value = problemMessage(problem, response)
  } catch (e) {
    if (current === request) error.value = problemMessage(e)
  } finally {
    if (current === request) searching.value = false
  }
}
watch(text, (value) => {
  clearTimeout(timer)
  request++
  matches.value = undefined
  searching.value = false
  error.value = undefined
  if (value.trim().length >= MIN_LENGTH) timer = setTimeout(search, 300)
})
onBeforeUnmount(() => clearTimeout(timer))

function enterNew() {
  // what was searched for is usually the name or number to enter
  const typed = text.value.trim()
  if (!details.value.displayName && !details.value.phone && !details.value.email) {
    const field = typed.includes('@') ? 'email' : /^[0-9+()\-. ]+$/.test(typed) ? 'phone' : 'displayName'
    details.value = { ...details.value, [field]: typed }
  }
  entering.value = true
}

defineExpose({
  /** Goes back to searching, for this text. */
  find(value: string) {
    entering.value = false
    text.value = value
  },
})
</script>

<template>
  <div v-if="customer" class="flex flex-wrap items-center justify-between gap-4 border border-line bg-surface p-4">
    <div class="flex min-w-0 flex-col">
      <span class="font-medium">{{ customer.displayName }}</span>
      <span class="text-sm break-words text-ink-muted">
        {{ [customer.phone, customer.email].filter(Boolean).join(' · ') }}
      </span>
    </div>
    <BaseButton variant="outline" size="sm" @click="customer = undefined">
      {{ t('staff.book.changeCustomer') }}
    </BaseButton>
  </div>

  <div v-else-if="entering" class="flex flex-col gap-5">
    <BaseInput
      v-model="details.displayName"
      :label="t('staff.book.name')"
      :error="errors.displayName"
      autocomplete="off"
      maxlength="120"
    />
    <BaseInput
      v-model="details.phone"
      type="tel"
      :label="t('booking.phone')"
      :error="errors.phone"
      autocomplete="off"
      maxlength="30"
    />
    <BaseInput
      v-model="details.email"
      type="email"
      :label="t('staff.book.email')"
      :hint="t('staff.book.emailHint')"
      :error="errors.email"
      autocomplete="off"
      maxlength="255"
    />
    <div>
      <BaseButton variant="ghost" size="sm" @click="entering = false">
        ← {{ t('staff.book.backToSearch') }}
      </BaseButton>
    </div>
  </div>

  <div v-else class="flex flex-col gap-4">
    <BaseInput
      v-model="text"
      type="search"
      :label="t('staff.book.search')"
      :hint="t('staff.book.searchHint')"
      autocomplete="off"
      maxlength="120"
    />
    <BaseAlert v-if="error" tone="danger">{{ error }}</BaseAlert>
    <p v-if="searching" class="text-sm text-ink-muted" role="status">{{ t('common.loading') }}</p>
    <p v-else-if="matches?.length === 0" class="text-sm text-ink-muted" role="status">
      {{ t('staff.book.noMatches') }}
    </p>
    <ul v-else-if="matches" class="flex flex-col gap-2">
      <li v-for="match in matches" :key="match.id">
        <button
          type="button"
          class="flex w-full flex-col border border-line-soft bg-surface px-4 py-3 text-left transition-colors hover:border-line"
          @click="customer = match"
        >
          <span>{{ match.displayName }}</span>
          <span class="text-sm break-words text-ink-muted">
            {{ [match.phone, match.email].filter(Boolean).join(' · ') }}
          </span>
        </button>
      </li>
    </ul>
    <div>
      <BaseButton variant="outline" size="sm" @click="enterNew">{{ t('staff.book.newCustomer') }}</BaseButton>
    </div>
  </div>
</template>
