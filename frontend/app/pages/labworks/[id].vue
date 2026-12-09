<script setup lang="ts">
import type {LabWork} from '~/types/api'

const route = useRoute()
const id = Number(route.params.id)

const valid = Number.isInteger(id) && id > 0
const {row, deletion, failure: loadFailure, loading} = useObject('labworks', () => (valid ? id : null))
const failure = computed(() => (valid ? loadFailure.value : `Labwork with id ${route.params.id} not found`))
const labWork = computed(() => row.value as LabWork | null)
const deleted = computed(() => (deletion.value ? deletionNote(deletion.value) : ''))
const formOpen = ref(false)
const deleteOpen = ref(false)
const {canModify, lockedReason} = useSession()
const locked = computed(() => !canModify(labWork.value))

useHead(() => ({title: labWork.value ? `${labWork.value.name} · Labworks` : 'Labwork'}))
</script>

<template>
  <section class="detail">
    <nav
        class="crumbs"
        aria-label="Breadcrumb"
    >
      <NuxtLink
          class="link"
          to="/"
      >
        <AppIcon name="chevron-left"/>
        All labworks
      </NuxtLink>
    </nav>

    <div
        v-if="loading && !labWork"
        class="board__state"
    >
      <p class="muted">
        Loading labwork #{{ route.params.id }}…
      </p>
    </div>

    <div
        v-else-if="failure"
        class="board__state"
        role="alert"
    >
      <p>{{ failure }}.</p>
      <p class="muted">
        It may have been deleted, or the ID may be mistyped.
      </p>
      <NuxtLink
          class="button"
          to="/"
      >
        Back to all labworks
      </NuxtLink>
    </div>

    <template v-else-if="labWork">
      <EntityPass
          entity="labworks"
          :row="labWork"
          :deleted="deleted || undefined"
          page
      >
        <button
            class="button button--primary"
            :aria-disabled="locked ? 'true' : undefined"
            :title="locked ? lockedReason(labWork) : undefined"
            @click="formOpen = !locked"
        >
          Edit
        </button>
        <button
            class="button button--danger-quiet"
            :aria-disabled="locked ? 'true' : undefined"
            :title="locked ? lockedReason(labWork) : undefined"
            @click="deleteOpen = !locked"
        >
          Delete
        </button>
      </EntityPass>
    </template>

    <EntityFormDialog
        v-model:open="formOpen"
        entity="labworks"
        :row="labWork"
    />
    <DeleteDialog
        v-model:open="deleteOpen"
        entity="labworks"
        :row="labWork"
        @deleted="navigateTo('/')"
    />
  </section>
</template>
