<script setup lang="ts">
import { ref, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink, useRoute } from 'vue-router'
import { useAuth } from '@/auth/keycloak'
import BrandLogo from '@/components/brand/BrandLogo.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import { useFitsInline } from '@/composables/useFitsInline'
import { useNavLinks } from '@/router/nav'
import LocaleSwitch from './LocaleSwitch.vue'
import NotificationBell from './NotificationBell.vue'
import ReportBugDialog from './ReportBugDialog.vue'
import ThemeToggle from './ThemeToggle.vue'

const { authenticated, username, login, logout } = useAuth()
const { t, locale } = useI18n()
const links = useNavLinks()

// the links go in the drawer whenever they don't fit next to the logo and the actions
const row = useTemplateRef('row')
const linksFit = useFitsInline(row, [locale, links, authenticated, username])

const menuOpen = ref(false)
const route = useRoute()
watch(() => route.fullPath, () => (menuOpen.value = false))

const reportOpen = ref(false)
function openReport() {
  menuOpen.value = false
  reportOpen.value = true
}
</script>

<template>
  <header class="sticky top-0 z-20 border-b border-line-soft bg-paper/90 backdrop-blur-sm">
    <!-- as wide as the page's content, growing up to the full window when the links need it -->
    <div
      ref="row"
      class="mx-auto flex w-fit max-w-full min-w-[min(100%,64rem)] items-center justify-between gap-3 px-4 py-4 max-[22rem]:gap-0 max-[22rem]:px-2 sm:px-6"
    >
      <RouterLink :to="{ name: 'home' }" class="shrink-0" :aria-label="t('nav.home')">
        <BrandLogo variant="wordmark" />
      </RouterLink>

      <nav v-if="linksFit" class="label-caps flex items-center gap-5 whitespace-nowrap" :aria-label="t('nav.menu')">
        <template v-for="link in links" :key="link.label">
          <BaseButton v-if="link.primary" :to="link.to" size="sm">{{ t(link.label) }}</BaseButton>
          <RouterLink v-else :to="link.to" class="nav-link">{{ t(link.label) }}</RouterLink>
        </template>
      </nav>

      <div class="flex shrink-0 items-center gap-1 whitespace-nowrap max-[22rem]:gap-0 sm:gap-3">
        <NotificationBell v-if="authenticated" />
        <LocaleSwitch />
        <ThemeToggle />
        <!-- the drawer has these on small screens -->
        <div class="items-center gap-3" :class="linksFit ? 'flex' : 'hidden md:flex'">
          <template v-if="authenticated">
            <span class="hidden max-w-40 truncate text-sm text-ink-muted min-[108rem]:inline">{{ username }}</span>
            <BaseButton
              variant="ghost"
              size="sm"
              :aria-label="t('bugReport.open')"
              :title="t('bugReport.open')"
              @click="openReport"
            >
              <svg viewBox="0 0 20 20" class="size-4" aria-hidden="true">
                <path
                  d="M5 17V3.5h9.5l-2 3.5 2 3.5H5"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.25"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
              </svg>
              <span class="hidden min-[108rem]:inline">{{ t('bugReport.open') }}</span>
            </BaseButton>
            <BaseButton variant="outline" size="sm" @click="logout">{{ t('auth.logout') }}</BaseButton>
          </template>
          <BaseButton v-else size="sm" variant="outline" @click="login()">{{ t('auth.login') }}</BaseButton>
        </div>
        <button
          v-if="!linksFit"
          type="button"
          class="p-2 text-ink transition-colors hover:text-accent"
          :aria-label="t('nav.menu')"
          :aria-expanded="menuOpen"
          aria-controls="mobile-menu"
          @click="menuOpen = !menuOpen"
        >
          <svg viewBox="0 0 20 20" class="size-5" aria-hidden="true">
            <path
              :d="menuOpen ? 'M5 5l10 10M15 5 5 15' : 'M3 6h14M3 10h14M3 14h14'"
              stroke="currentColor"
              stroke-width="1.25"
              stroke-linecap="round"
            />
          </svg>
        </button>
      </div>
    </div>

    <nav
      v-show="menuOpen && !linksFit"
      id="mobile-menu"
      class="label-caps border-t border-line-soft bg-paper"
      :aria-label="t('nav.menu')"
    >
      <div class="page-container flex flex-col gap-1 py-4">
        <template v-for="link in links" :key="link.label">
          <BaseButton v-if="link.primary" :to="link.to" class="mt-3">{{ t(link.label) }}</BaseButton>
          <RouterLink v-else :to="link.to" class="nav-link py-3">{{ t(link.label) }}</RouterLink>
        </template>
        <BaseButton v-if="authenticated" variant="ghost" class="mt-2 md:hidden" @click="openReport">
          {{ t('bugReport.open') }}
        </BaseButton>
        <BaseButton v-if="authenticated" variant="outline" class="mt-2 md:hidden" @click="logout">
          {{ t('auth.logout') }}
        </BaseButton>
        <BaseButton v-else variant="outline" class="mt-2 md:hidden" @click="login()">
          {{ t('auth.login') }}
        </BaseButton>
      </div>
    </nav>

    <ReportBugDialog v-if="authenticated" v-model:open="reportOpen" />
  </header>
</template>

<style scoped>
@reference '@/assets/main.css';

.nav-link {
  @apply text-ink-muted transition-colors hover:text-ink;
}

/* the current page, or any page inside the current area */
.nav-link.router-link-active {
  @apply text-accent;
}
</style>
