import type { Router } from 'vue-router'
import type { Owner, User } from '~/types/api'

// The signed-in user, shared by the whole application. The server signs them in with
// tokens in HttpOnly cookies, which scripts cannot read, so the client asks the server who it signs in
// (GET /api/sessions/current). Every page but the sign-in page needs a user
// (middleware/auth.global.ts).

const user = ref<User | null>(null)
/** Whether the server has been asked who is signed in. */
let checked: Promise<void> | null = null
/** Why the user is on the sign-in page, e.g. the session ended while a page was open. */
const notice = ref('')
/** Kept from the first setup that uses the session: a failed request has no setup of its own. */
let router: Router | undefined

/** Forgets what was loaded for the previous user: other users may see other imports. */
function forgetData() {
  queryClient.clear()
  resetStore()
  useToasts().clear()
}

function signedIn(next: User) {
  forgetData()
  user.value = next
  notice.value = ''
  connectLive()
}

function signedOut() {
  disconnectLive()
  user.value = null
  forgetData()
}

/**
 * The server answered 401 to a request made while signed in, and the session could not be renewed,
 * e.g. the refresh token has expired or was revoked. The user is sent to the sign-in page and comes
 * back after signing in.
 */
export function sessionEnded() {
  if (!user.value) {
    return
  }
  signedOut()
  notice.value = 'Your session has ended. Sign in again to go on.'
  const route = router?.currentRoute.value
  if (route && route.path !== '/sign-in') {
    router!.push({ path: '/sign-in', query: { next: route.fullPath } })
  }
}

/** The signed-in user, for code that runs outside a component, e.g. on a change event. */
export function currentUser(): User | null {
  return user.value
}

export function useSession() {
  const { api } = useApi()
  router ??= useRouter()
  // The address of the event stream is read here, before the sign-in opens it.
  useLiveStatus()

  /** Asks the server once whether the cookies still sign someone in. */
  function check(): Promise<void> {
    checked ??= api<User>('/api/sessions/current', { fresh: true })
      .then(signedIn)
      .catch(() => {
        user.value = null
      })
    return checked
  }

  async function signIn(username: string, password: string) {
    const next = await api<User>('/api/sessions', { method: 'POST', body: { username, password } })
    signedIn(next)
  }

  /** Creates an account and signs in with it. */
  async function register(username: string, password: string) {
    await api<User>('/api/users', { method: 'POST', body: { username, password } })
    await signIn(username, password)
  }

  async function signOut() {
    try {
      await api('/api/sessions/current', { method: 'DELETE' })
    }
    finally {
      // Signed out on the server or not, this window forgets the user.
      signedOut()
      await router!.push('/sign-in')
    }
  }

  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  /** Whether the user may change and delete the object: an own one, or any for an administrator. */
  function canModify(row: { owner?: Owner } | null | undefined): boolean {
    return Boolean(user.value && row?.owner && (isAdmin.value || row.owner.id === user.value.id))
  }

  function isMine(owner: Owner | undefined): boolean {
    return Boolean(user.value && owner && owner.id === user.value.id)
  }

  /** "Owned by anna. Only the owner or an administrator can change it." */
  function lockedReason(row: { owner?: Owner } | null | undefined): string {
    return `Owned by ${row?.owner?.username ?? 'another user'}. Only the owner or an administrator can change it.`
  }

  return { user: readonly(user), notice, isAdmin, check, signIn, register, signOut, canModify, isMine, lockedReason }
}

/** Only a path of this application, so a crafted link cannot lead to another site. */
export function nextPage(next: unknown): string {
  return typeof next === 'string' && /^\/(?![/\\])/.test(next) ? next : '/'
}
