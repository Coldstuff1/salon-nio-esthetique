<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { api } from '@/api/http'
import { useLocale } from '@/i18n'
import { byName, groupByCategory } from '@/utils/catalog'
import { formatPriceRange } from '@/utils/format'
import BrandLogo from '@/components/brand/BrandLogo.vue'
import MarqueeTicker from '@/components/brand/MarqueeTicker.vue'
import PriceList from '@/components/brand/PriceList.vue'
import PriceRow from '@/components/brand/PriceRow.vue'
import PriceSection from '@/components/brand/PriceSection.vue'
import ScriptTitle from '@/components/brand/ScriptTitle.vue'
import PageSection from '@/components/layout/PageSection.vue'
import EmployeeCard from '@/components/public/EmployeeCard.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import BaseCard from '@/components/ui/BaseCard.vue'
import { useRequest } from '@/composables/useRequest'

const { t } = useI18n()
const { locale, localize } = useLocale()

// the paragraph under the title, edited by admins; the built-in text only stands in when it can't be loaded
const { data: homePage, error: homePageError } = useRequest(() => api.GET('/api/public/home-page'))
const summary = computed(() => localize(homePage.value?.summary) ?? (homePageError.value ? t('welcome.intro') : null))

// the treatment families the salon presents itself with, edited by admins; the live list and prices are below
const { data: cards } = useRequest(() => api.GET('/api/public/home-cards'))
const { data: services } = useRequest(() => api.GET('/api/public/services'))
const { data: employees } = useRequest(() => api.GET('/api/public/employees'))

// only what can actually be booked makes the price list
const priceGroups = computed(() =>
  groupByCategory(
    byName(services.value ?? [], localize).filter((s) => s.minPriceCents != null && s.maxPriceCents != null),
    (s) => localize(s.category),
  ),
)
const teaser = computed(() => (employees.value ?? []).slice(0, 3))

function scrollToPrices() {
  document.getElementById('prix')?.scrollIntoView({ behavior: 'smooth' })
}
</script>

<template>
  <div>
    <!-- hero -->
    <PageSection>
      <div class="grid items-center gap-12 md:grid-cols-[1.2fr_1fr] md:gap-16">
        <div class="flex flex-col items-center gap-7 text-center md:items-start md:text-left">
          <p class="label-caps text-accent">{{ t('welcome.eyebrow') }}</p>
          <ScriptTitle as="h1" :title="t('welcome.title')" :script="t('welcome.script')" />
          <!-- until the summary arrives, the built-in one holds its space without showing -->
          <p
            class="max-w-md text-lg wrap-break-word whitespace-pre-line text-ink-muted"
            :class="{ invisible: summary === null }"
            >{{ summary ?? t('welcome.intro') }}</p
          >
          <div class="flex flex-wrap justify-center gap-3 md:justify-start">
            <BaseButton :to="{ name: 'booking' }">{{ t('welcome.book') }}</BaseButton>
            <BaseButton v-if="priceGroups.length" variant="outline" @click="scrollToPrices">
              {{ t('welcome.seePrices') }}
            </BaseButton>
          </div>
        </div>
        <BrandLogo class="mx-auto w-56 sm:w-64 md:w-72" />
      </div>
    </PageSection>

    <!-- treatments; without cards (admins hid them all) there's nothing to introduce -->
    <PageSection v-if="cards?.length !== 0" tone="soft">
      <div class="mb-14 text-center">
        <ScriptTitle :title="t('welcome.servicesTitle')" :script="t('welcome.servicesScript')" />
      </div>
      <!-- three to a row, an incomplete row centered -->
      <div v-if="cards" class="flex flex-wrap justify-center gap-6">
        <BaseCard
          v-for="(card, index) in cards"
          :key="card.id"
          class="flex w-full flex-col gap-4 md:w-[calc((100%-3rem)/3)]"
        >
          <span class="font-display text-3xl text-blush">{{ String(index + 1).padStart(2, '0') }}</span>
          <h3 class="display-caps text-2xl wrap-break-word">{{ localize(card.title) }}</h3>
          <p class="flex-1 wrap-break-word whitespace-pre-line text-ink-muted">{{ localize(card.text) }}</p>
        </BaseCard>
      </div>
      <div class="mt-12 text-center">
        <BaseButton :to="{ name: 'services' }" variant="outline">{{ t('welcome.allServices') }}</BaseButton>
      </div>
    </PageSection>

    <!-- price list, framed by the ticker like the Instagram post -->
    <section v-if="priceGroups.length" id="prix" class="scroll-mt-20 overflow-x-clip bg-paper py-10">
      <MarqueeTicker :items="[t('prices.ticker'), t('prices.ticker'), 'Salon Nio']" />
      <div class="page-container py-12">
        <PriceList>
          <PriceSection
            v-for="group in priceGroups"
            :key="group.category ?? ''"
            :title="group.category ?? t('services.otherCategory')"
          >
            <PriceRow
              v-for="service in group.items"
              :key="service.serviceTypeId"
              :name="localize(service.name)!"
              :price="
                (service.parentIds.length ? '+ ' : '') +
                formatPriceRange(service.minPriceCents!, service.maxPriceCents!, locale)
              "
            />
          </PriceSection>
        </PriceList>
      </div>
      <MarqueeTicker :items="[t('prices.ticker'), t('prices.ticker'), 'Salon Nio']" />
    </section>

    <!-- team -->
    <PageSection v-if="teaser.length" tone="soft">
      <div class="mb-14 text-center">
        <ScriptTitle :title="t('team.title')" :script="t('team.script')" />
      </div>
      <div class="grid grid-cols-[repeat(auto-fit,minmax(15rem,20rem))] justify-center gap-x-8 gap-y-14">
        <EmployeeCard v-for="employee in teaser" :key="employee.id" :employee="employee" />
      </div>
      <div v-if="(employees?.length ?? 0) > teaser.length" class="mt-12 text-center">
        <BaseButton :to="{ name: 'team' }" variant="outline">{{ t('welcome.allTeam') }}</BaseButton>
      </div>
    </PageSection>

    <!-- closing call to action -->
    <PageSection :tone="teaser.length ? 'paper' : 'soft'" narrow>
      <div class="flex flex-col items-center gap-6 text-center">
        <p class="font-script text-5xl text-accent md:text-6xl">
          {{ t('welcome.closingScript') }}
        </p>
        <p class="text-lg text-ink-muted">{{ t('welcome.closingText') }}</p>
        <BaseButton :to="{ name: 'booking' }">{{ t('welcome.book') }}</BaseButton>
      </div>
    </PageSection>
  </div>
</template>
