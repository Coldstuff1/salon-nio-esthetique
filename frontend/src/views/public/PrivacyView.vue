<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import PageSection from '@/components/layout/PageSection.vue'
import en from '@/content/privacy/en'
import fr from '@/content/privacy/fr'
import { privacyOfficer, updated, type PrivacyPolicy } from '@/content/privacy/types'
import { useLocale } from '@/i18n'

/** The privacy policy. Its text is in `src/content/privacy`, so only this page loads it. */
const { t } = useI18n()
const { locale } = useLocale()

const policy = computed<PrivacyPolicy>(() => (locale.value === 'fr' ? fr : en))
const updatedOn = computed(() =>
  // a calendar day, not an instant: noon UTC is that same day here
  new Intl.DateTimeFormat(`${locale.value}-CA`, { dateStyle: 'long' }).format(new Date(`${updated}T12:00:00Z`)),
)
</script>

<template>
  <PageSection narrow>
    <article class="flex flex-col gap-12">
      <header class="flex flex-col gap-5">
        <h1 class="display-caps text-2xl sm:text-4xl">{{ t('pages.privacy') }}</h1>
        <p class="text-sm text-ink-muted">
          {{ t('privacy.updated') }} <time :datetime="updated">{{ updatedOn }}</time>
        </p>
        <p v-for="text in policy.intro" :key="text" class="text-lg">{{ text }}</p>
      </header>

      <nav aria-labelledby="privacy-contents" class="border border-line-soft bg-surface p-6">
        <h2 id="privacy-contents" class="label-caps mb-3 text-ink-muted">{{ policy.contents }}</h2>
        <ol class="grid gap-x-8 gap-y-1.5 sm:grid-cols-2">
          <li v-for="section in policy.sections" :key="section.id">
            <RouterLink :to="{ hash: `#${section.id}` }" class="link">{{ section.title }}</RouterLink>
          </li>
        </ol>
      </nav>

      <section
        v-for="section in policy.sections"
        :id="section.id"
        :key="section.id"
        :aria-labelledby="`${section.id}-title`"
        class="flex flex-col gap-4"
      >
        <h2 :id="`${section.id}-title`" class="text-3xl">{{ section.title }}</h2>
        <template v-for="(block, i) in section.blocks" :key="i">
          <p v-if="typeof block === 'string'">{{ block }}</p>
          <ul v-else-if="'list' in block" class="flex list-disc flex-col gap-1.5 pl-5 marker:text-accent">
            <li v-for="item in block.list" :key="item">{{ item }}</li>
          </ul>
          <dl v-else class="border-t border-line-soft">
            <div
              v-for="{ term, text } in block.terms"
              :key="term"
              class="grid gap-x-6 gap-y-1 border-b border-line-soft py-3 sm:grid-cols-[13rem_1fr]"
            >
              <dt class="font-medium">{{ term }}</dt>
              <dd class="text-ink-muted">{{ text }}</dd>
            </div>
          </dl>
        </template>
        <address
          v-if="section.id === 'contact'"
          class="flex flex-col gap-1 border border-line-soft bg-surface p-6 not-italic"
        >
          <span class="label-caps text-ink-muted">{{ policy.contact.title }}</span>
          <span class="font-medium">{{ privacyOfficer.name }}</span>
          <span>{{ policy.contact.role }}</span>
          <span>
            {{ policy.contact.email }}{{ locale === 'fr' ? ' :' : ':' }}
            <a :href="`mailto:${privacyOfficer.email}`" class="link break-all">{{ privacyOfficer.email }}</a>
          </span>
        </address>
      </section>
    </article>
  </PageSection>
</template>
