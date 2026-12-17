import QRCode from 'qrcode'

// An import file is a PNG with one QR code. The code holds the JSON of the labworks, minified,
// encoded as UTF-8 and compressed by Deflate in the zlib format (RFC 1950), in byte mode:
//
//   JSON → Deflate (zlib) → QR code → PNG
//
// The server reads the file the other way round (QrImportDecoder) and checks every record.

/** The most bytes one QR code holds: version 40 with the lowest error correction (L). */
export const QR_CAPACITY = 2953

/** The upload limit of the server. */
export const MAX_FILE_BYTES = 2 * 1024 * 1024

export const IMPORT_FORMAT = 'labwork-import'

export interface BuiltFile {
  file: File
  /** A data URL of the PNG, for the preview. */
  url: string
  /** The bytes of the compressed JSON held by the code. */
  bytes: number
  /** The side of the image in pixels. */
  side: number
}

/** The JSON compressed by Deflate in the zlib format, as the browser's CompressionStream makes it. */
export async function compress(json: string): Promise<Uint8Array> {
  const stream = new Blob([new TextEncoder().encode(json)]).stream().pipeThrough(new CompressionStream('deflate'))
  return new Uint8Array(await new Response(stream).arrayBuffer())
}

/** Draws the compressed JSON as a QR code in byte mode and saves it as a PNG. */
export async function buildImportFile(data: unknown, fileName: string): Promise<BuiltFile> {
  const bytes = await compress(JSON.stringify(data))
  if (bytes.length > QR_CAPACITY) {
    throw new RangeError(`Compressed, the records take ${bytes.length} bytes, and one QR code holds ${QR_CAPACITY}. Split them into two files.`)
  }
  const segments = [{ data: new Uint8ClampedArray(bytes), mode: 'byte' as const }]
  const options = { errorCorrectionLevel: 'L' as const, margin: 4 }
  const modules = QRCode.create(segments, options).modules.size
  // Whole pixels per module keep the edges sharp; about 1000 pixels in all, at least 4 per module.
  const scale = Math.max(4, Math.floor(1000 / (modules + 2 * options.margin)))
  const url = await QRCode.toDataURL(segments, { ...options, scale, color: { dark: '#000000', light: '#ffffff' } })
  const blob = await (await fetch(url)).blob()
  return {
    file: new File([blob], fileName, { type: 'image/png' }),
    url,
    bytes: bytes.length,
    side: (modules + 2 * options.margin) * scale,
  }
}

/**
 * What the server will refuse in the shape of the file, before any record is checked: the rules
 * of the records themselves are the server's to check, so a file with wrong records can be made
 * on purpose.
 */
export function shapeProblem(data: unknown): string {
  if (typeof data !== 'object' || data === null || Array.isArray(data)) {
    return 'The file must be one JSON object with "format", "version" and "labWorks".'
  }
  const file = data as Record<string, unknown>
  if (file.format !== IMPORT_FORMAT) {
    return `"format" must be "${IMPORT_FORMAT}".`
  }
  if (file.version !== 1) {
    return '"version" must be 1.'
  }
  if (!Array.isArray(file.labWorks)) {
    return '"labWorks" must be a list of labworks.'
  }
  return ''
}

/**
 * A file of three labworks. Its passport IDs and discipline names end with a number of its own,
 * so another example can be imported as well: both are unique.
 */
export function exampleFile(): object {
  const tag = String(Math.floor(1000 + Math.random() * 9000))
  return {
    format: IMPORT_FORMAT,
    version: 1,
    labWorks: [
      {
        name: 'Sorting algorithms',
        coordinates: { x: 10, y: 20 },
        description: 'Quick sort, merge sort and heap sort compared on random arrays',
        difficulty: 'INSANE',
        discipline: { name: `Algorithms ${tag}`, selfStudyHours: 40, labsCount: 6 },
        minimalPoint: 12.5,
        author: {
          name: 'Ivan Petrov',
          eyeColor: 'GREEN',
          hairColor: 'BLACK',
          location: { x: 59.957, y: 30.308, z: 12.5, name: 'Kronverksky 49' },
          birthday: '2003-04-12',
          weight: 70,
          passportID: `4010 ${tag}01`,
        },
      },
      {
        name: 'Parcel tracking',
        coordinates: { x: -12, y: 7 },
        description: null,
        difficulty: 'HOPELESS',
        discipline: { name: `Information systems ${tag}`, selfStudyHours: 36, labsCount: 4 },
        minimalPoint: 8,
        author: {
          name: 'Anna Volkova',
          eyeColor: 'YELLOW',
          hairColor: 'RED',
          location: null,
          birthday: '2002-11-03',
          weight: 58,
          passportID: `4010 ${tag}02`,
        },
      },
      {
        name: 'Network sockets',
        coordinates: { x: 3, y: -41 },
        description: 'A chat over TCP with one server and many clients',
        difficulty: null,
        discipline: null,
        minimalPoint: 15,
        author: {
          name: 'Oleg Smirnov',
          eyeColor: 'BLACK',
          hairColor: 'BLACK',
          location: { x: 59.93, y: 30.33, z: 0, name: 'Lomonosova 9' },
          birthday: '2001-06-21',
          weight: 82,
          passportID: null,
        },
      },
    ],
  }
}

/** "8.4 KB", "1.2 MB". */
export function formatBytes(bytes: number): string {
  if (bytes < 1024) {
    return `${bytes} B`
  }
  return bytes < 1024 * 1024 ? `${(bytes / 1024).toFixed(1)} KB` : `${(bytes / 1024 / 1024).toFixed(1)} MB`
}
