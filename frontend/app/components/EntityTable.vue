<script setup lang="ts">
import type { Page } from '~/types/api'
import type { ColumnDef, EntityKey, Row } from '~/utils/entities'

// The board of the objects of one kind: a table with sorting, exact-match filters and
// pagination, the pass of the chosen object next to it, and the windows that create, update
// and delete an object. Filters, sorting, the page and the chosen object are kept in the address,
// so a reload or a link keeps them.
//
// A row created or updated a moment ago, by this or another user, stays lit in the tint of its
// change until the pointer or the focus comes to it; a deleted row stays in its place, struck
// through, for a few seconds before it leaves.
//
// Everyone sees every object, but an ordinary user may change and delete only own ones: on the
// objects of other users, Edit and Delete stay in their places, unavailable, and say why.
const props = defineProps<{ entity: EntityKey }>()
const { canModify, isMine, lockedReason } = useSession()

const route = useRoute()
const router = useRouter()
const def = entities[props.entity]
const filterColumns = def.columns.filter(column => column.filter)
const SIZES = [5, 10, 20, 50]

function queryString(key: string): string {
  const value = route.query[key]
  return typeof value === 'string' ? value : ''
}

function queryNumber(key: string, fallback: number): number {
  const value = Number(queryString(key))
  return Number.isInteger(value) && value >= 0 && queryString(key) !== '' ? value : fallback
}

const query = reactive({
  page: queryNumber('page', 1) - 1,
  size: SIZES.includes(queryNumber('size', 10)) ? queryNumber('size', 10) : 10,
  sort: def.columns.some(column => column.sort === queryString('sort')) ? queryString('sort') : 'id',
  order: queryString('order') === 'desc' ? 'desc' : 'asc' as 'asc' | 'desc',
})
const filters = reactive<Record<string, string>>(
  Object.fromEntries(filterColumns.map(column => [column.filter!, queryString(column.filter!)])),
)
// What is typed into the filter bar; it becomes the filter when the form is submitted.
const draft = reactive<Record<string, string>>({ ...filters })
const selectedId = ref<number | null>(queryNumber('select', 0) || null)

const hasFilters = computed(() => Object.values(filters).some(value => value !== ''))
const draftChanged = computed(() => Object.keys(draft).some(key => draft[key] !== filters[key]))

watch([query, filters, selectedId], () => {
  const next: Record<string, string> = {}
  if (query.page > 0) next.page = String(query.page + 1)
  if (query.size !== 10) next.size = String(query.size)
  if (query.sort !== 'id') next.sort = query.sort
  if (query.order !== 'asc') next.order = query.order
  for (const [key, value] of Object.entries(filters)) {
    if (value !== '') next[key] = value
  }
  if (selectedId.value !== null) next.select = String(selectedId.value)
  router.replace({ query: next })
})

// The page is loaded when the user opens it (paging, sorting, filtering); after that the store
// applies the changes to it without asking the server again.
const { list, rows: pageRows, loaded, failure, load: loadPage } = usePageList(def, () => ({
  page: query.page,
  size: query.size,
  sort: query.sort,
  order: query.order,
  filters: { ...filters },
}))

async function load() {
  const page = await loadPage()
  if (page && page.content.length === 0 && page.page > 0) {
    // The page asked for is past the last one, e.g. after the filters were changed.
    query.page = Math.max(page.totalPages - 1, 0)
  }
}

/** The page in the shape the server sends it, for the head, the pager and the empty state. */
const data = computed<Page<Row> | undefined>(() => (loaded.value
  ? {
      content: pageRows.value,
      page: list.query.page,
      size: list.query.size,
      totalElements: list.total,
      totalPages: Math.ceil(list.total / list.query.size),
    }
  : undefined))

function toggleSort(sort: string) {
  if (query.sort === sort) {
    query.order = query.order === 'asc' ? 'desc' : 'asc'
  }
  else {
    query.sort = sort
    query.order = 'asc'
  }
}

function applyFilters() {
  Object.assign(filters, draft)
  query.page = 0
}

/** A select applies its own value at once; what is typed into the text filters waits for Apply. */
function applyFilter(key: string) {
  filters[key] = draft[key]!
  query.page = 0
}

function resetFilters() {
  for (const key of Object.keys(draft)) {
    draft[key] = ''
  }
  applyFilters()
}

function text(column: ColumnDef, row: Row): string {
  const value = column.value(row)
  return value === null || value === '' ? '—' : String(value)
}

// Rows changed a moment ago, by this or another user.
interface Mark {
  kind: 'created' | 'updated'
  /** Labels of the columns whose value changed. */
  cells: Set<string>
}
interface Ghost {
  row: Row
  index: number
}
const marks = ref(new Map<number, Mark>())
const ghosts = ref(new Map<number, Ghost>())
const GHOST_TIME = 8000

// Changes made by the user here (paging, sorting, filtering) start from a clean board.
watch([query, filters], () => {
  marks.value = new Map()
  ghosts.value = new Map()
  load()
}, { immediate: true })

function noticed(id: number) {
  if (marks.value.has(id)) {
    const next = new Map(marks.value)
    next.delete(id)
    marks.value = next
  }
  if (ghosts.value.has(id)) {
    dropGhost(id)
  }
}

function dropGhost(id: number) {
  const next = new Map(ghosts.value)
  next.delete(id)
  ghosts.value = next
}

// The store reports what the last changes did to the page; the rows it names light up, and the
// deleted ones stay in place for a moment.
watch(() => list.report, (report) => {
  if (!report) {
    return
  }
  const nextGhosts = new Map(ghosts.value)
  for (const { row, index } of report.removed) {
    nextGhosts.set(row.id, { row, index })
    setTimeout(() => dropGhost(row.id), GHOST_TIME)
  }
  ghosts.value = nextGhosts

  const nextMarks = new Map(marks.value)
  for (const id of report.created) {
    nextMarks.set(id, { kind: 'created', cells: new Set() })
  }
  for (const [id, previous] of report.updated) {
    const row = pageRows.value.find(item => item.id === id)
    if (!row) {
      continue
    }
    const cells = def.columns.filter(column => text(column, previous) !== text(column, row)).map(column => column.label)
    // A row created a moment ago and then changed stays a created one.
    const mark = marks.value.get(id)
    nextMarks.set(id, { kind: mark?.kind ?? 'updated', cells: new Set([...(mark?.cells ?? []), ...cells]) })
  }
  marks.value = nextMarks
})

/** The rows of the page with the rows deleted a moment ago kept in their places. */
const rows = computed(() => {
  const items: { row: Row, ghost?: Ghost }[] = pageRows.value.map(row => ({ row }))
  for (const ghost of [...ghosts.value.values()].sort((a, b) => a.index - b.index)) {
    if (!items.some(item => item.row.id === ghost.row.id)) {
      items.splice(Math.min(ghost.index, items.length), 0, { row: ghost.row, ghost })
    }
  }
  return items
})

// The chosen object, shown as a pass next to the board. Without a choice it is the first row.
// It is asked for only when it is not on the page, e.g. when the address names another one, so
// the page is waited for first.
const shownId = computed(() => selectedId.value ?? pageRows.value[0]?.id ?? null)
const shown = useObject(props.entity, () => (loaded.value ? shownId.value : null))
const selected = computed(() => shown.row.value)
const selectedDeleted = computed(() => (shown.deletion.value ? deletionNote(shown.deletion.value) : ''))

function select(row: Row) {
  selectedId.value = row.id
}

// Under 1100px the pass is under the board. While it is out of sight, its stub at the bottom of
// the screen names the chosen object and leads to the pass.
const passElement = useTemplateRef<HTMLElement>('pass')
const passInView = ref(true)
let passObserver: IntersectionObserver | undefined

watch(passElement, (element) => {
  passObserver?.disconnect()
  passInView.value = true
  if (element) {
    // The bottom margin is the room the stub takes.
    passObserver = new IntersectionObserver(([entry]) => {
      passInView.value = entry!.isIntersecting
    }, { rootMargin: '0px 0px -80px 0px' })
    passObserver.observe(element)
  }
})
onBeforeUnmount(() => passObserver?.disconnect())

function showPass() {
  const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches
  passElement.value?.scrollIntoView({ behavior: reduced ? 'auto' : 'smooth', block: 'start' })
  passElement.value?.focus({ preventScroll: true })
}

// A click on a row shows the object in the pass; a double click opens the window that edits it,
// as the Edit link of the row does. Clicks on the links and buttons of the row do their own work.
function onRowClick(row: Row, event: MouseEvent) {
  // The end of a text selection is not a choice of the row.
  if ((event.target as HTMLElement).closest('a, button') || window.getSelection()?.toString()) {
    return
  }
  select(row)
}

function onRowDoubleClick(row: Row, event: MouseEvent) {
  if ((event.target as HTMLElement).closest('a, button:not(.row-select)')) {
    return
  }
  select(row)
  if (canModify(row)) {
    openForm(row)
  }
}

/** Keeps a double click from selecting the word under the pointer. */
function onRowMouseDown(event: MouseEvent) {
  if (event.detail > 1) {
    event.preventDefault()
  }
}

// Widths of the columns resized by the user, in pixels by column. They are kept in this browser
// only. The ID column keeps its width: the name column is pinned right after it.
const MIN_WIDTH = 48
const MAX_WIDTH = 960
const widthsKey = `column-widths:${def.key}`
const widths = ref<Record<string, number>>({})
/** Widths the columns had when their handles were last focused, for the screen readers. */
const measured = ref<Record<string, number>>({})

/** A sortable column is known by its sort parameter, which does not change with its label. */
function columnKey(column: ColumnDef): string {
  return column.sort ?? column.label
}

onMounted(() => {
  try {
    widths.value = JSON.parse(localStorage.getItem(widthsKey) ?? '{}')
  }
  catch {
    widths.value = {}
  }
})

function saveWidths() {
  try {
    localStorage.setItem(widthsKey, JSON.stringify(widths.value))
  }
  catch {
    // Without the storage the widths last until the page is left.
  }
}

function resizable(column: ColumnDef): boolean {
  return column !== def.columns[0]
}

function widthStyle(column: ColumnDef) {
  const width = widths.value[columnKey(column)]
  return width ? { '--column-width': `${width}px` } : undefined
}

function setWidth(column: ColumnDef, width: number) {
  widths.value = { ...widths.value, [columnKey(column)]: Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, Math.round(width))) }
}

function measure(column: ColumnDef, handle: HTMLElement) {
  const cell = handle.parentElement!
  measured.value = { ...measured.value, [columnKey(column)]: Math.round(cell.getBoundingClientRect().width) }
}

function shownWidth(column: ColumnDef): number | undefined {
  return widths.value[columnKey(column)] ?? measured.value[columnKey(column)]
}

function startResize(column: ColumnDef, event: PointerEvent) {
  const handle = event.currentTarget as HTMLElement
  const start = event.clientX
  const startWidth = handle.parentElement!.getBoundingClientRect().width
  handle.setPointerCapture(event.pointerId)
  const move = (moved: PointerEvent) => setWidth(column, startWidth + moved.clientX - start)
  const stop = () => {
    handle.removeEventListener('pointermove', move)
    handle.removeEventListener('pointerup', stop)
    handle.removeEventListener('pointercancel', stop)
    saveWidths()
  }
  handle.addEventListener('pointermove', move)
  handle.addEventListener('pointerup', stop)
  handle.addEventListener('pointercancel', stop)
}

function nudgeWidth(column: ColumnDef, delta: number, event: KeyboardEvent) {
  const cell = (event.currentTarget as HTMLElement).parentElement!
  setWidth(column, cell.getBoundingClientRect().width + delta)
  saveWidths()
}

function resetWidth(column: ColumnDef, event?: Event) {
  const { [columnKey(column)]: _, ...rest } = widths.value
  widths.value = rest
  saveWidths()
  if (event?.currentTarget instanceof HTMLElement) {
    // The width the column takes again is known once the table is laid out anew.
    const handle = event.currentTarget
    nextTick(() => measure(column, handle))
  }
}

const formRow = ref<Row | null>(null)
const formOpen = ref(false)
const deleteRow = ref<Row | null>(null)
const deleteOpen = ref(false)

function openForm(row: Row | null) {
  formRow.value = row
  formOpen.value = true
}

function openDelete(row: Row) {
  deleteRow.value = row
  deleteOpen.value = true
}

// The table follows the change event of the save, so nothing is loaded again here.
function onSaved(row: Row) {
  if (!formRow.value) {
    keepCreated(props.entity, row)
    selectedId.value = row.id
  }
}

const findId = ref('')
const findError = ref('')

function openById() {
  const id = findId.value.trim()
  if (!/^\d+$/.test(id) || Number(id) < 1) {
    findError.value = 'Enter a whole number greater than 0.'
    return
  }
  findError.value = ''
  navigateTo(`/${def.key}/${Number(id)}`)
}

const firstShown = computed(() => (data.value ? data.value.page * data.value.size + 1 : 0))
const lastShown = computed(() => (data.value ? data.value.page * data.value.size + data.value.content.length : 0))
</script>

<template>
  <section class="board-page">
    <header class="page-head">
      <h1>
        {{ def.plural }}
        <span
          v-if="data"
          class="page-head__count"
        >
          {{ data.totalElements }} {{ hasFilters ? (data.totalElements === 1 ? 'matches' : 'match') : 'in total' }}
        </span>
      </h1>
      <div class="page-head__actions">
        <form
          v-if="def.details"
          class="find"
          novalidate
          @submit.prevent="openById"
        >
          <label
            class="visually-hidden"
            :for="`${def.key}-find`"
          >{{ def.singular }} ID</label>
          <input
            :id="`${def.key}-find`"
            v-model="findId"
            class="input mono find__input"
            inputmode="numeric"
            placeholder="ID"
            autocomplete="off"
            :aria-invalid="findError !== ''"
            :aria-describedby="findError ? `${def.key}-find-error` : undefined"
          >
          <button class="button">
            Open by ID
          </button>
          <p
            v-if="findError"
            :id="`${def.key}-find-error`"
            class="find__error"
            role="alert"
          >
            {{ findError }}
          </p>
        </form>
        <button
          class="button button--primary"
          @click="openForm(null)"
        >
          New
        </button>
      </div>
    </header>

    <form
      v-if="filterColumns.length > 0"
      class="filters"
      aria-label="Filters"
      @submit.prevent="applyFilters"
    >
      <p class="filters__title">
        Exact match
      </p>
      <div class="filters__fields">
        <div
          v-for="column in filterColumns"
          :key="column.filter"
          class="filters__field"
        >
          <label
            class="visually-hidden"
            :for="`${def.key}-filter-${column.filter}`"
          >{{ column.label }}</label>
          <select
            v-if="column.options"
            :id="`${def.key}-filter-${column.filter}`"
            v-model="draft[column.filter!]"
            class="input"
            :class="{ 'is-set': filters[column.filter!] }"
            @change="applyFilter(column.filter!)"
          >
            <option value="">
              Any {{ column.label.toLowerCase() }}
            </option>
            <option
              v-for="option in column.options"
              :key="option"
              :value="option"
            >
              {{ formatEnum(option) }}
            </option>
          </select>
          <input
            v-else
            :id="`${def.key}-filter-${column.filter}`"
            v-model="draft[column.filter!]"
            class="input"
            :class="{ 'is-set': filters[column.filter!] }"
            :placeholder="column.label"
            autocomplete="off"
          >
        </div>
      </div>
      <div class="filters__actions">
        <button
          class="button"
          type="button"
          :disabled="!hasFilters && !draftChanged"
          @click="resetFilters"
        >
          Reset
        </button>
        <button
          class="button"
          :class="{ 'button--ready': draftChanged }"
          :disabled="!draftChanged"
        >
          Apply filters
        </button>
      </div>
    </form>

    <div
      class="board-layout"
      :class="{ 'board-layout--compact': def.columns.length <= 4 }"
    >
      <div class="board">
        <div class="board__scroll">
          <table class="table">
            <thead>
              <tr>
                <th
                  v-for="column in def.columns"
                  :key="column.label"
                  scope="col"
                  :class="{ 'num': column.numeric, 'sticky': column.sticky, 'fill': column.fill, 'is-sized': widths[columnKey(column)] }"
                  :style="widthStyle(column)"
                  :aria-sort="query.sort === column.sort ? (query.order === 'asc' ? 'ascending' : 'descending') : undefined"
                >
                  <button
                    v-if="column.sort"
                    class="sort"
                    :class="{ 'is-active': query.sort === column.sort }"
                    @click="toggleSort(column.sort)"
                  >
                    {{ column.label }}
                    <AppIcon :name="query.sort !== column.sort ? 'sort' : query.order === 'asc' ? 'sort-asc' : 'sort-desc'" />
                  </button>
                  <template v-else>
                    {{ column.label }}
                  </template>
                  <span
                    v-if="resizable(column)"
                    class="col-resize"
                    role="separator"
                    aria-orientation="vertical"
                    :aria-label="`Width of the ${column.label} column`"
                    :aria-valuemin="MIN_WIDTH"
                    :aria-valuemax="MAX_WIDTH"
                    :aria-valuenow="shownWidth(column)"
                    :aria-valuetext="shownWidth(column) === undefined ? undefined : `${shownWidth(column)} pixels${widths[columnKey(column)] ? '' : ', automatic'}`"
                    title="Drag or use the arrow keys to resize. Double-click or press Enter to reset."
                    tabindex="0"
                    @pointerdown.prevent="startResize(column, $event)"
                    @dblclick="resetWidth(column)"
                    @focus="measure(column, $event.currentTarget as HTMLElement)"
                    @keydown.left.prevent="nudgeWidth(column, -16, $event)"
                    @keydown.right.prevent="nudgeWidth(column, 16, $event)"
                    @keydown.enter.prevent="resetWidth(column, $event)"
                  />
                </th>
                <th
                  scope="col"
                  class="actions"
                >
                  <span class="visually-hidden">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody v-if="!data && !failure">
              <tr
                v-for="n in 6"
                :key="n"
                class="skeleton"
                aria-hidden="true"
              >
                <td
                  v-for="column in def.columns"
                  :key="column.label"
                  :class="{ sticky: column.sticky }"
                >
                  <span />
                </td>
                <td class="actions" />
              </tr>
            </tbody>
            <TransitionGroup
              v-else
              tag="tbody"
              name="row"
            >
              <tr
                v-for="{ row, ghost } in rows"
                :key="row.id"
                :class="[
                  marks.has(row.id) && `is-${marks.get(row.id)!.kind}`,
                  { 'is-gone': ghost, 'is-selected': row.id === shownId && !ghost },
                ]"
                  @click="ghost ? undefined : onRowClick(row, $event)"
                  @dblclick="ghost ? undefined : onRowDoubleClick(row, $event)"
                  @mousedown="onRowMouseDown"
                  @pointerenter="noticed(row.id)"
                  @focusin="noticed(row.id)"
                >
                  <td
                    v-for="column in def.columns"
                    :key="column.label"
                    :class="{
                      num: column.numeric,
                      mono: column.mono,
                      clip: column.clip,
                      fill: column.fill,
                      sticky: column.sticky,
                      'is-sized': widths[columnKey(column)],
                      'is-changed': marks.get(row.id)?.cells.has(column.label),
                    }"
                    :style="widthStyle(column)"
                    :title="column.clip || widths[columnKey(column)] ? text(column, row) : undefined"
                    :data-label="column.label"
                  >
                    <button
                      v-if="column === def.columns[0] && !ghost"
                      class="row-select"
                      :aria-current="row.id === shownId ? 'true' : undefined"
                      :aria-label="`Show ${titleOf(def, row)}`"
                      @click="select(row)"
                    >
                      {{ text(column, row) }}
                    </button>
                    <template v-else>
                      {{ text(column, row) }}<span
                        v-if="column.owner && isMine(row.owner)"
                        class="tag tag--quiet"
                      >you</span>
                    </template>
                  </td>
                  <td class="actions">
                    <template v-if="!ghost">
                      <NuxtLink
                        v-if="def.details"
                        class="link actions__view"
                        :to="`/${def.key}/${row.id}`"
                        :aria-label="`View ${titleOf(def, row)}`"
                      >
                        View
                      </NuxtLink>
                      <button
                        class="link"
                        :aria-label="`Edit ${titleOf(def, row)}`"
                        :aria-disabled="canModify(row) ? undefined : 'true'"
                        :title="canModify(row) ? 'Or double-click the row' : lockedReason(row)"
                        @click="canModify(row) && openForm(row)"
                      >
                        Edit
                      </button>
                      <button
                        class="link link--danger"
                        :aria-label="`Delete ${titleOf(def, row)}`"
                        :aria-disabled="canModify(row) ? undefined : 'true'"
                        :title="canModify(row) ? undefined : lockedReason(row)"
                        @click="canModify(row) && openDelete(row)"
                      >
                        Delete
                      </button>
                    </template>
                  </td>
                </tr>
            </TransitionGroup>
          </table>
        </div>

        <p
          v-if="failure"
          class="board__state board__state--error"
          role="alert"
        >
          <AppIcon name="error" />
          {{ failure }}.
          <button
            class="link"
            @click="load"
          >
            Try again
          </button>
        </p>
        <div
          v-else-if="data && data.content.length === 0 && ghosts.size === 0"
          class="board__state"
        >
          <template v-if="hasFilters">
            <p>No {{ def.singular.toLowerCase() }} has exactly these values.</p>
            <p class="muted">
              Filters compare whole values: “Library” does not find “Library catalogue”.
            </p>
            <button
              class="button"
              @click="resetFilters"
            >
              Reset filters
            </button>
          </template>
          <template v-else>
            <p>No {{ def.plural.toLowerCase() }} yet.</p>
            <button
              class="button button--primary"
              @click="openForm(null)"
            >
              Create
            </button>
          </template>
        </div>

        <nav
          v-if="data && data.totalElements > 0"
          class="pager"
          aria-label="Pages"
        >
          <p
            class="pager__status"
            aria-live="polite"
          >
            Page {{ data.page + 1 }} of {{ Math.max(data.totalPages, 1) }}
            <span class="muted">· rows {{ firstShown }}–{{ lastShown }} of {{ data.totalElements }}</span>
          </p>
          <label class="pager__size">
            <span class="muted">Rows per page</span>
            <select
              v-model.number="query.size"
              class="input"
              @change="query.page = 0"
            >
              <option
                v-for="size in SIZES"
                :key="size"
              >
                {{ size }}
              </option>
            </select>
          </label>
          <div class="pager__buttons">
            <button
              class="button"
              :disabled="query.page === 0"
              @click="query.page--"
            >
              <AppIcon name="chevron-left" />
              Previous
            </button>
            <button
              class="button"
              :disabled="query.page + 1 >= data.totalPages"
              @click="query.page++"
            >
              Next
              <AppIcon name="chevron-right" />
            </button>
          </div>
        </nav>
      </div>

      <Transition name="stub">
        <div
          v-if="selected && !passInView"
          class="stub"
        >
          <span class="stub__num mono">#{{ selected.id }}</span>
          <span class="stub__name">{{ def.name(selected) || def.singular }}</span>
          <button
            class="link"
            @click="showPass"
          >
            Show
            <AppIcon name="chevron-down" />
          </button>
          <button
            class="button"
            :disabled="Boolean(selectedDeleted)"
            :aria-disabled="canModify(selected) ? undefined : 'true'"
            :title="canModify(selected) ? undefined : lockedReason(selected)"
            @click="canModify(selected) && openForm(selected)"
          >
            Edit
          </button>
        </div>
      </Transition>

      <aside
        v-if="selected"
        ref="pass"
        class="board-layout__pass"
        tabindex="-1"
        :aria-label="`Chosen ${def.singular.toLowerCase()}`"
      >
        <EntityPass
          :entity="entity"
          :row="selected"
          :deleted="selectedDeleted || undefined"
        >
          <NuxtLink
            v-if="def.details"
            class="button"
            :to="`/${def.key}/${selected.id}`"
          >
            Open page
            <AppIcon name="arrow" />
          </NuxtLink>
          <button
            class="button"
            :aria-disabled="canModify(selected) ? undefined : 'true'"
            :title="canModify(selected) ? undefined : lockedReason(selected)"
            @click="canModify(selected) && openForm(selected)"
          >
            Edit
          </button>
          <button
            class="button button--danger-quiet"
            :aria-disabled="canModify(selected) ? undefined : 'true'"
            :title="canModify(selected) ? undefined : lockedReason(selected)"
            @click="canModify(selected) && openDelete(selected)"
          >
            Delete
          </button>
        </EntityPass>
      </aside>
    </div>

    <EntityFormDialog
      v-model:open="formOpen"
      :entity="entity"
      :row="formRow"
      @saved="onSaved"
    />
    <DeleteDialog
      v-model:open="deleteOpen"
      :entity="entity"
      :row="deleteRow"
    />
  </section>
</template>
