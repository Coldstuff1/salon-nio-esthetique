<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { api, type Schemas } from '@/api/http'
import { problemFields, problemMessage } from '@/api/problem'
import PageSection from '@/components/layout/PageSection.vue'
import BaseAlert from '@/components/ui/BaseAlert.vue'
import BaseBadge from '@/components/ui/BaseBadge.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import BaseCheckbox from '@/components/ui/BaseCheckbox.vue'
import BaseDialog from '@/components/ui/BaseDialog.vue'
import BaseInput from '@/components/ui/BaseInput.vue'
import BaseTextarea from '@/components/ui/BaseTextarea.vue'
import RequestState from '@/components/ui/RequestState.vue'
import { useRequest } from '@/composables/useRequest'
import { useLocale } from '@/i18n'
import { fromInputs, toInputs } from '@/utils/catalog'

/** The homepage's summary, and its "Our treatments" cards: their text in both languages, their order, and which ones show. */
type HomeCard = Schemas['HomeCard']

const { t } = useI18n()
const { localize } = useLocale()

const {
  data: homePage,
  loading: summaryLoading,
  error: summaryError,
  reload: reloadSummary,
} = useRequest(() => api.GET('/api/public/home-page'))
const summaryOpen = ref(false)
const summaryForm = ref(toInputs())
const summaryInvalid = ref<string[]>([])
const summaryFormError = ref<string>()
const summarySaving = ref(false)

function openSummary() {
  summaryForm.value = toInputs(homePage.value?.summary)
  summaryInvalid.value = []
  summaryFormError.value = undefined
  summaryOpen.value = true
}

async function saveSummary() {
  summarySaving.value = true
  summaryInvalid.value = []
  summaryFormError.value = undefined
  try {
    const {
      data,
      error: problem,
      response,
    } = await api.PUT('/api/admin/home-page', {
      body: { summary: fromInputs(summaryForm.value) ?? { en: '' } },
    })
    if (data) {
      homePage.value = data
      summaryOpen.value = false
    } else {
      summaryInvalid.value = problemFields(problem)
      if (!summaryInvalid.value.length) summaryFormError.value = problemMessage(problem, response)
    }
  } catch (e) {
    summaryFormError.value = problemMessage(e)
  } finally {
    summarySaving.value = false
  }
}

const { data: cards, loading, error, reload } = useRequest(() => api.GET('/api/admin/home-cards'))
const listError = ref<string>()

const dialogOpen = ref(false)
const editing = ref<HomeCard>()
const form = ref({ title: toInputs(), text: toInputs(), visible: true })
const invalid = ref<string[]>([])
const formError = ref<string>()
const saving = ref(false)

function open(card?: HomeCard) {
  editing.value = card
  form.value = { title: toInputs(card?.title), text: toInputs(card?.text), visible: card?.visible ?? true }
  invalid.value = []
  formError.value = undefined
  dialogOpen.value = true
}

async function save() {
  saving.value = true
  invalid.value = []
  formError.value = undefined
  const body = {
    title: fromInputs(form.value.title) ?? { en: '' },
    text: fromInputs(form.value.text) ?? { en: '' },
    visible: form.value.visible,
  }
  try {
    const {
      data,
      error: problem,
      response,
    } = editing.value
      ? await api.PUT('/api/admin/home-cards/{id}', { params: { path: { id: editing.value.id } }, body })
      : await api.POST('/api/admin/home-cards', { body })
    if (data) {
      dialogOpen.value = false
      await reload()
    } else {
      invalid.value = problemFields(problem)
      if (!invalid.value.length) formError.value = problemMessage(problem, response)
    }
  } catch (e) {
    formError.value = problemMessage(e)
  } finally {
    saving.value = false
  }
}

const toggling = ref<string>()
async function toggle(card: HomeCard) {
  toggling.value = card.id
  listError.value = undefined
  try {
    const {
      data,
      error: problem,
      response,
    } = await api.PUT('/api/admin/home-cards/{id}', {
      params: { path: { id: card.id } },
      body: { title: card.title, text: card.text, visible: !card.visible },
    })
    if (data) await reload()
    else listError.value = problemMessage(problem, response)
  } catch (e) {
    listError.value = problemMessage(e)
  } finally {
    toggling.value = undefined
  }
}

const moving = ref(false)
const moveButtonId = (card: HomeCard, step: -1 | 1) => `move-${step < 0 ? 'up' : 'down'}-${card.id}`

async function move(index: number, step: -1 | 1) {
  const card = cards.value?.[index]
  if (!card || !cards.value || moving.value) return
  const ids = cards.value.map((c) => c.id)
  ids.splice(index, 1)
  ids.splice(index + step, 0, card.id)
  moving.value = true
  listError.value = undefined
  try {
    const { data, error: problem, response } = await api.PUT('/api/admin/home-cards/order', { body: { ids } })
    if (data) {
      cards.value = data
      // moving the row drops the focus; keep it on the card, on the other button once it reaches an end
      await nextTick()
      const buttons = [step, -step as -1 | 1].map(
        (s) => document.getElementById(moveButtonId(card, s)) as HTMLButtonElement | null,
      )
      buttons.find((button) => button && !button.disabled)?.focus()
    } else {
      // someone else added or deleted a card: show the current ones
      await reload()
      listError.value = problemMessage(problem, response)
    }
  } catch (e) {
    listError.value = problemMessage(e)
  } finally {
    moving.value = false
  }
}

const deleteOpen = ref(false)
const deleting = ref<HomeCard>()
const deleteBusy = ref(false)
const deleteError = ref<string>()

function askDelete(card: HomeCard) {
  deleting.value = card
  deleteError.value = undefined
  deleteOpen.value = true
}

async function confirmDelete() {
  if (!deleting.value) return
  deleteBusy.value = true
  deleteError.value = undefined
  try {
    const { error: problem, response } = await api.DELETE('/api/admin/home-cards/{id}', {
      params: { path: { id: deleting.value.id } },
    })
    // already gone is what was asked for
    if (response.ok || response.status === 404) {
      deleteOpen.value = false
      await reload()
    } else {
      deleteError.value = problemMessage(problem, response)
    }
  } catch (e) {
    deleteError.value = problemMessage(e)
  } finally {
    deleteBusy.value = false
  }
}
</script>

<template>
  <PageSection>
    <div class="flex flex-col gap-8">
      <p class="max-w-2xl text-ink-muted">{{ t('admin.home.intro') }}</p>

      <div class="flex flex-wrap items-start justify-between gap-4">
        <div class="flex max-w-2xl flex-col gap-2">
          <h2 class="display-caps text-2xl">{{ t('admin.home.summary') }}</h2>
          <p class="text-ink-muted">{{ t('admin.home.summaryIntro') }}</p>
        </div>
        <BaseButton v-if="homePage" variant="outline" :aria-label="t('admin.home.editSummary')" @click="openSummary">
          {{ t('admin.edit') }}
        </BaseButton>
      </div>
      <RequestState :loading="summaryLoading && !homePage" :error="summaryError" @retry="reloadSummary">
        <p
          v-if="homePage"
          class="border border-line-soft bg-surface p-4 text-sm wrap-break-word whitespace-pre-line"
          >{{ localize(homePage.summary) }}</p
        >
      </RequestState>

      <div class="flex flex-wrap items-start justify-between gap-4">
        <div class="flex max-w-2xl flex-col gap-2">
          <h2 class="display-caps text-2xl">{{ t('admin.home.cards') }}</h2>
          <p class="text-ink-muted">{{ t('admin.home.cardsIntro') }}</p>
        </div>
        <BaseButton @click="open()">+ {{ t('admin.home.add') }}</BaseButton>
      </div>
      <BaseAlert v-if="listError" tone="danger">{{ listError }}</BaseAlert>

      <RequestState
        :loading="loading && !cards"
        :error="error"
        :empty="cards?.length === 0"
        :empty-text="t('admin.home.empty')"
        @retry="reload"
      >
        <div class="relative overflow-x-auto border border-line-soft bg-surface">
          <table class="w-full min-w-[48rem] text-left text-sm">
            <thead class="label-caps border-b border-line-soft text-ink-muted">
              <tr>
                <th class="px-4 py-3 font-medium">{{ t('admin.home.order') }}</th>
                <th class="px-4 py-3 font-medium">{{ t('admin.home.card') }}</th>
                <th class="px-4 py-3 font-medium">{{ t('admin.status') }}</th>
                <th class="px-4 py-3">
                  <span class="sr-only">{{ t('admin.actions') }}</span>
                </th>
              </tr>
            </thead>
            <tbody class="divide-y divide-line-soft">
              <tr v-for="(card, index) in cards" :key="card.id" :class="{ 'text-ink-muted': !card.visible }">
                <td class="px-4 py-3 align-top">
                  <div class="flex gap-1">
                    <BaseButton
                      :id="moveButtonId(card, -1)"
                      variant="outline"
                      size="sm"
                      :disabled="index === 0"
                      :aria-label="t('admin.home.moveUp', { title: localize(card.title) })"
                      @click="move(index, -1)"
                    >
                      <span aria-hidden="true">↑</span>
                    </BaseButton>
                    <BaseButton
                      :id="moveButtonId(card, 1)"
                      variant="outline"
                      size="sm"
                      :disabled="index === cards!.length - 1"
                      :aria-label="t('admin.home.moveDown', { title: localize(card.title) })"
                      @click="move(index, 1)"
                    >
                      <span aria-hidden="true">↓</span>
                    </BaseButton>
                  </div>
                </td>
                <td class="max-w-md px-4 py-3 align-top wrap-break-word">
                  <p class="font-medium">{{ localize(card.title) }}</p>
                  <p class="line-clamp-2 text-ink-muted">{{ localize(card.text) }}</p>
                </td>
                <td class="px-4 py-3 align-top">
                  <BaseBadge :tone="card.visible ? 'success' : 'neutral'">
                    {{ card.visible ? t('admin.home.visible') : t('admin.home.hidden') }}
                  </BaseBadge>
                </td>
                <td class="px-4 py-3 align-top">
                  <div class="flex justify-end gap-2">
                    <BaseButton variant="outline" size="sm" @click="open(card)">{{ t('admin.edit') }}</BaseButton>
                    <BaseButton variant="ghost" size="sm" :loading="toggling === card.id" @click="toggle(card)">
                      {{ card.visible ? t('admin.home.hide') : t('admin.home.show') }}
                    </BaseButton>
                    <BaseButton variant="ghost" size="sm" @click="askDelete(card)">
                      {{ t('admin.home.delete') }}
                    </BaseButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </RequestState>
    </div>

    <BaseDialog v-model:open="summaryOpen" :title="t('admin.home.editSummary')">
      <form id="home-summary-form" class="flex flex-col gap-5" @submit.prevent="saveSummary">
        <BaseTextarea
          v-model="summaryForm.en"
          :label="t('admin.inEnglish', { label: t('admin.home.summary') })"
          :error="summaryInvalid.includes('summary.en') ? t('admin.home.textInvalid') : undefined"
          required
          maxlength="500"
        />
        <BaseTextarea
          v-model="summaryForm.fr"
          :label="t('admin.inFrench', { label: t('admin.home.summary') })"
          :hint="t('admin.frenchHint')"
          :error="summaryInvalid.includes('summary.fr') ? t('admin.home.textInvalid') : undefined"
          maxlength="500"
        />
        <BaseAlert v-if="summaryFormError" tone="danger">{{ summaryFormError }}</BaseAlert>
      </form>
      <template #actions>
        <BaseButton variant="outline" @click="summaryOpen = false">{{ t('common.cancel') }}</BaseButton>
        <BaseButton
          type="submit"
          form="home-summary-form"
          :loading="summarySaving"
          :disabled="!summaryForm.en.trim()"
        >
          {{ t('common.save') }}
        </BaseButton>
      </template>
    </BaseDialog>

    <BaseDialog v-model:open="dialogOpen" :title="editing ? t('admin.home.edit') : t('admin.home.add')">
      <form id="home-card-form" class="flex flex-col gap-5" @submit.prevent="save">
        <BaseInput
          v-model="form.title.en"
          :label="t('admin.inEnglish', { label: t('admin.home.title') })"
          :error="invalid.includes('title.en') ? t('admin.home.titleInvalid') : undefined"
          required
          maxlength="120"
        />
        <BaseInput
          v-model="form.title.fr"
          :label="t('admin.inFrench', { label: t('admin.home.title') })"
          :hint="t('admin.frenchHint')"
          :error="invalid.includes('title.fr') ? t('admin.home.titleInvalid') : undefined"
          maxlength="120"
        />
        <BaseTextarea
          v-model="form.text.en"
          :label="t('admin.inEnglish', { label: t('admin.home.text') })"
          :error="invalid.includes('text.en') ? t('admin.home.textInvalid') : undefined"
          required
          maxlength="500"
        />
        <BaseTextarea
          v-model="form.text.fr"
          :label="t('admin.inFrench', { label: t('admin.home.text') })"
          :hint="t('admin.frenchHint')"
          :error="invalid.includes('text.fr') ? t('admin.home.textInvalid') : undefined"
          maxlength="500"
        />
        <BaseCheckbox v-model="form.visible" :label="t('admin.home.visibleLabel')" />
        <BaseAlert v-if="formError" tone="danger">{{ formError }}</BaseAlert>
      </form>
      <template #actions>
        <BaseButton variant="outline" @click="dialogOpen = false">{{ t('common.cancel') }}</BaseButton>
        <BaseButton
          type="submit"
          form="home-card-form"
          :loading="saving"
          :disabled="!form.title.en.trim() || !form.text.en.trim()"
        >
          {{ t('common.save') }}
        </BaseButton>
      </template>
    </BaseDialog>

    <BaseDialog v-model:open="deleteOpen" :title="t('admin.home.deleteTitle')">
      <div class="flex flex-col gap-5">
        <p class="wrap-break-word">{{ t('admin.home.deleteText', { title: deleting && localize(deleting.title) }) }}</p>
        <BaseAlert v-if="deleteError" tone="danger">{{ deleteError }}</BaseAlert>
      </div>
      <template #actions>
        <BaseButton variant="outline" @click="deleteOpen = false">{{ t('common.cancel') }}</BaseButton>
        <BaseButton :loading="deleteBusy" @click="confirmDelete">{{ t('admin.home.delete') }}</BaseButton>
      </template>
    </BaseDialog>
  </PageSection>
</template>
