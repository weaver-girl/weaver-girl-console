import { ApartmentOutlined, DashboardOutlined, MenuOutlined, NodeIndexOutlined } from '@ant-design/icons'
import { Button, Drawer, Grid, Layout, Menu, Typography } from 'antd'
import { useState } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'

const { Header, Sider, Content } = Layout

/** The frame: a dark rail with three destinations on wide screens, collapsed into a drawer on narrow. */
export default function Shell() {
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
