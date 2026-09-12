import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { RuleDto } from '@/lib/types'
import { RuleList } from './RuleList'

const rule: RuleDto = {
  id: 3,
  name: 'Forward notifications',
  eventType: 'NOTIFICATION_POSTED',
  enabled: true,
  createdAt: 123,
  eventConfig: '{}',
  actions: [
    {
      id: 8,
      type: 'WEBHOOK',
      method: 'POST',
      url: 'https://example.test/hook',
      headers: '{}',
      body: null,
      order: 0,
      actionConfig: '{}',
    },
  ],
}

describe('RuleList', () => {
  it('shows the rule summary and opens its editor', async () => {
    const onEdit = vi.fn()
    render(<RuleList rules={[rule]} onToggle={vi.fn()} onEdit={onEdit} />)

    expect(screen.getByText('Forward notifications')).toBeInTheDocument()
    expect(screen.getByText('通知接收')).toBeInTheDocument()
    expect(screen.getByText('https://example.test/hook')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: '编辑 Forward notifications' }))
    expect(onEdit).toHaveBeenCalledWith(3)
  })

  it('shows an actionable empty state', () => {
    render(<RuleList rules={[]} onToggle={vi.fn()} onEdit={vi.fn()} />)

    expect(screen.getByText('还没有规则')).toBeInTheDocument()
    expect(screen.getByText('创建第一条规则')).toBeInTheDocument()
  })

  it('rolls the switch back when the api update fails', async () => {
    const onToggle = vi.fn().mockRejectedValue(new Error('offline'))
    render(<RuleList rules={[rule]} onToggle={onToggle} onEdit={vi.fn()} />)
    const toggle = screen.getByRole('switch', { name: '启用 Forward notifications' })

    await userEvent.click(toggle)

    expect(onToggle).toHaveBeenCalledWith(3, false)
    await waitFor(() => expect(toggle).toBeChecked())
    expect(screen.getByText('更新失败，请重试')).toBeInTheDocument()
  })
})
