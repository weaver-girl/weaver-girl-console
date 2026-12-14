import { Alert, Card, Col, Empty, Row, Statistic, Table, Tag, Typography } from 'antd'
import { useEffect, useState } from 'react'
import { api } from '../api/client'
import type { AgentRow, FleetSummary } from '../api/types'

/** The fleet at a glance: counts first, then one row per instance. */
export default function DashboardPage() {
  const [summary, setSummary] = useState<FleetSummary | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let alive = true
    const load = () =>
      api
        .get<FleetSummary>('/api/fleet')
        .then((value) => alive && (setSummary(value), setError(null)))
        .catch((failure: Error) => alive && setError(failure.message))
    load()
    const timer = setInterval(load, 15000)
    return () => {
      alive = false
      clearInterval(timer)
    }
  }, [])

  return (
    <div>
      <Typography.Title level={3} style={{ marginTop: 0 }}>
        总览
      </Typography.Title>
      {error && <Alert type="error" showIcon message="读取总览失败" description={error} style={{ marginBottom: 16 }} />}
      <Row gutter={16}>
        <Col xs={12} md={6}>
          <Card><Statistic title="注册实例" value={summary?.agents ?? 0} /></Card>
        </Col>
        <Col xs={12} md={6}>
          <Card>
            <Statistic
              title="可达"
              value={summary?.reachable ?? 0}
              valueStyle={{ color: '#1d7a46' }}
            />
          </Card>
        </Col>
        <Col xs={12} md={6}>
          <Card><Statistic title="累计拦截" value={summary?.intercepts ?? 0} /></Card>
        </Col>
        <Col xs={12} md={6}>
          <Card>
            <Statistic
              title="AI 判定（可处置）"
              value={summary?.actionableDecisions ?? 0}
              suffix={`/ ${summary?.decisions ?? 0}`}
            />
          </Card>
        </Col>
      </Row>
      <Card style={{ marginTop: 16 }} title="实例状态">
        {summary && summary.rows.length === 0 ? (
          <Empty description="还没有注册实例。到「实例」页添加一个实例的管理 API 地址。" />
        ) : (
          <Table<AgentRow>
            rowKey="id"
            size="middle"
            pagination={false}
            scroll={{ x: 'max-content' }}
            dataSource={summary?.rows ?? []}
            columns={[
              { title: '名称', dataIndex: 'name' },
              { title: '环境', dataIndex: 'environment', width: 100 },
              {
                title: '状态',
                dataIndex: 'reachable',
                width: 100,
                render: (up: boolean) => (up ? <Tag color="green">可达</Tag> : <Tag color="red">不可达</Tag>),
              },
              { title: '拦截器', dataIndex: 'interceptorCount', width: 100 },
              { title: '累计拦截', dataIndex: 'totalIntercepts', width: 110 },
              {
                title: 'AI',
                dataIndex: 'ai',
                render: (ai: AgentRow['ai']) =>
                  ai?.available ? <Tag color="blue">{ai.model || '模型已配置'}</Tag> : <Tag>未启用</Tag>,
              },
            ]}
          />
        )}
      </Card>
    </div>
  )
}
