import type { ChangeEvent, EntityType, Page } from '~/types/api'
import type { ChangeSummary } from '~/utils/changes'
import type { EntityDef, EntityKey, Row } from '~/utils/entities'

// The objects this client has got from the server, kept in one place: one copy of each object,
// by its kind and ID. The change events are applied here and nowhere else (see applyChanges).
// The tables, passes, selects and pages only read from here, so a change reaches all of them
// without asking the server again. The server is asked only when the user opens something new
// (a page of a table, an object by its ID, the objects to choose from) and after a lost
// connection, since the changes made while it was lost are unknown. A request asked again with
// nothing changed since is answered by the cache of requests (utils/queryClient).

type Key = `${EntityType}:${number}`

function keyOf(type: EntityType, id: number): Key {
  return `${type}:${id}`
}

const TYPES: EntityType[] = ['LABWORK', 'COORDINATES', 'DISCIPLINE', 'PERSON', 'LOCATION']

const objects = Object.fromEntries(TYPES.map(type => [type, reactive(new Map<number, Row>())])) as
  Record<EntityType, Map<number, Row>>

/** How an object was deleted, kept with its last state so that it can still be shown. */
export interface Deletion {
  /** The last state of the object; unknown when it was never loaded here. */
  row?: Row
  /** Deleted by this window rather than by another user. */
  own: boolean
  /** "Person #1 · Anna Volkova": the object whose deletion took this one along. */
  cause?: string
  at: Date
}

/** "Deleted by another user together with Person #1 · Anna Volkova at 17:46." */
export function deletionNote(deletion: Deletion): string {
  const by = deletion.own ? 'by you' : 'by another user'
  return deletion.cause
    ? `Deleted ${by} together with ${deletion.cause} at ${formatTime(deletion.at)}.`
    : `Deleted ${by} at ${formatTime(deletion.at)}.`
}

/** Objects deleted on the server. A late answer to a request must not bring them back. */
const deletions = reactive(new Map<Key, Deletion>())

/** Kinds of which every object is here, e.g. for a select. */
const complete = reactive(new Set<EntityType>())

/** When the last change arrived, so that results computed before it can be marked out of date. */
const lastChange = ref<Date | null>(null)

/** Stores an object together with the copies of the linked objects it holds. */
function put(type: EntityType, row: Row) {
  if (deletions.has(keyOf(type, row.id))) {
    return
  }
  objects[type].set(row.id, row)
  rememberNames(entityOf(type), [row])
  for (const [property, linkType] of Object.entries(LINKS)) {
    const linked = (row as unknown as Record<string, unknown>)[property]
    if (linked && typeof linked === 'object') {
      put(linkType, linked as Row)
    }
  }
}

/**
 * The object in its latest state: the copies of linked objects it holds are replaced by the
 * latest ones, e.g. the author of a labwork after the author was renamed.
 */
function resolve(type: EntityType, id: number): Row | undefined {
  const row = objects[type].get(id)
  if (!row) {
    return undefined
  }
  let next = row
  for (const [property, linkType] of Object.entries(LINKS)) {
    const linked = (row as unknown as Record<string, unknown>)[property] as Row | null | undefined
    if (linked && typeof linked === 'object') {
      const fresh = resolve(linkType, linked.id) ?? linked
      if (fresh !== linked) {
        next = { ...next, [property]: fresh }
      }
    }
  }
  return next
}

// ---------- Pages of a table ----------

export interface ListQuery {
  page: number
  size: number
  sort: string
  order: 'asc' | 'desc'
  /** Exact-match filters by query parameter; an empty value is no filter. */
  filters: Record<string, string>
}

/** What the last changes did to a page of a table, for the table to light up its rows. */
export interface ListReport {
  created: number[]
  /** Rows changed in place or moved into the page, with their state before the change. */
  updated: Map<number, Row>
  /** Rows deleted from the page, with their last state and position. */
  removed: { row: Row, index: number }[]
}

interface PageList {
  def: EntityDef
  query: ListQuery
  ids: number[]
  total: number
  report: ListReport | null
}

const lists = new Set<PageList>()
/** What has to be loaded again after a lost connection. */
const reloaders = new Set<() => void>()

/** Filter parameters that do not name the property they compare. */
const FILTER_PATHS: Record<string, string> = {
  disciplineName: 'discipline.name',
  authorName: 'author.name',
  locationName: 'location.name',
}

/** The value at a path such as "author.name"; null when a linked object on the way is absent. */
function valueAt(row: Row, path: string): unknown {
  let value: unknown = row
  for (const part of path.split('.')) {
    value = value && typeof value === 'object' ? (value as Record<string, unknown>)[part] ?? null : null
  }
  return value
}

/** Whether the row passes the filters of the page, compared exactly as the server does. */
function matches(query: ListQuery, row: Row): boolean {
  return Object.entries(query.filters)
    .every(([parameter, value]) => value === '' || valueAt(row, FILTER_PATHS[parameter] ?? parameter) === value)
}

function hasFilters(query: ListQuery): boolean {
  return Object.values(query.filters).some(value => value !== '')
}

/**
 * The order of the server: by the sort column, then by ID. Text is compared as the database
 * collation ("en") does; nulls come last in ascending order and first in descending order.
 */
function compare(query: ListQuery, a: Row, b: Row): number {
  const x = valueAt(a, query.sort)
  const y = valueAt(b, query.sort)
  let result: number
  if (x === null || y === null) {
    result = x === y ? 0 : x === null ? 1 : -1
  }
  else if (typeof x === 'number' && typeof y === 'number') {
    result = x - y
  }
  else {
    result = String(x).localeCompare(String(y), 'en')
  }
  return (query.order === 'desc' ? -result : result) || a.id - b.id
}

function rowsOf(list: PageList): Row[] {
  return list.ids.map(id => resolve(list.def.event, id)!).filter(Boolean)
}

/** Puts a row that stays on the page into its place among the other rows. */
function rerank(list: PageList, row: Row) {
  const rows = rowsOf(list)
  const at = rows.findIndex(other => compare(list.query, row, other) < 0)
  list.ids.splice(at < 0 ? rows.length : at, 0, row.id)
}

/**
 * Puts a new row on the page when it belongs there. A row that belongs to an earlier page would
 * move every row by one, and one after a full page is on a later page: neither is shown until
 * the user opens the page again. Returns whether the row was put on the page.
 */
function place(list: PageList, row: Row): boolean {
  const rows = rowsOf(list)
  const found = rows.findIndex(other => compare(list.query, row, other) < 0)
  const at = found < 0 ? rows.length : found
  const afterStart = at > 0 || list.query.page === 0
  const beforeEnd = at < rows.length || rows.length < list.query.size
  if (!afterStart || !beforeEnd) {
    return false
  }
  list.ids.splice(at, 0, row.id)
  // The last row moves on to the next page.
  if (list.ids.length > list.query.size) {
    list.ids.pop()
  }
  return true
}

/** Applies the changes to one page of a table. */
function updateList(list: PageList, events: ChangeEvent[], before: Map<number, Row>, previous: Map<Key, Row | undefined>) {
  const type = list.def.event
  const shown = [...before.keys()]
  const report: ListReport = { created: [], updated: new Map(), removed: [] }
  for (const event of events) {
    if (event.entity !== type) {
      continue
    }
    const onPage = list.ids.includes(event.id)
    const was = previous.get(keyOf(type, event.id))
    if (event.action === 'DELETED') {
      if (onPage) {
        report.removed.push({ row: before.get(event.id) ?? was!, index: shown.indexOf(event.id) })
        list.ids = list.ids.filter(id => id !== event.id)
        list.total = Math.max(list.total - 1, 0)
      }
      // An object off the page counts if it passed the filters; without filters every one does.
      else if (was ? matches(list.query, was) : !hasFilters(list.query)) {
        list.total = Math.max(list.total - 1, 0)
      }
      continue
    }
    const row = resolve(type, event.id)
    if (!row) {
      continue
    }
    const passes = matches(list.query, row)
    if (onPage) {
      list.ids = list.ids.filter(id => id !== event.id)
      if (passes) {
        rerank(list, row)
      }
      else {
        // It no longer passes the filters.
        list.total = Math.max(list.total - 1, 0)
      }
    }
    else if (passes && (event.action === 'CREATED' || (was && !matches(list.query, was)))) {
      list.total++
      if (place(list, row)) {
        if (event.action === 'CREATED') {
          report.created.push(row.id)
        }
        else {
          report.updated.set(row.id, was!)
        }
      }
    }
    else if (!passes && was && matches(list.query, was)) {
      list.total = Math.max(list.total - 1, 0)
    }
  }
  // Rows changed in place, also through an object they link to, e.g. the author of a labwork.
  for (const id of list.ids) {
    const old = before.get(id)
    if (old && !report.updated.has(id) && JSON.stringify(old) !== JSON.stringify(resolve(type, id))) {
      report.updated.set(id, old)
    }
  }
  if (report.created.length > 0 || report.updated.size > 0 || report.removed.length > 0) {
    list.report = report
  }
}

// ---------- The changes ----------

/**
 * Applies a batch of change events from the server: the only place where they are handled.
 * A created or updated object comes with its new state, which replaces the stored one; a deleted
 * one is removed, and a cascade sends an event for every object it removed.
 */
export function applyChanges(events: ChangeEvent[]) {
  const { isOwn } = useOwnActions()
  const time = new Date()

  // What every page showed and every changed object was before, to tell what changed.
  const before = new Map([...lists].map(list => [list, new Map(rowsOf(list).map(row => [row.id, row]))]))
  const previous = new Map<Key, Row | undefined>()
  for (const event of events) {
    const key = keyOf(event.entity, event.id)
    if (!previous.has(key)) {
      previous.set(key, resolve(event.entity, event.id))
    }
  }

  for (const event of events) {
    switch (event.action) {
      case 'CREATED':
      case 'UPDATED':
        if (event.data) {
          put(event.entity, event.data)
        }
        break
      case 'DELETED': {
        const key = keyOf(event.entity, event.id)
        const cause = cascadeCause(events, event.entity)
        deletions.set(key, {
          row: previous.get(key),
          own: isOwn(event.entity, event.id) || Boolean(cause && isOwn(cause.entity, cause.id)),
          cause: cause && eventTitle(cause),
          at: time,
        })
        objects[event.entity].delete(event.id)
        break
      }
    }
  }

  for (const list of lists) {
    updateList(list, events, before.get(list)!, previous)
  }
  // The answers kept in the cache of requests may no longer be right: the next request asks the
  // server again. Nothing is asked for now.
  queryClient.invalidateQueries({ refetchType: 'none' })
  announce(events, time)
  lastChange.value = time
}

/** Shows a notice for every object changed on purpose, with the cascade it caused. */
function announce(events: ChangeEvent[], time: Date) {
  const { notify } = useToasts()
  for (const summary of summarize(events)) {
    const { root, text } = summary
    notify(text, root.action.toLowerCase() as Lowercase<typeof root.action>, `${madeBy(summary)} · ${formatTime(time)}`)
  }
}

/**
 * Who made the change: "you" is this window. A created object names its owner, who created it;
 * for an update or a deletion only this window is known.
 */
function madeBy({ root, batch }: ChangeSummary): string {
  const { isOwn, isOwnImport } = useOwnActions()
  const owner = root.data?.owner
  const mine = owner !== undefined && owner.id === currentUser()?.id
  if (batch ? mine && isOwnImport() : isOwn(root.entity, root.id)) {
    return 'By you'
  }
  if (root.action === 'CREATED' && owner) {
    return mine ? 'By you in another window' : `By ${owner.username}`
  }
  return 'By another user'
}

/** Forgets every object, e.g. when another user signs in. */
export function resetStore() {
  for (const type of TYPES) {
    objects[type].clear()
  }
  deletions.clear()
  complete.clear()
  lastChange.value = null
}

/** After a lost connection the missed changes are unknown, so what is shown is loaded again. */
export function reloadAll() {
  queryClient.invalidateQueries({ refetchType: 'none' })
  for (const type of complete) {
    loadAll(type)
  }
  reloaders.forEach(reload => reload())
}

// ---------- What the components read ----------

/** A page of a table: loaded when the user opens it, kept up to date by the changes. */
export function usePageList(def: EntityDef, query: () => ListQuery) {
  const { api } = useApi()
  const list = reactive<PageList>({ def, query: query(), ids: [], total: 0, report: null }) as PageList
  const loaded = ref(false)
  const failure = ref('')
  let requests = 0

  /** Asks the server for the page; returns it, or nothing when a newer request was sent since. */
  async function load(): Promise<Page<Row> | undefined> {
    const request = ++requests
    const next = query()
    const filters = Object.fromEntries(Object.entries(next.filters).filter(([, value]) => value !== ''))
    try {
      const page = await api<Page<Row>>(def.path, {
        query: { page: next.page, size: next.size, sort: next.sort, order: next.order, ...filters },
      })
      if (request !== requests) {
        return undefined
      }
      page.content.forEach(row => put(def.event, row))
      list.query = next
      list.ids = page.content.map(row => row.id).filter(id => !deletions.has(keyOf(def.event, id)))
      list.total = page.totalElements
      list.report = null
      loaded.value = true
      failure.value = ''
      return page
    }
    catch (e) {
      if (request === requests) {
        failure.value = (e as ApiError).message
      }
      return undefined
    }
  }

  lists.add(list)
  reloaders.add(load)
  onUnmounted(() => {
    lists.delete(list)
    reloaders.delete(load)
  })

  const rows = computed(() => rowsOf(list))
  return { list, rows, loaded, failure, load }
}

/**
 * One object by its ID, asked for only when it is not here yet. A deleted object stays readable
 * in its last state, together with how it was deleted.
 */
export function useObject(entity: EntityKey, id: () => number | null) {
  const def = entities[entity]
  const { api } = useApi()
  const failure = ref('')
  const loading = ref(false)

  async function load() {
    const target = id()
    if (target === null || deletions.has(keyOf(def.event, target))) {
      return
    }
    loading.value = true
    try {
      const row = await api<Row>(`${def.path}/${target}`)
      put(def.event, row)
      failure.value = ''
    }
    catch (e) {
      if (id() === target && !objects[def.event].has(target)) {
        failure.value = (e as ApiError).message
      }
    }
    finally {
      loading.value = false
    }
  }

  watch(id, (target) => {
    failure.value = ''
    if (target !== null && !objects[def.event].has(target)) {
      load()
    }
  }, { immediate: true })
  reloaders.add(load)
  onUnmounted(() => reloaders.delete(load))

  const deletion = computed(() => {
    const target = id()
    return target === null ? undefined : deletions.get(keyOf(def.event, target))
  })
  const row = computed(() => {
    const target = id()
    return target === null ? null : resolve(def.event, target) ?? deletion.value?.row ?? null
  })
  return { row, deletion, failure, loading, load }
}

const loadingAll = new Map<EntityType, Promise<void>>()
/** useApi needs the setup of a component, so its fetchAll is kept for the loads after a lost connection. */
let fetchAll: ReturnType<typeof useApi>['fetchAll'] | undefined

async function loadAll(type: EntityType) {
  if (loadingAll.has(type)) {
    return loadingAll.get(type)
  }
  if (!fetchAll) {
    return
  }
  const def = entityOf(type)
  const task = fetchAll<Row>(def.path).then((rows) => {
    // Objects missing from the answer were deleted while nobody was told.
    const ids = new Set(rows.map(row => row.id))
    for (const id of [...objects[type].keys()]) {
      if (!ids.has(id)) {
        objects[type].delete(id)
      }
    }
    rows.forEach(row => put(type, row))
    complete.add(type)
  }).catch(() => {
    // Without the objects the select stays empty; the next component that needs them tries again.
  }).finally(() => loadingAll.delete(type))
  loadingAll.set(type, task)
  return task
}

/**
 * Every object of a kind, sorted by ID. They are asked for once, the first time a component
 * needs them; `immediate: false` leaves that to `load`, e.g. until a dialog is opened.
 */
export function useAll(entity: EntityKey, { immediate = true } = {}) {
  const type = entities[entity].event
  fetchAll ??= useApi().fetchAll
  const load = () => (complete.has(type) ? Promise.resolve() : loadAll(type))
  if (immediate) {
    load()
  }
  const loaded = computed(() => complete.has(type))
  const rows = computed(() => (loaded.value
    ? [...objects[type].keys()].sort((a, b) => a - b).map(id => resolve(type, id)!)
    : []))
  return { rows, loaded, load }
}

/** Stores an object the user has just created, so that it can be shown before its event comes. */
export function keepCreated(entity: EntityKey, row: Row) {
  put(entities[entity].event, row)
}

export function useLastChange() {
  return readonly(lastChange)
}
