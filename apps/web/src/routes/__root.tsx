/// <reference types="vite/client" />
import {
  HeadContent,
  Link,
  Outlet,
  Scripts,
  createRootRouteWithContext,
  useLocation,
} from '@tanstack/react-router'
import * as React from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { QueryClient } from '@tanstack/react-query'
import { Avatar, Menu, MenuContent, MenuItem, MenuSeparator, MenuTrigger, Sidebar } from '@calendarx/ui'
import { BrandLink } from '~/components/Brand'
import { DefaultCatchBoundary } from '~/components/DefaultCatchBoundary'
import { NotFound } from '~/components/NotFound'
import { ThemeToggle } from '~/components/ThemeToggle'
import { useAuth } from '~/hooks/useAuth'
import { usePushSync } from '~/hooks/usePushSync'
import { initThemeScript } from '~/lib/theme'
import { logout } from '~/server/auth'
import appCss from '~/styles/app.css?url'
import calendarCss from '~/styles/calendar.css?url'
import motionCss from '~/styles/motion.css?url'
import uiTokens from '@calendarx/ui/tokens.css?url'
import { seo } from '~/utils/seo'

export const Route = createRootRouteWithContext<{
  queryClient: QueryClient
}>()({
  head: () => ({
    meta: [
      { charSet: 'utf-8' },
      { name: 'viewport', content: 'width=device-width, initial-scale=1' },
      { name: 'theme-color', content: '#fafafa' },
      ...seo({
        title: 'CalendarX',
        description: 'Your CalDAV calendar + tasks — self-hosted, open-source.',
      }),
    ],
    links: [
      { rel: 'stylesheet', href: uiTokens },
      { rel: 'stylesheet', href: appCss },
      { rel: 'stylesheet', href: calendarCss },
      { rel: 'stylesheet', href: motionCss },
      { rel: 'icon', type: 'image/svg+xml', href: '/favicon.svg' },
      { rel: 'icon', type: 'image/png', sizes: '32x32', href: '/favicon-32x32.png' },
      { rel: 'icon', type: 'image/png', sizes: '16x16', href: '/favicon-16x16.png' },
      { rel: 'apple-touch-icon', href: '/apple-touch-icon.png' },
    ],
  }),
  notFoundComponent: () => <NotFound />,
  errorComponent: ({ error, reset }) => <DefaultCatchBoundary error={error} reset={reset} />,
  component: RootComponent,
})

/**
 * The app destinations shared by the sidebar and (in future) a command palette.
 * XER-693: the calendar is the home page at both `/` and `/calendar`, so there is
 * no separate "Home" entry — exactly two honest destinations remain. Each entry
 * carries an `isActive` predicate because the calendar routes resolve to the
 * same view at two paths (active state must point at the calendar, no
 * double-highlight).
 */
const NAV = [
  { to: '/calendar', label: 'Calendar', isActive: (p: string) => p === '/' || p.startsWith('/calendar') },
  { to: '/connect', label: 'Connection', isActive: (p: string) => p.startsWith('/connect') },
]

function RootComponent() {
  const location = useLocation()
  const auth = useAuth()
  const qc = useQueryClient()
  const authed = auth.state === 'authed'

  const signOut = useMutation({
    mutationFn: () => logout({ data: {} }),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ['auth'] })
      await qc.invalidateQueries({ queryKey: ['connections'] })
    },
  })

  // Native-only: keeps the device's UnifiedPush endpoint in sync with the server
  // (XER-335 Card C). No-op on the web / SSR.
  usePushSync()

  // Clean, chrome-free surface for the auth screen (login).
  const authPage = location.pathname === '/login'

  return (
    <RootDocument showNav={!authPage} onLogout={() => signOut.mutate()} authed={authed} user={auth.state === 'authed' ? auth.user : undefined} signOutPending={signOut.isPending}>
      <Outlet />
    </RootDocument>
  )
}

function RootDocument({
  children,
  showNav,
  onLogout,
  authed,
  user,
  signOutPending,
}: {
  children: React.ReactNode
  showNav?: boolean
  onLogout?: () => void
  authed?: boolean
  user?: { id: string; email: string }
  signOutPending?: boolean
}) {
  const path = useLocation().pathname
  const navLinks = NAV.map((n) => (
    <Link key={n.to} to={n.to} activeProps={{}} className={`sidebar-link${n.isActive(path) ? ' active' : ''}`}>
      {n.label}
    </Link>
  ))

  return (
    <html lang="en" suppressHydrationWarning>
      <head>
        <HeadContent />
        <script dangerouslySetInnerHTML={{ __html: initThemeScript }} />
      </head>
      <body>
        {showNav && (
          <Sidebar ariaLabel="Main navigation" asideId="app-sidebar" brand={<BrandLink />}>
            <nav className="sidebar-nav" aria-label="Main navigation">
              {navLinks}
            </nav>
            <div className="sidebar-footer">
              <ThemeToggle className="cl-sidebar-theme" />
              {authed && user && onLogout && (
                <ProfileMenu email={user.email} onLogout={onLogout} signOutPending={signOutPending} />
              )}
            </div>
          </Sidebar>
        )}
        <main className={showNav ? 'cl-main' : 'cl-shell-auth'}>
          <React.Suspense fallback={<div className="cl-empty">Loading…</div>}>
            {children}
          </React.Suspense>
        </main>
        <Scripts />
      </body>
    </html>
  )
}

/** Profile avatar + anchored account menu in the sidebar footer (mirrors cloud XER-218). */
function ProfileMenu({
  email,
  onLogout,
  signOutPending,
}: {
  email: string
  onLogout: () => void
  signOutPending?: boolean
}) {
  const name = email.split('@')[0] || email
  return (
    <Menu align="end" side="top">
      <MenuTrigger>
        <button
          type="button"
          className="profile-trigger"
          aria-label={`Account menu for ${name}`}
          aria-haspopup="menu"
        >
          <Avatar label={name} size={22} seed={email} />
        </button>
      </MenuTrigger>
      <MenuContent label={name}>
        <div className="profile-menu__email">{email}</div>
        <MenuSeparator />
        <MenuItem label="Log out" destructive onSelect={onLogout}>
          {signOutPending ? '…' : 'Log out'}
        </MenuItem>
      </MenuContent>
    </Menu>
  )
}