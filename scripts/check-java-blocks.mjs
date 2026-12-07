import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'

const LANGUAGES = ['fr', 'en']
const JAVA_LANG = new Set([
  'String', 'Integer', 'Long', 'Double', 'Boolean', 'Object', 'Override', 'Exception', 'RuntimeException',
  'IllegalArgumentException', 'IllegalStateException', 'Void', 'Number', 'Math', 'Class', 'Iterable',
  'Comparable', 'Deprecated', 'FunctionalInterface', 'SafeVarargs', 'SuppressWarnings', 'Record', 'Enum',
  'Character', 'Short', 'Byte', 'Float', 'System', 'Thread', 'Throwable', 'Error', 'CharSequence',
  'AutoCloseable', 'Runnable', 'StringBuilder',
])

function javaBlocks(text) {
  return [...text.matchAll(/```java\n([\s\S]*?)```/g)].map((m) => m[1])
}

function stripNoise(code) {
  return code
    .replace(/\/\*[\s\S]*?\*\//g, ' ')
    .replace(/\/\/.*$/gm, ' ')
    .replace(/"(?:\\.|[^"\\])*"/g, '""')
}

function definedIn(code) {
  return new Set([...code.matchAll(/\b(?:class|interface|record|enum)\s+([A-Z][A-Za-z0-9_]*)/g)].map((m) => m[1]))
}

function importedIn(code) {
  const names = new Set()
  for (const m of code.matchAll(/^import\s+(?:static\s+)?[\w.]+\.(\w+|\*);/gm)) names.add(m[1])
  return names
}

function usedIn(code) {
  const names = new Set()
  for (const m of code.matchAll(/(?<![.\w])([A-Z][A-Za-z0-9]*[a-z][A-Za-z0-9]*)\b/g)) names.add(m[1])
  return names
}

function enumConstants(code) {
  const names = new Set()
  for (const m of code.matchAll(/\benum\s+\w+\s*\{([^}]*)\}/g)) {
    for (const c of m[1].split(/[,;]/)) names.add(c.trim().split(/[\s(]/)[0])
  }
  return names
}

function modelClasses(language) {
  const text = readFileSync(join('docs', language, 'model.md'), 'utf8')
  const names = new Set()
  for (const block of javaBlocks(text)) definedIn(stripNoise(block)).forEach((n) => names.add(n))
  for (const m of text.matchAll(/^[│┌].*$/gm)) {
    for (const t of m[0].matchAll(/│ ([A-Z][A-Za-z]+)(?:\s{2}\(|\s+│)/g)) names.add(t[1])
  }
  return names
}

let failures = 0
for (const language of LANGUAGES) {
  const model = modelClasses(language)
  const dir = join('docs', language)
  for (const file of readdirSync(dir).filter((f) => f.endsWith('.md') && f !== 'model.md').sort()) {
    const blocks = javaBlocks(readFileSync(join(dir, file), 'utf8')).map(stripNoise)
    if (blocks.length === 0) continue
    const known = new Set(JAVA_LANG)
    const constants = new Set()
    blocks.forEach((b) => {
      definedIn(b).forEach((n) => known.add(n))
      importedIn(b).forEach((n) => known.add(n))
      enumConstants(b).forEach((n) => constants.add(n))
    })
    const used = new Set()
    blocks.forEach((b) => usedIn(b).forEach((n) => used.add(n)))
    const missing = [...used].filter((n) => !known.has(n) && !constants.has(n) && !model.has(n)).sort()
    if (missing.length > 0) {
      failures++
      console.log(`${dir}/${file}: ${missing.join(', ')}`)
    }
  }
}
console.log(failures === 0 ? 'every Java block is complete' : `${failures} page(s) use a class that is neither defined, imported nor in the model page`)
process.exit(failures === 0 ? 0 : 1)
