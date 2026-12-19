import { App as AntApp, ConfigProvider, Spin } from 'antd'
import zhCN from 'antd/locale/zh_CN'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import { useEffect, useState } from 'react'
import { Navigate, Route, Routes, useNavigate } from 'react-router-dom'
import AgentDetailPage from './pages/AgentDetailPage'
import AgentsPage from './pages/AgentsPage'
import DashboardPage from './pages/DashboardPage'
import LoginPage from './pages/LoginPage'
import Shell from './components/Shell'
import { api, setUnauthorizedHandler } from './api/client'
import { getToken, setToken } from './lib/auth'
import type { SessionUser } from './lib/auth'

dayjs.locale('zh-cn')

/** Brand tokens the pages share: a calm slate with one accent, not an Ant default. */
const theme = {
  token: {
    colorPrimary: '#2f5d8a',
    colorInfo: '#2f5d8a',
    borderRadius: 8,
    fontFamily:
      "-apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', sans-serif",
  },
  components: {
    Card: { paddingLG: 20 },
    Layout: { headerBg: '#0f1b2d', bodyBg: '#f4f6f9' },
  },
}

export default function App() {
  const [user, setUser] = useState<SessionUser | null>(null)
  const [checking, setChecking] = useState(true)
  const navigate = useNavigate()

  // Every API call that answers 401 drops the token and returns to the sign-in page.
  useEffect(() => {
    setUnauthorizedHandler(() => {
      setToken(null)
      setUser(null)
    })
  }, [])

  useEffect(() => {
    if (!getToken()) {
      setChecking(false)
      return
    }
    api
      .get<SessionUser>('/api/auth/github/me')
      .then(setUser)
      .catch(() => setToken(null))
      .finally(() => setChecking(false))
  }, [])

  const signedIn = (member: SessionUser) => {
    setUser(member)
    navigate('/', { replace: true })
  }

  if (checking) {
    return (
      <div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}>
        <Spin size="large" />
      </div>
    )
  }

  const signOut = () => {
    setToken(null)
    setUser(null)
    api.post('/api/auth/github/logout').catch(() => undefined)
  }

  return (
    <ConfigProvider locale={zhCN} theme={theme}>
      <AntApp>
        <Routes>
          <Route path="/login" element={<LoginPage onSignedIn={signedIn} />} />
          {user ? (
            <Route element={<Shell user={user} onSignOut={signOut} />}>
              <Route path="/" element={<DashboardPage />} />
              <Route path="/agents" element={<AgentsPage />} />
              <Route path="/agents/:id" element={<AgentDetailPage />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Route>
          ) : (
            <Route path="*" element={<Navigate to="/login" replace />} />
          )}
        </Routes>
      </AntApp>
    </ConfigProvider>
  )
}
