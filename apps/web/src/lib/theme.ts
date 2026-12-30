import { useSyncExternalStore } from 'react'

export type ThemePreference = 'system' | 'light' | 'dark'
export type ResolvedTheme = 'light' | 'dark'

const STORAGE_KEY = 'cx-theme'
const META_LIGHT = '#fafafa'
const META_DARK = '#0a0a0b'

export function normalizeThemePreference(value: string | null): ThemePreference {
  return value === 'light' || value === 'dark' || value === 'system' ? value : 'system'
}

export function resolveThemePreference(pref: ThemePreference, systemDark: boolean): ResolvedTheme {
  if (pref === 'dark') return 'dark'
  if (pref === 'light') return 'light'
  return systemDark ? 'dark' : 'light'
}

function readStored(): ThemePreference {
  if (typeof window === 'undefined') return 'system'
  try {
    return normalizeThemePreference(window.localStorage.getItem(STORAGE_KEY))
  } catch {
    // Storage unavailable (private mode / disabled) — fall back to System.
    return 'system'
  }
}

function systemPrefersDark(): boolean {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return false
  return window.matchMedia('(prefers-color-scheme: dark)').matches
}

let pref: ThemePreference = readStored()
let systemDark = systemPrefersDark()
const listeners = new Set<() => void>()

function resolve(): ResolvedTheme {
  return resolveThemePreference(pref, systemDark)
}

function applyTheme(): void {
  if (typeof document === 'undefined') return
  const resolved = resolve()
  const root = document.documentElement
  if (root.dataset.theme !== resolved) root.dataset.theme = resolved
  root.style.colorScheme = resolved
  const meta = document.querySelector<HTMLMetaElement>('meta[name="theme-color"]')
  if (meta) meta.setAttribute('content', resolved === 'dark' ? META_DARK : META_LIGHT)
}

function emit(): void {
  for (const listener of listeners) listener()
}

if (typeof window !== 'undefined') {
  applyTheme()
  if (typeof window.matchMedia === 'function') {
    window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', (event) => {
      systemDark = event.matches
      applyTheme()
      emit()
    })
  }
  window.addEventListener('storage', (event) => {
    if (event.key !== STORAGE_KEY) return
    pref = readStored()
    applyTheme()
    emit()
  })
}

export function setThemePreference(theme: ThemePreference): void {
  pref = theme
  try {
    window.localStorage.setItem(STORAGE_KEY, theme)
  } catch {
    // Storage write failed — the in-memory preference still applies.
  }
  applyTheme()
  emit()
}

export function getThemePreference(): ThemePreference {
  return pref
}

function subscribeTheme(listener: () => void): () => void {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

function getThemeSnapshot(): string {
  return `${pref}:${resolve()}`
}

export function useTheme(): {
  pref: ThemePreference
  resolved: ResolvedTheme
  setPref: (next: ThemePreference) => void
} {
  // Snapshot is a primitive string so useSyncExternalStore stays stable across renders.
  const snapshot = useSyncExternalStore(subscribeTheme, getThemeSnapshot, () => 'system:light')
  const [currentPref, resolved] = snapshot.split(':') as [ThemePreference, ResolvedTheme]
  return { pref: currentPref, resolved, setPref: setThemePreference }
}

/** Runs inline in <head> before first paint so there is no light/dark flash. */
export const initThemeScript = `(function(){try{var k='${STORAGE_KEY}',p=localStorage.getItem(k);if(p!=='light'&&p!=='dark'&&p!=='system')p='system';var d=p==='dark'||(p==='system'&&window.matchMedia&&window.matchMedia('(prefers-color-scheme: dark)').matches);var r=document.documentElement;r.dataset.theme=d?'dark':'light';r.style.colorScheme=d?'dark':'light';var m=document.querySelector('meta[name="theme-color"]');if(m)m.setAttribute('content',d?'${META_DARK}':'${META_LIGHT}');}catch(e){}})();`
