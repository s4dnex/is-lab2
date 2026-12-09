/** What happened; it gives the notice its tint. */
export type ToastKind = 'created' | 'updated' | 'deleted'

export interface Toast {
  id: number
  text: string
  /** A second line: who made the change and when. */
  meta?: string
  kind: ToastKind
}

const toasts = ref<Toast[]>([])
let nextId = 1
const LIMIT = 3

/** Short notices about changes, shown in the corner of the screen. */
export function useToasts() {
  function notify(text: string, kind: ToastKind, meta?: string) {
    const id = nextId++
    toasts.value = [...toasts.value, { id, text, meta, kind }].slice(-LIMIT)
    setTimeout(() => dismiss(id), 7000)
  }

  function dismiss(id: number) {
    toasts.value = toasts.value.filter(toast => toast.id !== id)
  }

  function clear() {
    toasts.value = []
  }

  return { toasts, notify, dismiss, clear }
}
