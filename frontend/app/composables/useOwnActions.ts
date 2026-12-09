import type { EntityType } from '~/types/api'

// Changes made in this window, remembered for a few seconds so that the change event that comes
// back from the server can be told apart from a change made in another window.
const recent = new Map<string, number>()
const MEMORY = 5000
/** When this window last sent an import file: the IDs of the objects it creates are not known. */
let importedAt = 0

export function useOwnActions() {
  function remember(type: EntityType, id: number) {
    recent.set(`${type}:${id}`, Date.now())
  }

  function isOwn(type: EntityType, id: number): boolean {
    const at = recent.get(`${type}:${id}`)
    return at !== undefined && Date.now() - at < MEMORY
  }

  function rememberImport() {
    importedAt = Date.now()
  }

  function isOwnImport(): boolean {
    return Date.now() - importedAt < MEMORY
  }

  return { remember, isOwn, rememberImport, isOwnImport }
}
