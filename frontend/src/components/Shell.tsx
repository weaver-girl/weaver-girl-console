import { ApartmentOutlined, DashboardOutlined, LogoutOutlined, MenuOutlined, NodeIndexOutlined } from '@ant-design/icons'
import { Avatar, Button, Drawer, Grid, Layout, Menu, Space, Tooltip, Typography } from 'antd'
import { useState } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'
import type { SessionUser } from '../lib/auth'

const { Header, Sider, Content } = Layout

/**
 * The frame: a dark rail with the destinations on wide screens, collapsed into a drawer on narrow,
 * and the signed-in GitHub account on the right.
 */
export default function Shell({ user, onSignOut }: { user: SessionUser; onSignOut: () => void }) {
  const location = useLocation()
  const screens = Grid.useBreakpoint()
  const [drawer, setDrawer] = useState(false)
  const section = location.pathname.startsWith('/agents') ? '/agents' : '/'

  const items = [
    { key: '/', icon: <DashboardOutlined />, label: <Link to="/">总览</Link> },
    { key: '/agents', icon: <ApartmentOutlined />, label: <Link to="/agents">实例</Link> },
  ]
  const note = (
    <div style={{ padding: '16px 20px', color: '#9aa4b2', fontSize: 12, lineHeight: 1.7 }}>
      <NodeIndexOutlined /> 数据来自各实例的管理 API，与注册中心互补。
    </div>
  )
  const who = (
    <Space size={8}>
      <Avatar size={26} src={user.avatarUrl ?? undefined}>
        {(user.login ?? '?').slice(0, 1).toUpperCase()}
      </Avatar>
      <Typography.Text style={{ color: '#c4cdda', fontSize: 13 }}>@{user.login}</Typography.Text>
      <Tooltip title="退出登录">
        <Button
          type="text"
          size="small"
          icon={<LogoutOutlined style={{ color: '#9aa4b2' }} />}
          onClick={onSignOut}
          aria-label="退出登录"
        />
      </Tooltip>
    </Space>
  )

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Header style={{ display: 'flex', alignItems: 'center', gap: 12, paddingInline: 16 }}>
        {!screens.lg && (
          <Button
            type="text"
            icon={<MenuOutlined style={{ color: '#e8eef7' }} />}
            onClick={() => setDrawer(true)}
            aria-label="打开导航"
          />
        )}
        <Typography.Title level={4} style={{ color: '#e8eef7', margin: 0, letterSpacing: 0.5 }}>
          Weaver-Girl 控制台
        </Typography.Title>
        <Typography.Text style={{ color: '#7d8ba1', fontSize: 13 }}>织女 · 运行时控制面</Typography.Text>
        <div style={{ marginLeft: 'auto' }}>{who}</div>
      </Header>
      <Layout>
        {screens.lg && (
          <Sider width={200} theme="light" style={{ borderRight: '1px solid #e6e9ef' }}>
            <Menu mode="inline" selectedKeys={[section]} style={{ borderInlineEnd: 'none', paddingTop: 8 }} items={items} />
            {note}
          </Sider>
        )}
        <Drawer
          open={drawer}
          onClose={() => setDrawer(false)}
          placement="left"
          width={220}
          styles={{ body: { padding: 0 } }}
        >
          <Menu
            mode="inline"
            selectedKeys={[section]}
            onClick={() => setDrawer(false)}
            style={{ borderInlineEnd: 'none', paddingTop: 8 }}
            items={items}
          />
          {note}
        </Drawer>
        <Content style={{ padding: screens.lg ? 24 : 16, minWidth: 0 }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  )
}
