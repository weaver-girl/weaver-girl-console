import { ReloadOutlined, SafetyOutlined, ThunderboltOutlined } from '@ant-design/icons'
import {
  Alert,
  App,
  Button,
  Card,
  Col,
  Descriptions,
  Form,
  Input,
  Modal,
  Row,
  Select,
  Space,
  Table,
  Tabs,
  Tag,
  Timeline,
  Typography,
} from 'antd'
import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { api } from '../api/client'
import type { AgentDetail, AiDecision, HookRule, Snapshot } from '../api/types'

/** One instance: live status, its AI decisions, the hooks this console applied. */
export default function AgentDetailPage() {
  const { id } = useParams()
  const { message } = App.useApp()
  const [detail, setDetail] = useState<AgentDetail | null>(null)
  const [hooks, setHooks] = useState<HookRule[]>([])
  const [decisions, setDecisions] = useState<AiDecision[]>([])
  const [history, setHistory] = useState<Snapshot[]>([])
  const [open, setOpen] = useState(false)
  const [form] = Form.useForm()
  const mode = Form.useWatch('adviceMode', form)

  const load = () => {
    if (!id) return
    api
      .get<AgentDetail>(`/api/agents/${id}`)
      .then(setDetail)
      .catch((failure: Error) => message.error(failure.message))
    api.get<HookRule[]>(`/api/agents/${id}/hooks`).then(setHooks).catch(() => setHooks([]))
    api.get<AiDecision[]>(`/api/agents/${id}/decisions`).then(setDecisions).catch(() => setDecisions([]))
    api.get<Snapshot[]>(`/api/agents/${id}/history`).then(setHistory).catch(() => setHistory([]))
  }

  useEffect(() => {
    load()
    const timer = setInterval(load, 20000)
    return () => clearInterval(timer)
  }, [id])

  const applyHook = async () => {
    const values = await form.validateFields()
    try {
      await api.post(`/api/agents/${id}/hooks`, values)
      message.success('已下发')
      setOpen(false)
      form.resetFields()
      load()
    } catch (failure) {
      // The agent's own refusal reason is the useful part; show it as-is.
      Modal.error({ title: '实例拒绝了这次下发', content: (failure as Error).message })
    }
  }

  const revoke = async (ruleId: number) => {
    try {
      await api.post(`/api/agents/${id}/hooks/${ruleId}/revoke`)
      message.success('已撤回')
      load()
    } catch (failure) {
      message.error((failure as Error).message)
    }
  }

  const refreshDecisions = async () => {
    try {
      await api.post(`/api/agents/${id}/decisions/refresh`)
      load()
    } catch (failure) {
      message.error((failure as Error).message)
    }
  }

  return (
    <div>
      <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }}>
        <Typography.Title level={3} style={{ margin: 0 }}>
          {detail?.name ?? '实例'}
        </Typography.Title>
        <Space>
          <Button
            icon={<ReloadOutlined />}
            onClick={() => api.post(`/api/agents/${id}/refresh`).then(load).catch(() => load())}
          >
            刷新状态
          </Button>
          <Button type="primary" icon={<ThunderboltOutlined />} onClick={() => setOpen(true)}>
            下发 Hook
          </Button>
        </Space>
      </Space>

      {detail && !detail.reachable && (
        <Alert
          type="warning"
          showIcon
          style={{ marginBottom: 16 }}
          message="该实例当前不可达"
          description={detail.error ?? '管理 API 无响应'}
        />
      )}

      <Row gutter={16}>
        <Col xs={24} lg={10}>
          <Card title="实例信息">
            <Descriptions column={1} size="small">
              <Descriptions.Item label="管理地址">{detail?.baseUrl}</Descriptions.Item>
              <Descriptions.Item label="环境">{detail?.environment}</Descriptions.Item>
              <Descriptions.Item label="状态">
                {detail?.reachable ? <Tag color="green">可达</Tag> : <Tag color="red">不可达</Tag>}
              </Descriptions.Item>
              <Descriptions.Item label="拦截器">{detail?.interceptorCount ?? '—'}</Descriptions.Item>
              <Descriptions.Item label="累计拦截">{detail?.totalIntercepts ?? '—'}</Descriptions.Item>
              <Descriptions.Item label="AI">
                {detail?.ai?.available ? (
                  <Space>
                    <Tag color="blue">{detail.ai.model || '已配置'}</Tag>
                    {detail.ai.pipeline && <Tag>流水线</Tag>}
                  </Space>
                ) : (
                  <Tag>未启用</Tag>
                )}
              </Descriptions.Item>
              <Descriptions.Item label="最近采集">
                {detail?.fetchedAt ? new Date(detail.fetchedAt).toLocaleString() : '—'}
              </Descriptions.Item>
            </Descriptions>
          </Card>
        </Col>
        <Col xs={24} lg={14}>
          <Card title="最近采集" styles={{ body: { maxHeight: 280, overflow: 'auto' } }}>
            <Timeline
              items={history.map((snapshot) => ({
                color: snapshot.reachable ? 'green' : 'red',
                children: (
                  <span>
                    {new Date(snapshot.fetchedAt).toLocaleString()} ·{' '}
                    {snapshot.reachable
                      ? '采集成功'
                      : `不可达：${snapshot.error ?? '未知原因'}`}
                  </span>
                ),
              }))}
            />
          </Card>
        </Col>
      </Row>

      <Card style={{ marginTop: 16 }} styles={{ body: { paddingTop: 0 } }}>
        <Tabs
          items={[
            {
              key: 'hooks',
              label: '已下发 Hook',
              children: (
                <Table<HookRule>
                  rowKey="id"
                  size="middle"
                  pagination={false}
                  scroll={{ x: 'max-content' }}
                  dataSource={hooks}
                  columns={[
                    { title: '名称', dataIndex: 'name' },
                    { title: '模式', dataIndex: 'adviceMode', width: 100 },
                    { title: '切点', dataIndex: 'pointcut', render: (v) => <code>{v ?? '—'}</code> },
                    { title: '下发人', dataIndex: 'appliedBy', width: 120 },
                    {
                      title: '时间',
                      dataIndex: 'appliedAt',
                      width: 170,
                      render: (v: string) => new Date(v).toLocaleString(),
                    },
                    {
                      title: '状态',
                      dataIndex: 'revokedAt',
                      width: 90,
                      render: (v: string | null) => (v ? <Tag>已撤回</Tag> : <Tag color="green">生效</Tag>),
                    },
                    {
                      title: '操作',
                      width: 100,
                      render: (_: unknown, row) =>
                        row.revokedAt ? null : (
                          <Button size="small" onClick={() => revoke(row.id)}>
                            撤回
                          </Button>
                        ),
                    },
                  ]}
                />
              ),
            },
            {
              key: 'ai',
              label: (
                <span>
                  <SafetyOutlined /> AI 判定
                </span>
              ),
              children: (
                <>
                  <Space style={{ marginBottom: 12 }}>
                    <Button size="small" onClick={refreshDecisions}>
                      立即拉取
                    </Button>
                  </Space>
                  <Table<AiDecision>
                    rowKey="id"
                    size="middle"
                    pagination={{ pageSize: 10 }}
                    scroll={{ x: 'max-content' }}
                    dataSource={decisions}
                    columns={[
                      {
                        title: '时间',
                        dataIndex: 'decidedAt',
                        width: 170,
                        render: (v: string) => new Date(v).toLocaleString(),
                      },
                      { title: '来源', dataIndex: 'requester', width: 120 },
                      { title: '规则/流水线', dataIndex: 'pipeline', width: 140 },
                      { title: '对象', dataIndex: 'subjectId' },
                      {
                        title: '结论',
                        dataIndex: 'verdict',
                        width: 120,
                        render: (v: string | null) =>
                          v === 'CONFIRMED' ? (
                            <Tag color="red">确认</Tag>
                          ) : v === 'SUSPICIOUS' ? (
                            <Tag color="orange">可疑</Tag>
                          ) : v === 'FALSE_POSITIVE' ? (
                            <Tag>误报</Tag>
                          ) : (
                            <Tag>未判定</Tag>
                          ),
                      },
                      { title: '引擎', dataIndex: 'engine', width: 130 },
                      { title: '理由', dataIndex: 'rationale', render: (v) => v ?? '—' },
                    ]}
                  />
                </>
              ),
            },
          ]}
        />
      </Card>

      <Modal title="下发 Hook" open={open} onOk={applyHook} onCancel={() => setOpen(false)} destroyOnHidden>
        <Form form={form} layout="vertical" initialValues={{ adviceMode: 'STANDARD' }} style={{ marginTop: 16 }}>
          <Form.Item name="name" label="名称" rules={[{ required: true, message: '请输入名称' }]}>
            <Input placeholder="例如 slow-checkout" />
          </Form.Item>
          <Form.Item name="adviceMode" label="模式">
            <Select
              options={[
                { value: 'STANDARD', label: '方法切点（STANDARD）' },
                { value: 'CATCH', label: '异常捕获（CATCH）' },
                { value: 'FIELD', label: '字段访问（FIELD）' },
              ]}
            />
          </Form.Item>
          {mode === 'FIELD' ? (
            <>
              <Form.Item name="className" label="类" rules={[{ required: true }]}>
                <Input placeholder="com.example.Order" />
              </Form.Item>
              <Form.Item name="fieldName" label="字段" rules={[{ required: true }]}>
                <Input placeholder="status" />
              </Form.Item>
            </>
          ) : (
            <Form.Item
              name="pointcut"
              label="切点"
              rules={[{ required: true, message: '请输入切点' }]}
              tooltip="使用底座自己的切点语法，例如 execution(* com.example..Controller.*(..))"
            >
              <Input placeholder="execution(* com.example..Controller.*(..))" />
            </Form.Item>
          )}
          <Form.Item name="operator" label="下发人" initialValue="console">
            <Input />
          </Form.Item>
        </Form>
        <Typography.Text type="secondary" style={{ fontSize: 12 }}>
          最终由实例自己的模型把指令翻译成动作，并经过它的切点解析与审查规则。
        </Typography.Text>
      </Modal>
    </div>
  )
}
