import { nextTick, onBeforeUnmount, onMounted, ref, watch, type Ref, type WatchSource } from 'vue'

/**
 * Whether the optional part of `row` (shown while this is true) fits on one line. It is measured rather than
 * tied to a breakpoint, because the width depends on the language and on the visitor's roles.
 * Measures again when the window, the fonts or any of `sources` change.
 */
export function useFitsInline(row: Readonly<Ref<HTMLElement | null>>, sources: WatchSource[]) {
  const fits = ref(false)

  // showing it, measuring and hiding it again all happen before the browser paints, so nothing flickers
  async function measure() {
    fits.value = true
    await nextTick()
    if (row.value) fits.value = row.value.scrollWidth <= row.value.clientWidth
  }

  let observer: ResizeObserver | undefined
  onMounted(() => {
    // the parent, as the row's own width changes with the result
    observer = new ResizeObserver(measure)
    if (row.value?.parentElement) observer.observe(row.value.parentElement, { box: 'border-box' })
    document.fonts.addEventListener('loadingdone', measure)
  })
  onBeforeUnmount(() => {
    observer?.disconnect()
    document.fonts.removeEventListener('loadingdone', measure)
  })
  watch(sources, measure, { flush: 'post' })

  return fits
}
