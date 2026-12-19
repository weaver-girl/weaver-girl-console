/** The one fetch wrapper the pages use; every failure becomes an Error with the server's message. */

import { getToken } from '../lib/auth'

export class ApiError extends Error {
  status: number
  code?: string

  constructor(status: number, message: string, code?: string) {
    super(message)
    this.status = status
    this.code = code
  }
}

/** Called on a 401, so the app can drop the stale token and send the browser to sign in. */
let onUnauthorized: () => void = () => {}
export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const headers = new Headers(init?.headers)
  const token = getToken()
  if (token) headers.set('Authorization', `Bearer ${token}`)
  if (init?.body && !(init.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  const response = await fetch(path, { ...init, headers })
  if (!response.ok) {
    if (response.status === 401) onUnauthorized()
    let message = `HTTP ${response.status}`
    let code: string | undefined
    try {
      const body = (await response.json()) as { error?: string; message?: string; code?: string }
      if (body.error) message = body.error
      else if (body.message) message = body.message
      code = body.code
    } catch {
      /* not an envelope */
    }
    throw new ApiError(response.status, message, code)
  }
  return (await response.json()) as T
}

export const api = {
  get<T>(path: string) {
    return request<T>(path)
  },
  post<T>(path: string, body?: unknown) {
    return request<T>(path, { method: 'POST', body: body === undefined ? undefined : JSON.stringify(body) })
  },
  put<T>(path: string, body: unknown) {
    return request<T>(path, { method: 'PUT', body: JSON.stringify(body) })
  },
  del<T>(path: string) {
    return request<T>(path, { method: 'DELETE' })
  },
}
