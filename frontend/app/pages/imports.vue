<script setup lang="ts">
import type { ImportOperation } from '~/types/api'

// Importing labworks from a file, the history of imports and a maker of import files.
// An import is all or nothing: the server creates every labwork of the file, with its linked
// objects, or none, and records the operation in the history either way.
useHead({ title: 'Imports · Labworks' })

const { api } = useApi()
const { rememberImport } = useOwnActions()

const file = ref<File | null>(null)
const fileError = ref('')
const dragging = ref(false)
const importing = ref(false)
const selected = ref<number | null>(null)
const history = useTemplateRef<{ reload: () => void }>('history')
const importButton = useTemplateRef<HTMLButtonElement>('importButton')
const uploadSection = useTemplateRef<HTMLElement>('uploadPanel')

type Outcome =
  | { kind: 'done', operation: ImportOperation, at: Date }
  | { kind: 'refused', message: string, errors: { field: string, message: string }[], importId?: number, at: Date }

const outcome = ref<Outcome | null>(null)

function choose(next: File | null | undefined) {
  outcome.value = null
  fileError.value = ''
  file.value = next ?? null
  if (next && next.size > MAX_FILE_BYTES) {
    fileError.value = `The file is ${formatBytes(next.size)}; at most ${formatBytes(MAX_FILE_BYTES)} can be imported.`
  }
}

function onPick(event: Event) {
  const input = event.target as HTMLInputElement
  choose(input.files?.[0])
  // The same file can be chosen again after a change.
  input.value = ''
}

function onDrop(event: DragEvent) {
  dragging.value = false
  choose(event.dataTransfer?.files[0])
}

/** The file made below is handed over here, so that it is imported the same way as any other. */
async function takeBuilt(built: File) {
  choose(built)
  const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches
  uploadSection.value?.scrollIntoView({ behavior: reduced ? 'auto' : 'smooth', block: 'start' })
  await nextTick()
  importButton.value?.focus({ preventScroll: true })
}

async function upload() {
  if (!file.value || fileError.value) {
    return
  }
  importing.value = true
  outcome.value = null
  const body = new FormData()
  body.append('file', file.value)
  try {
    rememberImport()
    const operation = await api<ImportOperation>('/api/imports', { method: 'POST', body })
    outcome.value = { kind: 'done', operation, at: new Date() }
    selected.value = operation.id
    file.value = null
  }
  catch (e) {
    const error = e as ApiError
    outcome.value = { kind: 'refused', message: error.message, errors: error.errors, importId: error.importId, at: new Date() }
    if (error.importId !== undefined) {
      selected.value = error.importId
    }
  }
  finally {
    importing.value = false
    history.value?.reload()
  }
}
</script>

<template>
  <section class="imports">
    <header class="page-head">
      <h1>Imports</h1>
    </header>

    <section
      ref="uploadPanel"
      class="operations upload"
      aria-labelledby="upload-title"
    >
      <div class="operation">
        <div class="operation__about">
          <h2 id="upload-title">
            Import a file
          </h2>
          <p class="muted">
            A PNG with one QR code that holds labworks as compressed JSON. Every labwork comes
            with new coordinates, discipline, author and location, all owned by you. The file is
            imported whole or not at all.
          </p>
        </div>

        <div class="upload__controls">
          <label
            class="drop"
            :class="{ 'is-over': dragging, 'is-chosen': file, 'is-invalid': fileError }"
            @dragover.prevent="dragging = true"
            @dragleave="dragging = false"
            @drop.prevent="onDrop"
          >
            <input
              class="visually-hidden"
              type="file"
              accept="image/png"
              :aria-invalid="fileError !== ''"
              :aria-describedby="fileError ? 'upload-error' : undefined"
              @change="onPick"
            >
            <template v-if="file">
              <span class="drop__name mono">{{ file.name }}</span>
              <span class="drop__hint">{{ formatBytes(file.size) }} · choose another</span>
            </template>
            <template v-else>
              <span class="drop__name">Choose a PNG</span>
              <span class="drop__hint">or drop it here · at most 2 MB</span>
            </template>
          </label>
          <p
            v-if="fileError"
            id="upload-error"
            class="field__error"
          >
            {{ fileError }}
          </p>
          <button
            ref="importButton"
            class="button button--primary"
            :disabled="!file || fileError !== '' || importing"
            @click="upload"
          >
            {{ importing ? 'Importing…' : 'Import' }}
          </button>
        </div>

        <div
          class="result"
          :class="{ 'result--empty': !outcome }"
          aria-live="polite"
        >
          <p
            v-if="!outcome"
            class="result__empty"
          >
            {{ importing ? 'Importing…' : file ? 'Ready to import.' : 'Choose a file to import its labworks.' }}
          </p>
          <template v-else-if="outcome.kind === 'done'">
            <p class="result__value">
              {{ outcome.operation.addedCount }} {{ outcome.operation.addedCount === 1 ? 'labwork' : 'labworks' }} imported
            </p>
            <p class="muted">
              from <span class="mono">{{ outcome.operation.fileName }}</span>, as import
              <button
                class="link link--inline mono"
                @click="selected = outcome.operation.id"
              >
                #{{ outcome.operation.id }}
              </button>
              of the history
            </p>
            <p class="result__time">
              Imported at {{ formatTime(outcome.at) }}
            </p>
          </template>
          <template v-else>
            <p
              class="result__error"
              role="alert"
            >
              <AppIcon name="error" />
              <span>
                <template v-if="outcome.errors.length > 0">Nothing was imported: the file has
                  {{ outcome.errors.length === 1 ? 'an error' : `${outcome.errors.length} errors` }}.</template>
                <template v-else>Nothing was imported. {{ sentence(outcome.message) }}</template>
              </span>
            </p>
            <ul
              v-if="outcome.errors.length > 0"
              class="problems"
            >
              <li
                v-for="(problem, index) in outcome.errors"
                :key="index"
              >
                <span class="problems__path mono">{{ problem.field }}</span>
                <span>{{ problem.message }}</span>
              </li>
            </ul>
            <p class="result__time">
              <template v-if="outcome.importId !== undefined">
                Recorded as failed import
                <button
                  class="link link--inline mono"
                  @click="selected = outcome.importId!"
                >
                  #{{ outcome.importId }}
                </button>
                at {{ formatTime(outcome.at) }}
              </template>
              <template v-else>
                Refused at {{ formatTime(outcome.at) }}
              </template>
            </p>
          </template>
        </div>
      </div>
    </section>

    <ImportHistory
      ref="history"
      v-model:selected="selected"
    />

    <ImportBuilder @use="takeBuilt" />
  </section>
</template>
