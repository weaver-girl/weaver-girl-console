import { Button, Result, Typography } from 'antd'
import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api/client'
import { getToken, setToken, takeFragmentToken } from '../lib/auth'
import type { GithubStatus, SessionUser } from '../lib/auth'

/** GitHub's mark, drawn locally so the page makes no external request. */
function GithubMark({ size = 17 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
      <path d="M8 0C3.58 0 0 3.58 0 8a8 8 0 0 0 5.47 7.59c.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2.82a7.6 7.6 0 0 1 2-.27c.68 0 1.36.09 2 .27 1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8 8 0 0 0 16 8c0-4.42-3.58-8-8-8Z" />
    </svg>
  )
}

/**
 * Sign-in: the one public page. It reads the token the OAuth callback left in the URL fragment,
 * offers "continue with GitHub", and reports why a sign-in failed.
 */
export default function LoginPage({ onSignedIn }: { onSignedIn: (user: SessionUser) => void }) {
  const navigate = useNavigate()
  const location = useLocation()
  const [status, setStatus] = useState<GithubStatus | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [starting, setStarting] = useState(false)

  const params = new URLSearchParams(location.search)
  const failure = params.get('message')
  const next = params.get('next') ?? '/'

  useEffect(() => {
    api
      .get<GithubStatus>('/api/auth/github/status')
      .then(setStatus)
      .catch(() => setStatus(null))
  }, [])

  // The callback lands here with `#token=…`; store it, then confirm it with the backend.
  useEffect(() => {
    const { token } = takeFragmentToken()
    if (!token) return
    setToken(token)
    api
      .get<SessionUser>('/api/auth/github/me')
      .then((user) => {
        onSignedIn(user)
        navigate(next, { replace: true })
      })
      .catch(() => {
        setToken(null)
        setError('会话校验失败，请重新登录')
      })
    // The fragment is consumed once on mount; the effect is intentionally not keyed on `navigate`.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  // A token from an earlier visit may still be valid.
  useEffect(() => {
    if (!getToken() || takeFragmentToken().token) return
    api
      .get<SessionUser>('/api/auth/github/me')
      .then((user) => {
        onSignedIn(user)
        navigate(next, { replace: true })
      })
      .catch(() => setToken(null))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const startGithub = async () => {
    setStarting(true)
    setError(null)
    try {
      const { authorizationUrl } = await api.get<{ authorizationUrl: string }>(
        `/api/auth/github/start?relative=true${next !== '/' ? `&next=${encodeURIComponent(next)}` : ''}`,
      )
      window.location.assign(authorizationUrl)
    } catch (e) {
      setStarting(false)
      setError(e instanceof Error ? e.message : '无法开始 GitHub 登录')
    }
  }

  return (
    <div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center', padding: 24 }}>
      <div style={{ width: '100%', maxWidth: 440 }}>
        <Typography.Title level={3} style={{ marginBottom: 4 }}>
          Weaver-Girl 控制台
        </Typography.Title>
        <Typography.Paragraph type="secondary" style={{ marginBottom: 24 }}>
          织女 · 运行时控制面：实例群、实时采集、Hook 下发与 AI 判定。
        </Typography.Paragraph>
        {failure || error ? (
          <Result
            status="error"
            title="登录未完成"
            subTitle={failure ?? error}
            style={{ padding: 16, marginBottom: 16 }}
          />
        ) : null}
        {status && !status.configured ? (
          <Result
            status="warning"
            title="本部署没有配置 GitHub 登录"
            subTitle="后端缺少 OAuth 应用凭据（CONSOLE_GITHUB_CLIENT_ID / SECRET）。请联系部署者。"
          />
        ) : (
          <Button
            type="primary"
            size="large"
            block
            icon={<GithubMark />}
            loading={starting}
            onClick={startGithub}
          >
            使用 GitHub 登录
          </Button>
        )}
        <Typography.Paragraph type="secondary" style={{ marginTop: 16, fontSize: 12 }}>
          登录即证明你是该 GitHub 账号的持有者；控制台不保存密码。
          {status?.allowList ? ' 本部署只接受允许名单内的账号。' : null}
          {status?.requireVerifiedEmail ? ' GitHub 邮箱需已验证。' : null}
        </Typography.Paragraph>
        <Link to="/">返回首页</Link>
      </div>
    </div>
  )
}
