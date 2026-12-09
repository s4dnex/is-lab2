import type {Coordinates, Discipline, EntityType, LabWork, Location, Owner, Person} from '~/types/api'
import {COLORS, DIFFICULTIES} from '~/types/api'

export type EntityKey = 'labworks' | 'coordinates' | 'disciplines' | 'persons' | 'locations'

export interface Row {
    id: number
    /** Every object of the server has one; only the owner or an administrator may change it. */
    owner?: Owner
}

export interface ColumnDef<T = Row> {
    label: string
    value: (row: T) => string | number | null
    /** Value of the `sort` query parameter; the column is not sortable without it. */
    sort?: string
    /** Name of the exact-match filter query parameter (string columns only). */
    filter?: string
    /** Allowed values of an enum column. */
    options?: readonly string[]
    numeric?: boolean
    /** Numbers and codes are set in the monospaced face. */
    mono?: boolean
    /** Long text is cut to one line in the table. */
    clip?: boolean
    /** The column takes the width the other columns leave. */
    fill?: boolean
    /** The column stays in place when a narrow table is scrolled sideways. */
    sticky?: boolean
    /** The column names the owner of the object; the user's own objects are marked. */
    owner?: boolean
}

export interface FieldDef<T = Row> {
    /** Property of the request body. */
    key: string
    label: string
    type: 'text' | 'textarea' | 'integer' | 'number' | 'date' | 'enum' | 'ref'
    required?: boolean
    /** An optional string that is sent as an empty string instead of null. */
    keepEmpty?: boolean
    /** The value must be greater than this number. */
    greaterThan?: number
    max?: number
    /** The value must fit into a Java int. */
    int32?: boolean
    options?: readonly string[]
    /** Kind of the linked object the user chooses from. */
    ref?: EntityKey
    /** The field takes the whole width of the form. */
    wide?: boolean
    /** Reads the current value from an existing object; `row[key]` by default. */
    from?: (row: T) => unknown
}

/** The owner column, the last of every table. The server does not sort or filter by it. */
const OWNER_COLUMN: ColumnDef = {label: 'Owner', value: row => row.owner?.username ?? null, clip: true, owner: true}

/** One line of a pass: a label and a value. */
export interface Pair {
    label: string
    value: string | number | null
    mono?: boolean
}

/** One segment of a pass: an object, or the object linked to it. */
export interface Segment {
    title: string
    /** ID of the object of the segment, shown next to the title. */
    id?: number
    /** Where the linked object is shown in its own section. */
    link?: string
    pairs: Pair[]
    /** Text shown when the linked object is absent. */
    empty?: string
    /** Text that does not fit into pairs, e.g. a description. */
    note?: string | null
}

/** Objects removed by a cascading deletion, grouped by kind. */
export interface CascadeGroup {
    entity: EntityKey
    rows: Row[]
}

/** A kind of objects deleted together with an object. */
export interface DependentDef {
    entity: EntityKey
    /**
     * Whether `row` depends on the object `id`. `found` holds the IDs of the dependents of the
     * kinds listed before, e.g. the persons living at a location for the labworks of those persons.
     */
    of: (row: Row, id: number, found: Map<EntityKey, Set<number>>) => boolean
}

function dependent<T extends Row>(
    entity: EntityKey,
    of: (row: T, id: number, found: Map<EntityKey, Set<number>>) => boolean,
): DependentDef {
    return {entity, of: of as DependentDef['of']}
}

export interface EntityDef<T = Row> {
    key: EntityKey
    event: EntityType
    path: string
    singular: string
    plural: string
    /** How an object is named in selects, notices and titles, without its ID. */
    name: (row: T) => string
    columns: ColumnDef<T>[]
    fields: FieldDef<T>[]
    /** The pass of an object: the object itself and the objects linked to it. */
    segments: (row: T) => Segment[]
    /** What a deletion of the object removes as well, kind by kind. */
    dependents?: DependentDef[]
    /** The object has a page of its own at `/{key}/{id}`. */
    details?: boolean
}

function define<T extends Row>(def: EntityDef<T>): EntityDef {
    return def as unknown as EntityDef
}

function workSegment(work: LabWork): Segment {
    return {
        title: 'Labwork',
        id: work.id,
        link: `/labworks/${work.id}`,
        pairs: [
            {label: 'Created', value: formatShortDateTime(work.creationDate)},
            {label: 'Difficulty', value: work.difficulty && formatEnum(work.difficulty)},
            {label: 'Minimal point', value: work.minimalPoint, mono: true},
        ],
        note: work.description,
    }
}

function personSegment(person: Person): Segment {
    return {
        title: 'Author',
        id: person.id,
        link: `/persons?select=${person.id}`,
        pairs: [
            {label: 'Name', value: person.name},
            {label: 'Eye color', value: formatEnum(person.eyeColor)},
            {label: 'Hair color', value: formatEnum(person.hairColor)},
            {label: 'Birthday', value: formatDate(person.birthday)},
            {label: 'Weight', value: person.weight, mono: true},
            {label: 'Passport ID', value: person.passportID, mono: true},
        ],
    }
}

function locationSegment(location: Location | null, title: string): Segment {
    return {
        title,
        id: location?.id,
        link: location ? `/locations?select=${location.id}` : undefined,
        empty: 'No location.',
        pairs: location
            ? [
                {label: 'Name', value: location.name},
                {label: 'X, Y, Z', value: `${location.x}, ${location.y}, ${location.z}`, mono: true},
            ]
            : [],
    }
}

function coordinatesSegment(coordinates: Coordinates): Segment {
    return {
        title: 'Coordinates',
        id: coordinates.id,
        link: `/coordinates?select=${coordinates.id}`,
        pairs: [
            {label: 'X', value: coordinates.x, mono: true},
            {label: 'Y', value: coordinates.y, mono: true},
        ],
    }
}

function disciplineSegment(discipline: Discipline | null): Segment {
    return {
        title: 'Discipline',
        id: discipline?.id,
        link: discipline ? `/disciplines?select=${discipline.id}` : undefined,
        empty: 'Not in the programme of any discipline.',
        pairs: discipline
            ? [
                {label: 'Name', value: discipline.name},
                {label: 'Self-study hours', value: discipline.selfStudyHours, mono: true},
                {label: 'Labs count', value: discipline.labsCount, mono: true},
            ]
            : [],
    }
}

export const entities: Record<EntityKey, EntityDef> = {
    labworks: define<LabWork>({
        key: 'labworks',
        event: 'LABWORK',
        path: '/api/labworks',
        singular: 'Labwork',
        plural: 'Labworks',
        name: row => row.name,
        columns: [
            {label: 'ID', value: row => row.id, sort: 'id', mono: true, sticky: true},
            {label: 'Name', value: row => row.name, sort: 'name', filter: 'name', clip: true, sticky: true},
            {label: 'Coordinates', value: row => coordinatesLabel(row.coordinates), sort: 'coordinates.x', mono: true},
            {label: 'Created', value: row => formatShortDateTime(row.creationDate), sort: 'creationDate'},
            {
                label: 'Description',
                value: row => row.description,
                sort: 'description',
                filter: 'description',
                clip: true,
                fill: true,
            },
            {
                label: 'Difficulty',
                value: row => row.difficulty && formatEnum(row.difficulty),
                sort: 'difficulty',
                filter: 'difficulty',
                options: DIFFICULTIES,
            },
            {
                label: 'Discipline',
                value: row => row.discipline && row.discipline.name,
                sort: 'discipline.name',
                filter: 'disciplineName',
                clip: true,
            },
            {label: 'Minimal point', value: row => row.minimalPoint, sort: 'minimalPoint', numeric: true, mono: true},
            {label: 'Author', value: row => row.author.name, sort: 'author.name', filter: 'authorName', clip: true},
            OWNER_COLUMN,
        ],
        fields: [
            {key: 'name', label: 'Name', type: 'text', required: true, wide: true},
            {key: 'minimalPoint', label: 'Minimal point', type: 'number', required: true, greaterThan: 0},
            {key: 'difficulty', label: 'Difficulty', type: 'enum', options: DIFFICULTIES},
            {
                key: 'coordinatesId',
                label: 'Coordinates',
                type: 'ref',
                ref: 'coordinates',
                required: true,
                from: row => row.coordinates.id,
            },
            {key: 'authorId', label: 'Author', type: 'ref', ref: 'persons', required: true, from: row => row.author.id},
            {
                key: 'disciplineId',
                label: 'Discipline',
                type: 'ref',
                ref: 'disciplines',
                wide: true,
                from: row => row.discipline?.id,
            },
            {key: 'description', label: 'Description', type: 'textarea', wide: true},
        ],
        segments: work => [
            workSegment(work),
            personSegment(work.author),
            locationSegment(work.author.location, 'Author’s location'),
            coordinatesSegment(work.coordinates),
            disciplineSegment(work.discipline),
        ],
        details: true,
    }),

    coordinates: define<Coordinates>({
        key: 'coordinates',
        event: 'COORDINATES',
        path: '/api/coordinates',
        singular: 'Coordinates',
        plural: 'Coordinates',
        name: row => coordinatesLabel(row),
        columns: [
            {label: 'ID', value: row => row.id, sort: 'id', mono: true, sticky: true},
            {label: 'X', value: row => row.x, sort: 'x', numeric: true, mono: true},
            {label: 'Y', value: row => row.y, sort: 'y', numeric: true, mono: true},
            OWNER_COLUMN,
        ],
        fields: [
            {key: 'x', label: 'X', type: 'integer', required: true, greaterThan: -249},
            {key: 'y', label: 'Y', type: 'integer', required: true, max: 63, int32: true},
        ],
        segments: row => [{...coordinatesSegment(row), link: undefined}],
        dependents: [dependent<LabWork>('labworks', (work, id) => work.coordinates.id === id)],
    }),

    disciplines: define<Discipline>({
        key: 'disciplines',
        event: 'DISCIPLINE',
        path: '/api/disciplines',
        singular: 'Discipline',
        plural: 'Disciplines',
        name: row => row.name,
        columns: [
            {label: 'ID', value: row => row.id, sort: 'id', mono: true, sticky: true},
            {label: 'Name', value: row => row.name, sort: 'name', filter: 'name', clip: true, sticky: true},
            {
                label: 'Self-study hours',
                value: row => row.selfStudyHours,
                sort: 'selfStudyHours',
                numeric: true,
                mono: true
            },
            {label: 'Labs count', value: row => row.labsCount, sort: 'labsCount', numeric: true, mono: true},
            OWNER_COLUMN,
        ],
        fields: [
            {key: 'name', label: 'Name', type: 'text', required: true, wide: true},
            {key: 'selfStudyHours', label: 'Self-study hours', type: 'integer', required: true},
            {key: 'labsCount', label: 'Labs count', type: 'integer'},
        ],
        segments: row => [{...disciplineSegment(row), link: undefined}],
        dependents: [dependent<LabWork>('labworks', (work, id) => work.discipline?.id === id)],
    }),

    persons: define<Person>({
        key: 'persons',
        event: 'PERSON',
        path: '/api/persons',
        singular: 'Person',
        plural: 'Persons',
        name: row => row.name,
        columns: [
            {label: 'ID', value: row => row.id, sort: 'id', mono: true, sticky: true},
            {label: 'Name', value: row => row.name, sort: 'name', filter: 'name', clip: true, sticky: true},
            {
                label: 'Eye color',
                value: row => formatEnum(row.eyeColor),
                sort: 'eyeColor',
                filter: 'eyeColor',
                options: COLORS
            },
            {
                label: 'Hair color',
                value: row => formatEnum(row.hairColor),
                sort: 'hairColor',
                filter: 'hairColor',
                options: COLORS,
            },
            {
                label: 'Location',
                value: row => row.location && locationLabel(row.location),
                sort: 'location.name',
                filter: 'locationName',
                clip: true,
            },
            {label: 'Birthday', value: row => formatDate(row.birthday), sort: 'birthday'},
            {label: 'Weight', value: row => row.weight, sort: 'weight', numeric: true, mono: true},
            {
                label: 'Passport ID',
                value: row => row.passportID,
                sort: 'passportID',
                filter: 'passportID',
                clip: true,
                mono: true,
            },
            OWNER_COLUMN,
        ],
        fields: [
            {key: 'name', label: 'Name', type: 'text', required: true, wide: true},
            {key: 'eyeColor', label: 'Eye color', type: 'enum', options: COLORS, required: true},
            {key: 'hairColor', label: 'Hair color', type: 'enum', options: COLORS, required: true},
            {key: 'birthday', label: 'Birthday', type: 'date', required: true},
            {key: 'weight', label: 'Weight', type: 'integer', required: true, greaterThan: 0, int32: true},
            {key: 'locationId', label: 'Location', type: 'ref', ref: 'locations', from: row => row.location?.id},
            {key: 'passportID', label: 'Passport ID', type: 'text'},
        ],
        segments: row => [
            {...personSegment(row), title: 'Person', link: undefined},
            locationSegment(row.location, 'Location'),
        ],
        dependents: [dependent<LabWork>('labworks', (work, id) => work.author.id === id)],
    }),

    locations: define<Location>({
        key: 'locations',
        event: 'LOCATION',
        path: '/api/locations',
        singular: 'Location',
        plural: 'Locations',
        name: row => locationLabel(row),
        columns: [
            {label: 'ID', value: row => row.id, sort: 'id', mono: true, sticky: true},
            {label: 'Name', value: row => row.name, sort: 'name', filter: 'name', clip: true, sticky: true},
            {label: 'X', value: row => row.x, sort: 'x', numeric: true, mono: true},
            {label: 'Y', value: row => row.y, sort: 'y', numeric: true, mono: true},
            {label: 'Z', value: row => row.z, sort: 'z', numeric: true, mono: true},
            OWNER_COLUMN,
        ],
        fields: [
            {key: 'name', label: 'Name', type: 'text', keepEmpty: true, wide: true},
            {key: 'x', label: 'X', type: 'number', required: true},
            {key: 'y', label: 'Y', type: 'number', required: true},
            {key: 'z', label: 'Z', type: 'number', required: true},
        ],
        segments: row => [{...locationSegment(row, 'Location'), link: undefined}],
        // A person living at the location is deleted, and so are the labworks of that person.
        dependents: [
            dependent<Person>('persons', (person, id) => person.location?.id === id),
            dependent<LabWork>('labworks', (work, _id, found) => found.get('persons')!.has(work.author.id)),
        ],
    }),
}

/**
 * What a deletion of the object `id` removes as well, worked out from every object of the
 * dependent kinds (`rowsOf` gives them).
 */
export function dependentsOf(def: EntityDef, id: number, rowsOf: (entity: EntityKey) => Row[]): CascadeGroup[] {
    const found = new Map<EntityKey, Set<number>>()
    const groups: CascadeGroup[] = []
    for (const kind of def.dependents ?? []) {
        const rows = rowsOf(kind.entity).filter(row => kind.of(row, id, found))
        found.set(kind.entity, new Set(rows.map(row => row.id)))
        groups.push({entity: kind.entity, rows})
    }
    return groups
}

/** Properties through which an object holds a copy of a linked object, and the kind of that object. */
export const LINKS: Record<string, EntityType> = {
    coordinates: 'COORDINATES',
    discipline: 'DISCIPLINE',
    author: 'PERSON',
    location: 'LOCATION',
}

/** The entity described for a kind of change event. */
export function entityOf(type: EntityType): EntityDef {
    return Object.values(entities).find(def => def.event === type)!
}

/** "Labwork #4 · Parcel tracking"; "labwork #4 · Parcel tracking" inside a sentence. */
export function titleOf(def: EntityDef, row: Row, inSentence = false): string {
    const kind = inSentence ? def.singular.toLowerCase() : def.singular
    const name = def.name(row)
    return name ? `${kind} #${row.id} · ${name}` : `${kind} #${row.id}`
}

/** "#4 · Parcel tracking", the text of an option in a select. */
export function optionLabel(def: EntityDef, row: Row): string {
    const name = def.name(row)
    return name ? `#${row.id} · ${name}` : `#${row.id}`
}

export function coordinatesLabel(coordinates: Coordinates): string {
    return `(${coordinates.x}, ${coordinates.y})`
}

export function locationLabel(location: Location): string {
    return location.name || `(${location.x}, ${location.y}, ${location.z})`
}

// Names of objects seen by this client, so that a notice about an object deleted elsewhere
// can still name it.
const names = new Map<string, string>()

export function rememberNames(def: EntityDef, rows: Row[]) {
    for (const row of rows) {
        names.set(`${def.event}:${row.id}`, def.name(row))
    }
}

export function knownName(type: EntityType, id: number): string | undefined {
    return names.get(`${type}:${id}`)
}
