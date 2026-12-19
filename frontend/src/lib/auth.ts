/** Session storage for the SPA: the bearer token the GitHub flow hands over, and the member. */

const TOKEN_KEY = 'wgc.token'

export interface SessionUser {
  id: number
  githubId: string
  login: string
  name?: string | null
  email?: string | null
  avatarUrl?: string | null
  lastLoginAt?: string | null
}

export interface GithubStatus {
  configured: boolean
  requireVerifiedEmail: boolean
  allowList: boolean
}

export function getToken(): string | null {
  try {
    return localStorage.getItem(TOKEN_KEY)
  } catch {
    return null
  }
}

export function setToken(token: string | null) {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token)
    else localStorage.removeItem(TOKEN_KEY)
  } catch {
    /* storage can be blocked; the app still works for this page load */
  }
}

/** Reads the fragment the OAuth callback redirects with, and removes it from the address bar. */
export function takeFragmentToken(): { token: string | null; next: string | null } {
  const raw = window.location.hash.startsWith('#') ? window.location.hash.slice(1) : ''
  if (!raw) return { token: null, next: null }
  const params = new URLSearchParams(raw)
  const token = params.get('token')
  const next = params.get('next')
  if (token || next) {
    const url = new URL(window.location.href)
    url.hash = ''
    window.history.replaceState({}, '', url.toString())
  }
  return { token, next: next && next.startsWith('/') ? next : null }
}
