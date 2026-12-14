import { DeleteOutlined, PlusOutlined, ReloadOutlined } from '@ant-design/icons'
import { App, Button, Form, Input, Modal, Popconfirm, Space, Table, Tag, Typography } from 'antd'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api/client'
import type { AgentRow } from '../api/types'

/** The registered agents, with create, edit and delete. */
export default function AgentsPage() {
  const { message } = App.useApp()
  const [rows, setRows] = useState<AgentRow[]>([])
  const [loading, setLoading] = useState(false)
  const [editing, setEditing] = useState<AgentRow | null>(null)
  const [open, setOpen] = useState(false)
  const [form] = Form.useForm()

  const load = () => {
    setLoading(true)
    api
      .get<AgentRow[]>('/api/agents')
      .then(setRows)
      .catch((failure: Error) => message.error(failure.message))
      .finally(() => setLoading(false))
  }

  useEffect(() => {
    load()
    const timer = setInterval(load, 20000)
    return () => clearInterval(timer)
  }, [])

  const openCreate = () => {
    setEditing(null)
    form.resetFields()
    setOpen(true)
  }

  const openEdit = (row: AgentRow) => {
    setEditing(row)
    form.setFieldsValue({ name: row.name, baseUrl: row.baseUrl, environment: row.environment })
    setOpen(true)
  }

  const submit = async () => {
    const values = await form.validateFields()
    try {
      if (editing) {
        await api.put(`/api/agents/${editing.id}`, values)
        message.success('已更新')
      } else {
        await api.post('/api/agents', values)
        message.success('已注册，正在首次采集')
      }
      setOpen(false)
      load()
    } catch (failure) {
      message.error((failure as Error).message)
    }
  }

  const remove = async (id: number) => {
    try {
      await api.del(`/api/agents/${id}`)
      message.success('已删除')
      load()
    } catch (failure) {
      message.error((failure as Error).message)
    }
  }

  const refresh = async (id: number) => {
    try {
      await api.post(`/api/agents/${id}/refresh`)
      message.success('已刷新')
      load()
    } catch (failure) {
      message.error((failure as Error).message)
    }
  }

  return (
    <div>
      <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }}>
        <Typography.Title level={3} style={{ margin: 0 }}>
          实例
        </Typography.Title>
        <Space>
          <Button icon={<ReloadOutlined />} onClick={load}>
            刷新列表
          </Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>
            注册实例
          </Button>
        </Space>
      </Space>
      <Table<AgentRow>
        rowKey="id"
        loading={loading}
        dataSource={rows}
        pagination={false}
        scroll={{ x: 'max-content' }}
        columns={[
          {
            title: '名称',
            dataIndex: 'name',
            render: (name: string, row) => <Link to={`/agents/${row.id}`}>{name}</Link>,
          },
          { title: '管理地址', dataIndex: 'baseUrl' },
          { title: '环境', dataIndex: 'environment', width: 100 },
          {
            title: '状态',
            dataIndex: 'reachable',
            width: 100,
            render: (up: boolean) => (up ? <Tag color="green">可达</Tag> : <Tag color="red">不可达</Tag>),
          },
          {
            title: 'AI',
            dataIndex: 'ai',
            render: (ai: AgentRow['ai']) =>
              ai?.available ? <Tag color="blue">{ai.model || '已配置'}</Tag> : <Tag>未启用</Tag>,
          },
          {
            title: '最近采集',
            dataIndex: 'lastSeen',
            width: 180,
            render: (value: string | null | undefined) => (value ? new Date(value).toLocaleString() : '—'),
          },
          {
            title: '操作',
            width: 220,
            render: (_: unknown, row) => (
              <Space>
                <Button size="small" onClick={() => openEdit(row)}>
                  编辑
                </Button>
                <Button size="small" onClick={() => refresh(row.id)}>
                  刷新
                </Button>
                <Popconfirm title="删除该实例？" onConfirm={() => remove(row.id)}>
                  <Button size="small" danger icon={<DeleteOutlined />} />
                </Popconfirm>
              </Space>
            ),
          },
        ]}
      />
      <Modal
        title={editing ? '编辑实例' : '注册实例'}
        open={open}
        onOk={submit}
        onCancel={() => setOpen(false)}
        destroyOnHidden
      >
        <Form form={form} layout="vertical" style={{ marginTop: 16 }}>
          <Form.Item name="name" label="名称" rules={[{ required: true, message: '请输入名称' }]}>
            <Input placeholder="例如 orders-prod-01" />
          </Form.Item>
          <Form.Item
            name="baseUrl"
            label="管理 API 地址"
            rules={[{ required: true, message: '请输入地址' }]}
          >
            <Input placeholder="http://10.0.0.12:9402" />
          </Form.Item>
          <Form.Item name="environment" label="环境">
            <Input placeholder="default" />
          </Form.Item>
          <Form.Item
            name="authToken"
            label="管理令牌"
            tooltip="实例以 endpointAuthToken 启动时填这里；留空表示无需令牌"
          >
            <Input.Password placeholder="可选" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  )
}
