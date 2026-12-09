/**
 * State of one special operation: its last result, its error, whether it is running and when
 * the data changed after the result was received.
 */
export function useOperation<T>(run: () => Promise<T>) {
  const result = ref<T>()
  const error = ref('')
  const pending = ref(false)
  const ranAt = ref<Date | null>(null)
  const staleSince = ref<Date | null>(null)

  async function execute() {
    pending.value = true
    error.value = ''
    try {
      result.value = await run()
      ranAt.value = new Date()
      staleSince.value = null
    }
    catch (e) {
      const failure = e as ApiError
      const fields = Object.entries(failure.fields).map(([field, message]) => fieldMessage(field, message))
      result.value = undefined
      error.value = fields.join(' ') || failure.message
    }
    finally {
      pending.value = false
    }
  }

  // A result computed from data that has changed since is marked as out of date.
  // The change made by the operation itself comes back a moment after its result.
  watch(useLastChange(), () => {
    if (ranAt.value && !staleSince.value && !pending.value && Date.now() - ranAt.value.getTime() > 1500) {
      staleSince.value = new Date()
    }
  })

  return reactive({ result, error, pending, ranAt, staleSince, execute })
}
