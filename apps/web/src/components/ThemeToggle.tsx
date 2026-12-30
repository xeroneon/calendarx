import * as React from 'react'
import { useTheme, type ThemePreference } from '~/lib/theme'

function MonitorIcon() {
  return (
    <svg
      width={13}
      height={13}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.9}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <rect x="3" y="4" width="18" height="12" rx="1.5" />
      <path d="M8 20h8M12 16v4" />
    </svg>
  )
}

function SunIcon() {
  return (
    <svg
      width={13}
      height={13}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.9}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <circle cx="12" cy="12" r="4" />
      <path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
    </svg>
  )
}

function MoonIcon() {
  return (
    <svg
      width={13}
      height={13}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.9}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M21 12.8A8.5 8.5 0 1 1 11.2 3a6.5 6.5 0 0 0 9.8 9.8z" />
    </svg>
  )
}

const OPTIONS: Array<{
  id: ThemePreference
  label: string
  title: string
  aria: string
  icon: () => React.ReactElement
}> = [
  {
    id: 'system',
    label: 'Auto',
    title: 'Match system appearance',
    aria: 'Match system appearance',
    icon: MonitorIcon,
  },
  { id: 'light', label: 'Paper', title: 'Paper (light)', aria: 'Paper theme (light)', icon: SunIcon },
  { id: 'dark', label: 'Carbon', title: 'Carbon (dark)', aria: 'Carbon theme (dark)', icon: MoonIcon },
]

export function ThemeToggle({
  className,
  value,
  onChange,
}: {
  className?: string
  value?: ThemePreference
  onChange?: (pref: ThemePreference) => void
}) {
  const theme = useTheme()
  const current = value ?? theme.pref
  return (
    <div
      className={`cl-theme-toggle${className ? ` ${className}` : ''}`}
      role="group"
      aria-label="Appearance"
    >
      {OPTIONS.map((option) => {
        const Icon = option.icon
        const active = current === option.id
        return (
          <button
            key={option.id}
            type="button"
            className={`cl-theme-seg${active ? ' is-active' : ''}`}
            aria-pressed={active}
            aria-label={option.aria}
            title={option.title}
            onClick={() => {
              if (value === undefined) theme.setPref(option.id)
              onChange?.(option.id)
            }}
          >
            <Icon />
            <span className="cl-theme-seg-label">{option.label}</span>
          </button>
        )
      })}
    </div>
  )
}
