<script setup lang="ts">
import { computed, ref, shallowRef, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { api, type Schemas } from '@/api/http'
import { problemCode, problemFields, problemMessage } from '@/api/problem'
import QuoteSummary from '@/components/booking/QuoteSummary.vue'
import ServicePicker from '@/components/booking/ServicePicker.vue'
import SlotPicker from '@/components/booking/SlotPicker.vue'
import PageSection from '@/components/layout/PageSection.vue'
import CustomerPicker from '@/components/staff/CustomerPicker.vue'
import BaseAlert from '@/components/ui/BaseAlert.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import BaseTextarea from '@/components/ui/BaseTextarea.vue'
import RequestState from '@/components/ui/RequestState.vue'
import { useRequest } from '@/composables/useRequest'
import { withoutOrphans } from '@/utils/catalog'
import { salonDay, salonToday } from '@/utils/dates'
import { endOf, timeOffDuring, worksOn } from '@/utils/daysOff'

/**
 * An employee books their own time for a customer, e.g. over the phone (`?day=YYYY-MM-DD` opens that day).
 * Everything else stays out of the URL, which shouldn't hold a customer's details.
 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()

/** Employees aren't held to the horizon they set for clients; this only bounds the calendar. */
const HORIZON_DAYS = 365

/** The employee's own hours and time off, to point out their days off. */
const profile = shallowRef<Schemas['StaffProfile']>()
const {
  data: offerings,
  loading,
  error,
  reload,
} = useRequest<Schemas['EmployeeOfferings']>(async () => {
  const me = await api.GET('/api/staff/me')
  if (!me.data) return { error: me.error, response: me.response }
  profile.value = me.data
  return api.GET('/api/public/employees/{id}/offerings', { params: { path: { id: me.data.id } } })
})

const customer = shallowRef<Schemas['CustomerMatch']>()
const entering = ref(false)
const details = ref({ displayName: '', phone: '', email: '' })
const customerErrors = ref<{ displayName?: string; phone?: string; email?: string }>({})
const picker = useTemplateRef('picker')

const serviceIds = ref<string[]>([])
const products = ref<Schemas['ProductSelection'][]>([])
const requestedDay = route.query.day
const day = ref(
  typeof requestedDay === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(requestedDay) && requestedDay >= salonToday()
    ? requestedDay
    : undefined,
)
const startsAt = ref<string>()
const notes = ref('')
/** bumped to load the openings again */
const slotsVersion = ref(0)

function chooseServices(ids: string[]) {
  serviceIds.value = ids
  startsAt.value = undefined // another duration means other openings
}

// after a reload, keep only what's still offered and in stock
watch(offerings, (current) => {
  if (!current) return
  const offered = new Set(current.services.filter((s) => !s.outOfStock).map((s) => s.serviceTypeId))
  const kept = withoutOrphans(
    serviceIds.value.filter((id) => offered.has(id)),
    current.services,
  )
  if (kept.length !== serviceIds.value.length) chooseServices(kept)
  products.value = products.value
    .map((p) => ({
      ...p,
      quantity: Math.min(p.quantity, current.products.find((o) => o.productId === p.productId)?.inStock ?? 0),
    }))
    .filter((p) => p.quantity > 0)
})

// live price; ignores answers to selections that have since changed
const quote = shallowRef<Schemas['Quote']>()
const quoting = ref(false)
let quoteRequest = 0
watch([serviceIds, products], async () => {
  const request = ++quoteRequest
  const employeeId = offerings.value?.employee.id
  if (!employeeId || !serviceIds.value.length) {
    quote.value = undefined
    quoting.value = false
    return
  }
  quoting.value = true
  try {
    const { data } = await api.POST('/api/public/quote', {
      body: { employeeId, serviceIds: serviceIds.value, products: products.value },
    })
    if (request === quoteRequest) quote.value = data
  } catch {
    if (request === quoteRequest) quote.value = undefined
  } finally {
    if (request === quoteRequest) quoting.value = false
  }
})

const durationMinutes = computed(() =>
  (offerings.value?.services ?? [])
    .filter((s) => serviceIds.value.includes(s.serviceTypeId))
    .reduce((total, s) => total + s.durationMinutes, 0),
)
/** Why the chosen time is on the employee's days off, if it is. */
const dayOffWarnings = computed(() => {
  if (!startsAt.value || !profile.value) return []
  const warnings: string[] = []
  if (!worksOn(profile.value.availability, salonDay(startsAt.value))) warnings.push(t('staff.book.notWorkingWarning'))
  const off = timeOffDuring(profile.value.timeOff, startsAt.value, endOf(startsAt.value, durationMinutes.value))
  if (off) {
    warnings.push(
      off.reason ? t('staff.book.timeOffReasonWarning', { reason: off.reason }) : t('staff.book.timeOffWarning'),
    )
  }
  return warnings
})

const hasCustomer = computed(
  () => !!customer.value || (entering.value && !!details.value.displayName.trim() && !!details.value.phone.trim()),
)
const ready = computed(() => hasCustomer.value && serviceIds.value.length > 0 && !!startsAt.value)

const submitting = ref(false)
const submitError = ref<string>()

async function confirm() {
  if (!ready.value || !startsAt.value) return
  submitting.value = true
  submitError.value = undefined
  customerErrors.value = {}
  const email = details.value.email.trim()
  try {
    const {
      data,
      error: problem,
      response,
    } = await api.POST('/api/staff/me/bookings', {
      body: {
        customerId: customer.value?.id ?? null,
        newCustomer: customer.value
          ? undefined
          : {
              displayName: details.value.displayName.trim(),
              phone: details.value.phone.trim(),
              email: email || null,
            },
        startsAt: startsAt.value,
        serviceIds: serviceIds.value,
        products: products.value,
        notes: notes.value.trim() || null,
      },
    })
    if (data) {
      await router.push({ name: 'staff-schedule', query: { day: salonDay(data.startsAt) } })
      return
    }
    submitError.value = problemMessage(problem, response)
    const code = problemCode(problem)
    const fields = problemFields(problem)
    if (code === 'customer-exists') {
      picker.value?.find(email) // offers the one on file
    } else if (code === 'out-of-stock' || code === 'service-out-of-stock') {
      await reload()
    } else if (fields.some((f) => f.startsWith('newCustomer.'))) {
      customerErrors.value = {
        displayName: fields.includes('newCustomer.displayName') ? t('staff.book.nameInvalid') : undefined,
        phone: fields.includes('newCustomer.phone') ? t('booking.phoneInvalid') : undefined,
        email: fields.includes('newCustomer.email') ? t('staff.book.emailInvalid') : undefined,
      }
    } else if (
      ['slot-taken', 'outside-working-hours', 'daily-limit-reached', 'start-in-past'].includes(code ?? '')
    ) {
      startsAt.value = undefined
      if (code === 'outside-working-hours') await reload() // the hours changed meanwhile
      slotsVersion.value++
    }
  } catch (e) {
    submitError.value = problemMessage(e)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <PageSection>
    <div class="grid items-start gap-10 lg:grid-cols-[1fr_22rem]">
      <div class="flex flex-col gap-12">
        <section class="flex flex-col gap-6">
          <h2 class="display-caps text-2xl">{{ t('staff.book.customer') }}</h2>
          <CustomerPicker
            ref="picker"
            v-model:customer="customer"
            v-model:entering="entering"
            v-model:details="details"
            :errors="customerErrors"
          />
        </section>

        <section class="flex flex-col gap-6">
          <h2 class="display-caps text-2xl">{{ t('booking.steps.services') }}</h2>
          <RequestState
            :loading="loading && !offerings"
            :error="error"
            :empty="offerings?.services.length === 0"
            :empty-text="t('team.noOfferings')"
            @retry="reload"
          >
            <ServicePicker
              v-if="offerings"
              :offerings="offerings"
              :service-ids="serviceIds"
              :products="products"
              @update:service-ids="chooseServices"
              @update:products="products = $event"
            />
          </RequestState>
        </section>

        <section class="flex flex-col gap-6">
          <h2 class="display-caps text-2xl">{{ t('booking.steps.time') }}</h2>
          <SlotPicker
            v-if="offerings && serviceIds.length"
            :key="slotsVersion"
            staff
            :employee-id="offerings.employee.id"
            :service-ids="serviceIds"
            :horizon-days="HORIZON_DAYS"
            :time-off="profile?.timeOff"
            :weekly-hours="profile?.availability"
            :duration-minutes="durationMinutes"
            :day="day"
            :starts-at="startsAt"
            @update:day="((day = $event), (startsAt = undefined))"
            @update:starts-at="startsAt = $event"
          />
          <p v-else class="text-ink-muted">{{ t('staff.book.servicesFirst') }}</p>
        </section>

        <BaseTextarea v-model="notes" :label="t('booking.notes')" :hint="t('booking.notesHint')" maxlength="1000" />
      </div>

      <aside class="flex flex-col gap-4 lg:sticky lg:top-24">
        <QuoteSummary
          :title="t('staff.book.summary')"
          :quote="serviceIds.length ? quote : undefined"
          :starts-at="startsAt"
          :loading="quoting"
        />
        <BaseAlert v-if="dayOffWarnings.length" tone="danger">
          <p v-for="warning in dayOffWarnings" :key="warning">{{ warning }}</p>
        </BaseAlert>
        <BaseAlert v-if="submitError" tone="danger">{{ submitError }}</BaseAlert>
        <BaseButton :disabled="!ready" :loading="submitting" @click="confirm">{{ t('booking.confirm') }}</BaseButton>
        <p v-if="!ready" class="text-sm text-ink-muted">{{ t('staff.book.incomplete') }}</p>
      </aside>
    </div>
  </PageSection>
</template>
