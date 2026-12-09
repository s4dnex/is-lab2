<script setup lang="ts">
// Signing in and creating an account, side by side: the two halves of one pass. The rules of the
// account fields are those of the server; it checks them again and its message is shown under
// the field. After either, the page opened before signing in is shown.
definePageMeta({ layout: 'auth' })
useHead({ title: 'Sign in · Labworks' })

const route = useRoute()
const session = useSession()

interface Credentials {
  username: string
  password: string
  repeat: string
}

const signInValues = reactive<Credentials>({ username: '', password: '', repeat: '' })
const signInErrors = ref<Record<string, string>>({})
const signInFailure = ref('')
const signingIn = ref(false)

const registerValues = reactive<Credentials>({ username: '', password: '', repeat: '' })
const registerErrors = ref<Record<string, string>>({})
const registerFailure = ref('')
const registering = ref(false)

const USERNAME_TIP = '3 to 32 characters: Latin letters, digits and _ . -'
const PASSWORD_TIP = '6 to 72 characters.'

function signInRules(values: Credentials): Record<string, string> {
  const errors: Record<string, string> = {}
  if (values.username.trim() === '') errors.username = 'Username must not be blank.'
  if (values.password.trim() === '') errors.password = 'Password must not be blank.'
  return errors
}

function registerRules(values: Credentials): Record<string, string> {
  const errors: Record<string, string> = {}
  const name = values.username
  if (name.trim() === '') errors.username = 'Username must not be blank.'
  else if (name.length < 3 || name.length > 32) errors.username = 'Username must be 3 to 32 characters long.'
  else if (!/^[A-Za-z0-9_.-]+$/.test(name)) errors.username = 'Use only Latin letters, digits and the characters _ . -'
  if (values.password.trim() === '') errors.password = 'Password must not be blank.'
  else if (values.password.length < 6 || values.password.length > 72) errors.password = 'Password must be 6 to 72 characters long.'
  if (!errors.password && values.repeat !== values.password) errors.repeat = 'The passwords do not match.'
  return errors
}

const LABELS: Record<string, string> = { username: 'Username', password: 'Password' }

/** The messages of the server by field, as sentences that name the field. */
function serverErrors(error: ApiError): Record<string, string> {
  return Object.fromEntries(Object.entries(error.fields)
    .map(([field, message]) => [field, fieldMessage(LABELS[field] ?? field, message)]))
}

async function focusFirst(form: string, errors: Record<string, string>) {
  await nextTick()
  const first = ['username', 'password', 'repeat'].find(key => key in errors)
  if (first) {
    document.getElementById(`${form}-${first}`)?.focus()
  }
}

function goOn() {
  return navigateTo(nextPage(route.query.next), { replace: true })
}

async function signIn() {
  signInFailure.value = ''
  signInErrors.value = signInRules(signInValues)
  if (Object.keys(signInErrors.value).length > 0) {
    return focusFirst('sign-in', signInErrors.value)
  }
  signingIn.value = true
  try {
    await session.signIn(signInValues.username, signInValues.password)
    await goOn()
  }
  catch (e) {
    const error = e as ApiError
    signInErrors.value = serverErrors(error)
    if (Object.keys(signInErrors.value).length === 0) {
      signInFailure.value = error.status === 401 ? 'Invalid username or password. Check both and try again.' : error.message
    }
    signInValues.password = ''
    focusFirst('sign-in', signInErrors.value)
  }
  finally {
    signingIn.value = false
  }
}

async function register() {
  registerFailure.value = ''
  registerErrors.value = registerRules(registerValues)
  if (Object.keys(registerErrors.value).length > 0) {
    return focusFirst('register', registerErrors.value)
  }
  registering.value = true
  try {
    await session.register(registerValues.username, registerValues.password)
    await goOn()
  }
  catch (e) {
    const error = e as ApiError
    registerErrors.value = serverErrors(error)
    if (Object.keys(registerErrors.value).length === 0) {
      registerFailure.value = error.message
    }
    focusFirst('register', registerErrors.value)
  }
  finally {
    registering.value = false
  }
}
</script>

<template>
  <section class="entry">
    <header class="entry__head">
      <h1>Labworks</h1>
      <p class="muted">
        Everyone signed in sees every object. You can change and delete the objects you created;
        an administrator can change and delete all of them.
      </p>
    </header>

    <p
      v-if="session.notice.value"
      class="entry__notice"
      role="status"
    >
      <AppIcon name="alert" />
      {{ session.notice.value }}
    </p>

    <div class="entry__pass">
      <form
        class="entry__half"
        novalidate
        aria-labelledby="sign-in-title"
        @submit.prevent="signIn"
      >
        <h2 id="sign-in-title">
          Sign in
        </h2>
        <div
          class="field"
          :class="{ 'is-invalid': signInErrors.username }"
        >
          <label
            class="field__label"
            for="sign-in-username"
          >Username<span
            class="field__required"
            aria-hidden="true"
          >*</span></label>
          <input
            id="sign-in-username"
            v-model="signInValues.username"
            aria-required="true"
            class="input"
            autocomplete="username"
            autocapitalize="off"
            spellcheck="false"
            :aria-invalid="Boolean(signInErrors.username)"
            :aria-describedby="signInErrors.username ? 'sign-in-username-error' : undefined"
          >
          <p
            v-if="signInErrors.username"
            id="sign-in-username-error"
            class="field__error"
          >
            {{ signInErrors.username }}
          </p>
        </div>
        <div
          class="field"
          :class="{ 'is-invalid': signInErrors.password }"
        >
          <label
            class="field__label"
            for="sign-in-password"
          >Password<span
            class="field__required"
            aria-hidden="true"
          >*</span></label>
          <input
            id="sign-in-password"
            v-model="signInValues.password"
            aria-required="true"
            class="input"
            type="password"
            autocomplete="current-password"
            :aria-invalid="Boolean(signInErrors.password)"
            :aria-describedby="signInErrors.password ? 'sign-in-password-error' : undefined"
          >
          <p
            v-if="signInErrors.password"
            id="sign-in-password-error"
            class="field__error"
          >
            {{ signInErrors.password }}
          </p>
        </div>
        <p
          v-if="signInFailure"
          class="form__failure"
          role="alert"
        >
          {{ signInFailure }}
        </p>
        <div class="entry__actions">
          <button
            class="button button--primary"
            :disabled="signingIn"
          >
            {{ signingIn ? 'Signing in…' : 'Sign in' }}
          </button>
        </div>
      </form>

      <form
        class="entry__half"
        novalidate
        aria-labelledby="register-title"
        @submit.prevent="register"
      >
        <h2 id="register-title">
          Create an account
        </h2>
        <div
          class="field"
          :class="{ 'is-invalid': registerErrors.username }"
        >
          <label
            class="field__label"
            for="register-username"
          >Username<span
            class="field__required"
            aria-hidden="true"
          >*</span></label>
          <div class="field__control">
            <input
              id="register-username"
              v-model="registerValues.username"
              class="input"
              autocomplete="username"
              autocapitalize="off"
              spellcheck="false"
              aria-required="true"
              :aria-invalid="Boolean(registerErrors.username)"
              :aria-describedby="registerErrors.username ? 'register-username-tip register-username-error' : 'register-username-tip'"
            >
            <p
              id="register-username-tip"
              class="field__tip"
              role="tooltip"
            >
              {{ USERNAME_TIP }}
            </p>
          </div>
          <p
            v-if="registerErrors.username"
            id="register-username-error"
            class="field__error"
          >
            {{ registerErrors.username }}
          </p>
        </div>
        <div
          class="field"
          :class="{ 'is-invalid': registerErrors.password }"
        >
          <label
            class="field__label"
            for="register-password"
          >Password<span
            class="field__required"
            aria-hidden="true"
          >*</span></label>
          <div class="field__control">
            <input
              id="register-password"
              v-model="registerValues.password"
              class="input"
              type="password"
              autocomplete="new-password"
              aria-required="true"
              :aria-invalid="Boolean(registerErrors.password)"
              :aria-describedby="registerErrors.password ? 'register-password-tip register-password-error' : 'register-password-tip'"
            >
            <p
              id="register-password-tip"
              class="field__tip"
              role="tooltip"
            >
              {{ PASSWORD_TIP }}
            </p>
          </div>
          <p
            v-if="registerErrors.password"
            id="register-password-error"
            class="field__error"
          >
            {{ registerErrors.password }}
          </p>
        </div>
        <div
          class="field"
          :class="{ 'is-invalid': registerErrors.repeat }"
        >
          <label
            class="field__label"
            for="register-repeat"
          >Repeat the password<span
            class="field__required"
            aria-hidden="true"
          >*</span></label>
          <input
            id="register-repeat"
            v-model="registerValues.repeat"
            class="input"
            type="password"
            autocomplete="new-password"
            aria-required="true"
            :aria-invalid="Boolean(registerErrors.repeat)"
            :aria-describedby="registerErrors.repeat ? 'register-repeat-error' : undefined"
          >
          <p
            v-if="registerErrors.repeat"
            id="register-repeat-error"
            class="field__error"
          >
            {{ registerErrors.repeat }}
          </p>
        </div>
        <p
          v-if="registerFailure"
          class="form__failure"
          role="alert"
        >
          {{ registerFailure }}
        </p>
        <div class="entry__actions">
          <button
            class="button"
            :disabled="registering"
          >
            {{ registering ? 'Creating…' : 'Create account' }}
          </button>
        </div>
      </form>
    </div>
  </section>
</template>
