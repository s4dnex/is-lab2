<script setup lang="ts">
import type { CascadeGroup, EntityKey, Pair, Row, Segment } from '~/utils/entities'

// One object shown as a pass: the object and the objects linked to it, one segment each,
// and the objects that depend on it (they are deleted together with it). The actions on the
// object stay in the head, so they are in sight however long the pass is.
// A value changed since the pass was last looked at stays lit until the pointer or the focus
// comes to the pass.
const props = defineProps<{
  entity: EntityKey
  row: Row | null
  /** Shown instead of the actions when the object no longer exists. */
  deleted?: string
  /** The page of the object itself is open, so its own segment has no link. */
  page?: boolean
}>()

const def = entities[props.entity]
const { canModify, isMine } = useSession()

/** "Owned by anna · only the owner or an administrator can change it", or "Owned by you". */
const ownerLine = computed(() => {
  const owner = props.row?.owner
  if (!owner) {
    return ''
  }
  const line = `Owned by ${isMine(owner) ? 'you' : owner.username}`
  return canModify(props.row) || props.deleted ? line : `${line} · only the owner or an administrator can change it`
})

const segments = computed<Segment[]>(() => (props.row ? def.segments(props.row) : []))

function valuesOf(list: Segment[]): Map<string, string> {
  const values = new Map<string, string>()
  for (const segment of list) {
    for (const pair of segment.pairs) {
      values.set(`${segment.title}/${pair.label}`, String(pair.value ?? ''))
    }
    values.set(`${segment.title}/note`, segment.note ?? '')
    values.set(`${segment.title}/id`, String(segment.id ?? ''))
  }
  return values
}

const changed = ref(new Set<string>())

watch(() => props.row, (row, previous) => {
  if (!row || !previous || row.id !== previous.id) {
    changed.value = new Set()
    return
  }
  const before = valuesOf(def.segments(previous))
  const after = valuesOf(def.segments(row))
  const keys = [...after].filter(([key, value]) => before.has(key) && before.get(key) !== value).map(([key]) => key)
  changed.value = new Set([...changed.value, ...keys])
})

function noticed() {
  if (changed.value.size > 0) {
    changed.value = new Set()
  }
}

// Objects that depend on this one (they are deleted together with it), worked out from every
// object of the dependent kinds in the store. Those are asked for once, the first time a pass
// needs them; after that the changes keep them up to date.
const sources = Object.fromEntries((def.dependents ?? []).map(kind => [kind.entity, useAll(kind.entity)]))

const dependents = computed<CascadeGroup[]>(() => {
  const row = props.row
  if (!row || !def.dependents || props.deleted || Object.values(sources).some(source => !source.loaded.value)) {
    return []
  }
  return dependentsOf(def, row.id, entity => sources[entity]!.rows.value)
})

function dependentsTitle(group: CascadeGroup): string {
  const plural = entities[group.entity].plural
  if (props.entity === 'locations') {
    return group.entity === 'persons' ? 'Persons living here' : 'Their labworks'
  }
  return props.entity === 'persons' ? `${plural} by this person` : `${plural} linked here`
}

function show(value: string | number | null): string {
  return value === null || value === '' ? '—' : String(value)
}

/** A figure that would break inside a cell of the pass, e.g. 9007199254740991. */
function isLong(pair: Pair): boolean {
  return Boolean(pair.mono) && show(pair.value).length > 12
}
</script>

<template>
  <article
    v-if="row"
    class="pass"
    :class="{ 'pass--page': page, 'pass--deleted': deleted }"
    @pointerenter="noticed"
    @focusin="noticed"
  >
    <header class="pass__head">
      <div class="pass__who">
        <h2 class="pass__name">
          <span class="pass__num">#{{ row.id }}</span>{{ ' ' }}<span class="pass__title-text">{{ def.name(row) || def.singular }}</span>
        </h2>
        <p
          v-if="ownerLine"
          class="pass__owner"
        >
          {{ ownerLine }}
        </p>
      </div>
      <p
        v-if="deleted"
        class="pass__deleted"
        role="status"
      >
        {{ deleted }}
      </p>
      <div
        v-else-if="$slots.default"
        class="pass__actions"
      >
        <slot />
      </div>
    </header>

    <section
      v-for="(segment, index) in segments"
      :key="segment.title"
      class="pass__segment"
      :class="{ 'pass__segment--own': index === 0 }"
    >
      <h3 class="pass__title">
        <NuxtLink
          v-if="segment.link && !(page && index === 0) && !deleted"
          class="link"
          :to="segment.link"
        >
          {{ segment.title }}
          <AppIcon name="arrow" />
        </NuxtLink>
        <template v-else>
          {{ segment.title }}
        </template>
        <span
          v-if="segment.id !== undefined && index > 0"
          class="pass__id mono"
          :class="{ 'is-changed': changed.has(`${segment.title}/id`) }"
        >#{{ segment.id }}</span>
      </h3>
      <dl
        v-if="segment.pairs.length > 0"
        class="pairs"
        :class="{ 'pairs--strip': index === 0 }"
      >
        <div
          v-for="pair in segment.pairs"
          :key="pair.label"
          :class="{ 'is-changed': changed.has(`${segment.title}/${pair.label}`), 'pair--long': isLong(pair) }"
        >
          <dt>{{ pair.label }}</dt>
          <dd :class="{ mono: pair.mono }">
            {{ show(pair.value) }}
          </dd>
        </div>
      </dl>
      <p
        v-else
        class="muted"
      >
        {{ segment.empty }}
      </p>
      <p
        v-if="segment.note !== undefined"
        class="pass__note"
        :class="{ 'is-changed': changed.has(`${segment.title}/note`) }"
      >
        <span class="pass__note-label">Description</span>
        <span class="multiline">{{ segment.note || 'No description.' }}</span>
      </p>
    </section>

    <section
      v-for="group in dependents"
      :key="group.entity"
      class="pass__segment"
    >
      <h3 class="pass__title">
        {{ dependentsTitle(group) }}
        <span class="mono muted">{{ group.rows.length }}</span>
      </h3>
      <ul
        v-if="group.rows.length > 0"
        class="pass__list"
      >
        <li
          v-for="dependent in group.rows"
          :key="dependent.id"
        >
          <NuxtLink
            class="link"
            :to="entities[group.entity].details ? `/${group.entity}/${dependent.id}` : `/${group.entity}?select=${dependent.id}`"
          >
            <span class="mono">#{{ dependent.id }}</span> {{ entities[group.entity].name(dependent) }}
          </NuxtLink>
        </li>
      </ul>
      <p
        v-else
        class="muted"
      >
        None.
      </p>
    </section>
  </article>
</template>
