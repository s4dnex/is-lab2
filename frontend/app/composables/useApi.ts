import type { Page, Problem } from '~/types/api'

/**
 * A failed request. `fields` holds the messages of a validation failure by field name, so that a
 * form can show each message next to its field; `errors` keeps them in the order of the server,
 * e.g. the errors of a rejected import file.
 */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    readonly fields: Record<string, string> = {},
    readonly errors: { field: string, message: string }[] = [],
    /** The operation of the import history a rejected import was recorded as. */
    readonly importId?: number,
  ) {
    super(message)
  }
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  query?: Record<string, string | number>
  body?: Record<string, unknown> | FormData
  /** A GET that must reach the server even when the same one was answered before. */
  fresh?: boolean
}

/** The requests that sign in or register: their 401 is a wrong password, not an ended session. */
const SIGN_IN_PATHS = ['/api/sessions', '/api/users']

export function useApi() {
  const baseURL = useRuntimeConfig().public.apiBase

  async function send<T>(path: string, { fresh: _, ...options }: RequestOptions): Promise<T> {
    try {
      // The session cookie goes with every request, also to the dev server on another port.
      return await $fetch<T>(path, { baseURL, credentials: 'include', ...options })
    }
    catch (error) {
      const failure = toApiError(error)
      if (failure.status === 401 && !(options.method === 'POST' && SIGN_IN_PATHS.includes(path))) {
        sessionEnded()
      }
      throw failure
    }
  }

  /**
   * Sends a request. A GET is answered from the cache (utils/queryClient) when the same path and
   * query were asked for before and nothing has changed since, e.g. a sorting clicked back; two
   * equal GETs on their way at once make one request. Other methods always reach the server.
   */
  async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
    if ((options.method ?? 'GET') !== 'GET') {
      return send<T>(path, options)
    }
    const queryKey = [path, options.query ?? {}]
    if (options.fresh) {
      queryClient.removeQueries({ queryKey, exact: true })
    }
    return queryClient.fetchQuery({
      queryKey,
      queryFn: () => send<T>(path, options),
    })
  }

  /** Loads every page of a collection, e.g. to fill a select with existing objects. */
  async function fetchAll<T>(path: string): Promise<T[]> {
    const items: T[] = []
    for (let page = 0; ; page++) {
      const response = await api<Page<T>>(path, { query: { page, size: 100 } })
      items.push(...response.content)
      if (page + 1 >= response.totalPages) {
        return items
      }
    }
  }

  return { api, fetchAll }
}

/** The server reports errors as problem details (RFC 9457). */
function toApiError(error: unknown): ApiError {
  const problem = (error as { data?: Problem }).data
  if (!problem?.status) {
    return new ApiError(0, 'The server is not reachable')
  }
  const errors = problem.errors ?? []
  const fields: Record<string, string> = {}
  for (const { field, message } of errors) {
    fields[field] ??= message
  }
  return new ApiError(problem.status, problem.detail ?? problem.title, fields, errors, problem.importId)
}

/**
 * The message of a broken rule, as a sentence that names the field: "Minimal point must be
 * greater than 0." A message that is a sentence of its own, such as "A person with this passport
 * ID already exists", is shown as it is.
 */
export function fieldMessage(label: string, message: string): string {
  const text = /^must\b/i.test(message) ? `${label} ${message.charAt(0).toLowerCase()}${message.slice(1)}` : message
  return /[.!?]$/.test(text) ? text : `${text}.`
}
