<script setup lang="ts">
import type { BuiltFile } from '~/utils/importFile'

// Makes an import file in the browser: the JSON typed here becomes a PNG with one QR code
// (utils/importFile), made anew a moment after each change. Only the JSON itself and the shape
// of the file are checked here; the records are the server's to check, so a file with wrong
// records can be made on purpose and its errors shown on import.
const emit = defineEmits<{ use: [file: File] }>()

const FILE_NAME = 'labworks-import.png'
const text = ref('')
const syntaxError = ref('')
const shape = ref('')
const records = ref(0)
const built = ref<BuiltFile | null>(null)
const buildError = ref('')
const building = ref(false)
let timer: ReturnType<typeof setTimeout> | undefined
let builds = 0

function insertExample() {
  text.value = JSON.stringify(exampleFile(), null, 2)
}

function format() {
  try {
    text.value = JSON.stringify(JSON.parse(text.value), null, 2)
  }
  catch {
    // The error is already shown under the text.
  }
}

watch(text, () => {
  clearTimeout(timer)
  timer = setTimeout(build, 250)
})
onBeforeUnmount(() => clearTimeout(timer))

async function build() {
  const build = ++builds
  syntaxError.value = ''
  buildError.value = ''
  if (text.value.trim() === '') {
    built.value = null
    shape.value = ''
    records.value = 0
    return
  }
  let data: unknown
  try {
    data = JSON.parse(text.value)
  }
  catch (e) {
    built.value = null
    shape.value = ''
    records.value = 0
    syntaxError.value = `Not valid JSON: ${(e as Error).message}.`
    return
  }
  shape.value = shapeProblem(data)
  const list = (data as { labWorks?: unknown }).labWorks
  records.value = Array.isArray(list) ? list.length : 0
  building.value = true
  try {
    const file = await buildImportFile(data, FILE_NAME)
    if (build === builds) {
      built.value = file
    }
  }
  catch (e) {
    if (build === builds) {
      built.value = null
      buildError.value = e instanceof RangeError ? e.message : 'The QR code could not be made from this JSON.'
    }
  }
  finally {
    if (build === builds) {
      building.value = false
    }
  }
}
</script>

<template>
  <section
    class="builder"
    aria-labelledby="builder-title"
  >
    <div class="builder__about">
      <h2 id="builder-title">
        Make a file
      </h2>
      <p class="muted">
        Type the labworks as JSON: the PNG is made in this browser as you type. Every labwork
        carries its coordinates, discipline, author and location by value.
      </p>
    </div>

    <div class="builder__editor">
      <div class="builder__tools">
        <label
          class="field__label"
          for="builder-json"
        >JSON</label>
        <button
          class="button"
          type="button"
          @click="insertExample"
        >
          Insert an example
        </button>
        <button
          class="button"
          type="button"
          :disabled="text.trim() === '' || syntaxError !== ''"
          @click="format"
        >
          Format
        </button>
      </div>
      <textarea
        id="builder-json"
        v-model="text"
        class="input mono builder__json"
        spellcheck="false"
        autocomplete="off"
        rows="18"
        placeholder='{ "format": "labwork-import", "version": 1, "labWorks": [ … ] }'
        :aria-invalid="syntaxError !== ''"
        aria-describedby="builder-status"
      />
      <p
        id="builder-status"
        class="builder__status"
        :class="{ 'is-error': syntaxError || buildError }"
        aria-live="polite"
      >
        <template v-if="syntaxError">
          {{ syntaxError }}
        </template>
        <template v-else-if="buildError">
          {{ buildError }}
        </template>
        <template v-else-if="built">
          {{ records }} {{ records === 1 ? 'record' : 'records' }} ·
          compressed to <span class="mono">{{ built.bytes }}</span> of the
          <span class="mono">{{ QR_CAPACITY }}</span> bytes one QR code holds
        </template>
        <template v-else-if="text.trim() === ''">
          “Insert an example” gives three labworks with new passport IDs and discipline names, so
          it can be imported more than once.
        </template>
        <template v-else>
          Making the QR code…
        </template>
      </p>
      <p
        v-if="shape && !syntaxError"
        class="builder__note"
      >
        <AppIcon name="alert" />
        The server will refuse this file: {{ shape }}
      </p>
    </div>

    <div class="builder__preview">
      <p class="field__label">
        PNG
      </p>
      <div
        class="builder__image"
        :class="{ 'is-empty': !built, 'is-stale': building }"
      >
        <img
          v-if="built"
          :src="built.url"
          :alt="`QR code of ${records} ${records === 1 ? 'labwork' : 'labworks'}`"
        >
        <p
          v-else
          class="muted"
        >
          The QR code appears here once the JSON is valid.
        </p>
      </div>
      <p
        v-if="built"
        class="builder__meta"
      >
        <span class="mono">{{ FILE_NAME }}</span> · <span class="mono">{{ built.side }}×{{ built.side }}</span> px ·
        <span class="mono">{{ formatBytes(built.file.size) }}</span>
      </p>
      <div class="builder__actions">
        <a
          v-if="built"
          class="button"
          :href="built.url"
          :download="FILE_NAME"
        >
          Download
        </a>
        <button
          v-else
          class="button"
          type="button"
          disabled
        >
          Download
        </button>
        <button
          class="button"
          type="button"
          :disabled="!built"
          @click="built && emit('use', built.file)"
        >
          Use for import
          <AppIcon name="arrow" />
        </button>
      </div>
    </div>
  </section>
</template>
