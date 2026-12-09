import type {FieldDef, Row} from './entities'

const INT32_MAX = 2147483647

export type FormValues = Record<string, string>

export function toFormValues(fields: FieldDef[], row: Row | null): FormValues {
    const values: FormValues = {}
    for (const field of fields) {
        const value = row && (field.from ? field.from(row) : (row as unknown as Record<string, unknown>)[field.key])
        values[field.key] = value == null ? '' : String(value)
    }
    return values
}

function signed(value: number): string {
    return String(value).replace('-', '−')
}

export function ruleHint(field: FieldDef): string {
    const parts: string[] = []
    if (field.type === 'integer') {
        parts.push('Whole number')
    } else if (field.type === 'number') {
        parts.push('Number')
    }
    if (field.greaterThan !== undefined) {
        parts.push(`greater than ${signed(field.greaterThan)}`)
    }
    if (field.max !== undefined) {
        parts.push(`at most ${signed(field.max)}`)
    }
    if (field.required && (field.type === 'text' || field.type === 'textarea')) {
        parts.push(parts.length > 0 ? 'not blank' : 'Must not be blank')
    }
    if (parts.length === 0) {
        return ''
    }
    return `${parts.join(', ')}.${field.type === 'number' ? ' For example, 12.5.' : ''}`
}

export function validate(fields: FieldDef[], values: FormValues): Record<string, string> {
    const errors: Record<string, string> = {}
    for (const field of fields) {
        const raw = values[field.key] ?? ''
        const error = raw.trim() === '' ? missingValueError(field) : valueError(field, raw.trim())
        if (error) {
            errors[field.key] = error
        }
    }
    return errors
}

function missingValueError(field: FieldDef): string | undefined {
    if (!field.required) {
        return undefined
    }
    switch (field.type) {
        case 'text':
        case 'textarea':
            return 'must not be blank'
        case 'ref':
        case 'enum':
            return 'must be chosen'
        case 'date':
            return 'must be a date'
        default:
            return 'must be filled in'
    }
}

function valueError(field: FieldDef, raw: string): string | undefined {
    if (field.type !== 'integer' && field.type !== 'number') {
        return undefined
    }
    const value = Number(raw.replace('−', '-'))
    if (field.type === 'integer') {
        if (!/^[-−]?\d+$/.test(raw)) {
            return 'must be a whole number'
        }
        if (!Number.isSafeInteger(value) || (field.int32 && Math.abs(value) > INT32_MAX)) {
            return field.int32 ? `must be between −${INT32_MAX} and ${INT32_MAX}` : 'must be a smaller number'
        }
    } else if (!/^[-−]?(\d+\.?\d*|\.\d+)$/.test(raw) || !Number.isFinite(value)) {
        return 'must be a number, e.g. 12.5'
    }
    if (field.greaterThan !== undefined && value <= field.greaterThan) {
        return `must be greater than ${signed(field.greaterThan)}`
    }
    if (field.max !== undefined && value > field.max) {
        return `must be at most ${signed(field.max)}`
    }
    return undefined
}

export function toRequest(fields: FieldDef[], values: FormValues): Record<string, unknown> {
    const body: Record<string, unknown> = {}
    for (const field of fields) {
        const raw = (values[field.key] ?? '').trim()
        if (raw === '') {
            body[field.key] = field.keepEmpty ? '' : null
        } else if (field.type === 'integer' || field.type === 'number' || field.type === 'ref') {
            body[field.key] = Number(raw.replace('−', '-'))
        } else {
            body[field.key] = field.type === 'text' || field.type === 'textarea' ? values[field.key] : raw
        }
    }
    return body
}
