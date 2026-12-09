<script setup lang="ts">
import type {LabWork, Person} from '~/types/api'
import type {Row} from '~/utils/entities'

const {api} = useApi()
const {remember} = useOwnActions()
const {canModify} = useSession()

// Lowering the difficulty and adding to a discipline change a labwork, so an ordinary user may
// run them on own labworks only; the discipline may be anyone's.
const works = useAll('labworks')

/** Why the operation cannot run on the chosen labwork, or nothing when it can. */
function lockedNote(id: string, action: string): string {
  const work = works.rows.value.find(row => String(row.id) === id) as LabWork | undefined
  if (!work || canModify(work)) {
    return ''
  }
  return `Labwork #${work.id} belongs to ${work.owner.username}: only its owner or an administrator can ${action}.`
}


const sum = useOperation(() => api<{ sum: number }>('/api/labworks/minimal-point-sum'))

const maxDescription = useOperation(() => api<LabWork>('/api/labworks/max-description'))

const authorId = ref('')
const countedAuthor = ref('')
const count = useOperation(async () => {
  const result = await api<{ count: number }>(`/api/persons/${authorId.value}/labworks/count`)
  countedAuthor.value = knownName('PERSON', Number(authorId.value)) ?? `person #${authorId.value}`
  return result
})

const loweredId = ref('')
const steps = ref('1')
const stepsError = computed(() => {
  if (!/^\d+$/.test(steps.value.trim())) {
    return 'Steps must be a whole number.'
  }
  return Number(steps.value) >= 1 ? '' : 'Steps must be at least 1.'
})
const stepsTouched = ref(false)
const loweredLocked = computed(() => lockedNote(loweredId.value, 'lower its difficulty'))
const lowered = useOperation(() => {
  remember('LABWORK', Number(loweredId.value))
  return api<LabWork>(`/api/labworks/${loweredId.value}/difficulty`, {
    method: 'PATCH',
    body: {steps: Number(steps.value)},
  })
})

function lower() {
  stepsTouched.value = true
  if (!stepsError.value) {
    lowered.execute()
  }
}

const addedId = ref('')
const disciplineId = ref('')
const addedLocked = computed(() => lockedNote(addedId.value, 'add it to a discipline'))
const added = useOperation(() => {
  remember('LABWORK', Number(addedId.value))
  return api<LabWork>(`/api/disciplines/${disciplineId.value}/labworks/${addedId.value}`, {method: 'PUT'})
})

function withDifficulty(row: Row): string {
  const work = row as LabWork
  return `#${work.id} · ${work.name} (${work.difficulty ? formatEnum(work.difficulty) : 'no difficulty'})`
}

function withDiscipline(row: Row): string {
  const work = row as LabWork
  return `#${work.id} · ${work.name} (${work.discipline ? work.discipline.name : 'no discipline'})`
}

function personLabel(row: Row): string {
  const person = row as Person
  return `#${person.id} · ${person.name}`
}
</script>

<template>
  <section>
    <header class="page-head">
      <h1>
        Operations
      </h1>
    </header>

    <div class="operations">
      <section
          class="operation"
          aria-labelledby="op-sum"
      >
        <div class="operation__about">
          <h2 id="op-sum">
            Sum of minimal points
          </h2>
          <p class="muted">
            Adds up the minimal point of every labwork.
          </p>
        </div>
        <div class="operation__controls">
          <button
              class="button"
              :disabled="sum.pending"
              @click="sum.execute"
          >
            Calculate
          </button>
        </div>
        <OperationResult :operation="sum">
          <template v-if="sum.result">
            <p class="result__value mono">
              {{ sum.result.sum }}
            </p>
            <p class="muted">
              minimal points over all labworks
            </p>
          </template>
        </OperationResult>
      </section>

      <section
          class="operation"
          aria-labelledby="op-max"
      >
        <div class="operation__about">
          <h2 id="op-max">
            Maximum description
          </h2>
          <p class="muted">
            Finds a labwork whose description is the greatest when descriptions are compared as strings.
          </p>
        </div>
        <div class="operation__controls">
          <button
              class="button"
              :disabled="maxDescription.pending"
              @click="maxDescription.execute"
          >
            Find
          </button>
        </div>
        <OperationResult :operation="maxDescription">
          <template v-if="maxDescription.result">
            <p class="result__value">
              <NuxtLink
                  class="link link--strong"
                  :to="`/labworks/${maxDescription.result.id}`"
              >
                <span class="mono">#{{ maxDescription.result.id }}</span> {{ maxDescription.result.name }}
              </NuxtLink>
            </p>
            <p class="muted multiline result__quote">
              “{{ maxDescription.result.description }}”
            </p>
          </template>
        </OperationResult>
      </section>

      <section
          class="operation"
          aria-labelledby="op-count"
      >
        <div class="operation__about">
          <h2 id="op-count">
            Labworks of an author
          </h2>
          <p class="muted">
            Counts the labworks written by the chosen person.
          </p>
        </div>
        <div class="operation__controls">
          <div class="field">
            <label
                class="field__label"
                for="op-count-author"
            >Author<span
                class="field__required"
                aria-hidden="true"
            >*</span></label>
            <RefSelect
                id="op-count-author"
                v-model="authorId"
                required
                entity="persons"
                placeholder="Choose a person"
                :label="personLabel"
            />
          </div>
          <button
              class="button"
              :disabled="count.pending || authorId === ''"
              @click="count.execute"
          >
            Count
          </button>
        </div>
        <OperationResult
            :operation="count"
            :waiting="authorId === '' ? 'Choose a person to count their labworks.' : undefined"
        >
          <template v-if="count.result">
            <p class="result__value mono">
              {{ count.result.count }}
            </p>
            <p class="muted">
              {{ count.result.count === 1 ? 'labwork' : 'labworks' }} by {{ countedAuthor }}
            </p>
          </template>
        </OperationResult>
      </section>

      <section
          class="operation"
          aria-labelledby="op-lower"
      >
        <div class="operation__about">
          <h2 id="op-lower">
            Lower the difficulty
          </h2>
          <p class="muted">
            Makes a labwork easier by the given number of steps on the scale
            Terrible, Hopeless, Insane, Impossible, Very easy. It cannot go past Very easy.
          </p>
        </div>
        <div class="operation__controls operation__controls--top">
          <div class="field">
            <label
                class="field__label"
                for="op-lower-work"
            >Labwork<span
                class="field__required"
                aria-hidden="true"
            >*</span></label>
            <RefSelect
                id="op-lower-work"
                v-model="loweredId"
                required
                entity="labworks"
                placeholder="Choose a labwork"
                :label="withDifficulty"
            />
          </div>
          <div
              class="field field--short"
              :class="{ 'is-invalid': stepsTouched && stepsError !== '' }"
          >
            <label
                class="field__label"
                for="op-lower-steps"
            >Steps<span
                class="field__required"
                aria-hidden="true"
            >*</span></label>
            <div class="field__control">
              <input
                  id="op-lower-steps"
                  v-model="steps"
                  class="input mono"
                  inputmode="numeric"
                  autocomplete="off"
                  aria-required="true"
                  :aria-invalid="stepsTouched && stepsError !== ''"
                  :aria-describedby="stepsTouched && stepsError ? 'op-lower-steps-tip op-lower-steps-error' : 'op-lower-steps-tip'"
                  @blur="stepsTouched = true"
              >
              <p
                  id="op-lower-steps-tip"
                  class="field__tip"
                  role="tooltip"
              >
                Whole number, at least 1.
              </p>
            </div>
            <p
                v-if="stepsTouched && stepsError"
                id="op-lower-steps-error"
                class="field__error"
            >
              {{ stepsError }}
            </p>
          </div>
          <div class="field field--action">
            <span
                class="field__label"
                aria-hidden="true"
            >&nbsp;</span>
            <button
                class="button"
                :disabled="lowered.pending || loweredId === '' || loweredLocked !== ''"
                @click="lower"
            >
              Lower
            </button>
          </div>
        </div>
        <OperationResult
            :operation="lowered"
            :waiting="loweredId === '' ? 'Choose a labwork to lower its difficulty.' : undefined"
            :blocked="loweredLocked || undefined"
        >
          <template v-if="lowered.result">
            <p class="result__value">
              {{ lowered.result.difficulty ? formatEnum(lowered.result.difficulty) : 'No difficulty' }}
            </p>
            <p class="muted">
              is now the difficulty of
              <NuxtLink
                  class="link link--inline"
                  :to="`/labworks/${lowered.result.id}`"
              >
                #{{ lowered.result.id }} {{ lowered.result.name }}
              </NuxtLink>
            </p>
          </template>
        </OperationResult>
      </section>

      <section
          class="operation"
          aria-labelledby="op-add"
      >
        <div class="operation__about">
          <h2 id="op-add">
            Add to a discipline
          </h2>
          <p class="muted">
            Puts a labwork into the programme of a discipline. A labwork of another discipline is moved.
          </p>
        </div>
        <div class="operation__controls">
          <div class="field">
            <label
                class="field__label"
                for="op-add-work"
            >Labwork<span
                class="field__required"
                aria-hidden="true"
            >*</span></label>
            <RefSelect
                id="op-add-work"
                v-model="addedId"
                required
                entity="labworks"
                placeholder="Choose a labwork"
                :label="withDiscipline"
            />
          </div>
          <div class="field">
            <label
                class="field__label"
                for="op-add-discipline"
            >Discipline<span
                class="field__required"
                aria-hidden="true"
            >*</span></label>
            <RefSelect
                id="op-add-discipline"
                v-model="disciplineId"
                required
                entity="disciplines"
                placeholder="Choose a discipline"
            />
          </div>
          <button
              class="button"
              :disabled="added.pending || addedId === '' || disciplineId === '' || addedLocked !== ''"
              @click="added.execute"
          >
            Add
          </button>
        </div>
        <OperationResult
            :operation="added"
            :waiting="addedId === '' || disciplineId === '' ? 'Choose a labwork and a discipline to add it to.' : undefined"
            :blocked="addedLocked || undefined"
        >
          <template v-if="added.result">
            <p class="result__value">
              {{ added.result.discipline!.name }}
            </p>
            <p class="muted">
              now has
              <NuxtLink
                  class="link link--inline"
                  :to="`/labworks/${added.result.id}`"
              >
                #{{ added.result.id }} {{ added.result.name }}
              </NuxtLink>
              in its programme
            </p>
          </template>
        </OperationResult>
      </section>
    </div>
  </section>
</template>
