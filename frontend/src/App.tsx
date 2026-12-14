import { App as AntApp, ConfigProvider } from 'antd'
import zhCN from 'antd/locale/zh_CN'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import { Navigate, Route, Routes } from 'react-router-dom'
import AgentDetailPage from './pages/AgentDetailPage'
import AgentsPage from './pages/AgentsPage'
import DashboardPage from './pages/DashboardPage'
import Shell from './components/Shell'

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
  return (
    <ConfigProvider locale={zhCN} theme={theme}>
      <AntApp>
        <Routes>
          <Route element={<Shell />}>
            <Route path="/" element={<DashboardPage />} />
            <Route path="/agents" element={<AgentsPage />} />
            <Route path="/agents/:id" element={<AgentDetailPage />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Route>
        </Routes>
      </AntApp>
    </ConfigProvider>
  )
}
