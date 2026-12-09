import type { ChangeEvent, StreamEvent } from '~/types/api'

// The connection to the server-sent events stream, shared by the whole application. It is open
// while a user is signed in, since the stream needs the session. It only receives the change
// events: the changes of objects are applied in one place, the store (useLiveStore); the changes
// of the import history go to the components that show it (onImportChange).
const connected = ref(false)
/** When the client last heard from the server: the connection opened or a change arrived. */
const lastSync = ref<Date | null>(null)
let source: EventSource | null = null
let batch: ChangeEvent[] = []
let timer: ReturnType<typeof setTimeout> | undefined
let retry: ReturnType<typeof setTimeout> | undefined
let baseURL = ''
const importListeners = new Set<() => void>()

export function connectLive() {
  if (source) {
    return
  }
  clearTimeout(retry)
  let lost = false
  source = new EventSource(`${baseURL}/api/events`, { withCredentials: true })
  source.onopen = () => {
    connected.value = true
    lastSync.value = new Date()
    if (lost) {
      lost = false
      reloadAll()
      importListeners.forEach(listener => listener())
    }
  }
  source.onerror = () => {
    connected.value = false
    lost = true
    // The browser reconnects by itself after a network failure, but not after an answer other
    // than the stream, e.g. 401 when the session ended with a restart of the server. Then a
    // request finds out whether the user is still signed in (a 401 sends them to sign in), and
    // the stream is opened anew.
    if (source?.readyState === EventSource.CLOSED) {
      source = null
      retry = setTimeout(() => {
        $fetch('/api/sessions/current', { baseURL, credentials: 'include' })
          .then(() => connectLive())
          .catch((error: { status?: number }) => {
            if (error.status === 401) {
              // The sign-in opens the stream again.
              sessionEnded()
            }
            else {
              // The server is not reachable yet.
              retry = setTimeout(connectLive, 3000)
            }
          })
      }, 1000)
    }
  }
  source.addEventListener('change', (message) => {
    const event = JSON.parse(message.data) as StreamEvent
    lastSync.value = new Date()
    if (event.entity === 'IMPORT') {
      importListeners.forEach(listener => listener())
      return
    }
    batch.push(event)
    // A cascading deletion reports every removed object, and an import every created one, so
    // the events are applied together.
    clearTimeout(timer)
    timer = setTimeout(() => {
      const events = batch
      batch = []
      applyChanges(events)
    }, 100)
  })
}

export function disconnectLive() {
  clearTimeout(retry)
  clearTimeout(timer)
  batch = []
  source?.close()
  source = null
  connected.value = false
}

export function useLiveStatus() {
  baseURL = useRuntimeConfig().public.apiBase
  return { connected, lastSync }
}

/** Calls `listener` whenever the import history changes; it stops when the component unmounts. */
export function onImportChange(listener: () => void) {
  importListeners.add(listener)
  onUnmounted(() => importListeners.delete(listener))
}
