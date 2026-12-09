export const DIFFICULTIES = ['VERY_EASY', 'IMPOSSIBLE', 'INSANE', 'HOPELESS', 'TERRIBLE'] as const
export type Difficulty = typeof DIFFICULTIES[number]

export const COLORS = ['GREEN', 'RED', 'BLACK', 'YELLOW', 'ORANGE'] as const
export type Color = typeof COLORS[number]

export type Role = 'USER' | 'ADMIN'

export interface User {
    id: number
    username: string
    role: Role
}

/** The user who created an object. Only the owner or an administrator may change or delete it. */
export interface Owner {
    id: number
    username: string
}

export interface Coordinates {
    id: number
    x: number
    y: number
    owner: Owner
}

export interface Discipline {
    id: number
    name: string
    selfStudyHours: number
    labsCount: number | null
    owner: Owner
}

export interface Location {
    id: number
    x: number
    y: number
    z: number
    name: string
    owner: Owner
}

export interface Person {
    id: number
    name: string
    eyeColor: Color
    hairColor: Color
    location: Location | null
    birthday: string
    weight: number
    passportID: string | null
    owner: Owner
}

export interface LabWork {
    id: number
    name: string
    coordinates: Coordinates
    creationDate: string
    description: string | null
    difficulty: Difficulty | null
    discipline: Discipline | null
    minimalPoint: number
    author: Person
    owner: Owner
}

export interface Page<T> {
    content: T[]
    page: number
    size: number
    totalElements: number
    totalPages: number
}

export type EntityType = 'LABWORK' | 'COORDINATES' | 'DISCIPLINE' | 'PERSON' | 'LOCATION'

/** A change of an object; a cascading deletion sends one for every object it removed. */
export interface ChangeEvent {
    entity: EntityType
    action: 'CREATED' | 'UPDATED' | 'DELETED'
    id: number
    data: LabWork | Coordinates | Discipline | Person | Location | null
}

/**
 * A change of the import history: `CREATED` when an import starts, `UPDATED` when it ends. It
 * carries no data, since other users may not see the operation.
 */
export interface ImportChange {
    entity: 'IMPORT'
    action: 'CREATED' | 'UPDATED'
    id: number
    data: null
}

export type StreamEvent = ChangeEvent | ImportChange

export interface Problem {
    title: string
    status: number
    detail?: string
    errors?: { field: string, message: string }[]
    /** The operation of the import history that a rejected import was recorded as. */
    importId?: number
}

export type ImportStatus = 'IN_PROGRESS' | 'SUCCEEDED' | 'FAILED'

export interface ImportOperation {
    id: number
    status: ImportStatus
    user: Owner
    fileName: string | null
    startedAt: string
    finishedAt: string | null
    addedCount: number | null
    error: string | null
}
