// Every page but the sign-in page needs a signed-in user. A page opened before signing in is
// remembered in `next` and opened after it.
export default defineNuxtRouteMiddleware(async (to) => {
  const session = useSession()
  await session.check()
  const signedIn = session.user.value !== null
  if (to.path === '/sign-in') {
    if (signedIn) {
      return navigateTo(nextPage(to.query.next))
    }
    return
  }
  if (!signedIn) {
    return navigateTo({ path: '/sign-in', query: to.fullPath === '/' ? {} : { next: to.fullPath } })
  }
})
