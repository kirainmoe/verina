import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { RuleDto } from '@/lib/types'
import { RuleEditor } from './RuleEditor'

const rule: RuleDto = {
  id: 4,
  name: 'Old name',
  eventType: 'SMS_RECEIVED',
  enabled: true,
  createdAt: 100,
  eventConfig: '{}',
  actions: [
    {
      id: 7,
      type: 'WEBHOOK',
      method: 'POST',
      url: 'https://example.test/hook',
      headers: '{}',
      body: null,
      orderIndex: 0,
      actionConfig: '{}',
    },
  ],
}

describe('RuleEditor', () => {
  it('loads and saves one rule', async () => {
    const onSave = vi.fn().mockResolvedValue(undefined)
    render(<RuleEditor initialRule={rule} onSave={onSave} onCancel={vi.fn()} />)

    const name = screen.getByLabelText('规则名称')
    expect(name).toHaveValue('Old name')
    expect(screen.queryByText('选择触发事件并配置规则名称。')).not.toBeInTheDocument()
    expect(screen.queryByText('动作会按照列表顺序执行。')).not.toBeInTheDocument()
    expect(document.querySelectorAll('.cm-editor')).toHaveLength(3)
    await userEvent.clear(name)
    await userEvent.type(name, 'New name')
    await userEvent.click(screen.getByRole('button', { name: '保存规则' }))

    await waitFor(() => expect(onSave).toHaveBeenCalled())
    expect(onSave.mock.calls[0][0]).toMatchObject({ name: 'New name', id: 4, createdAt: 100 })
  })

  it('offers test run for the current draft', async () => {
    render(<RuleEditor initialRule={rule} onSave={vi.fn()} onCancel={vi.fn()} />)

    expect(screen.getByRole('button', { name: '测试运行' })).toBeInTheDocument()
  })

  it('shows validation without submitting', async () => {
    const onSave = vi.fn()
    render(<RuleEditor initialRule={{ ...rule, name: '' }} onSave={onSave} onCancel={vi.fn()} />)

    await userEvent.click(screen.getByRole('button', { name: '保存规则' }))

    expect(screen.getByText('请输入规则名称')).toBeInTheDocument()
    expect(onSave).not.toHaveBeenCalled()
  })

  it('requires confirmation before deleting an existing rule', async () => {
    const onDelete = vi.fn().mockResolvedValue(undefined)
    render(<RuleEditor initialRule={rule} onSave={vi.fn()} onCancel={vi.fn()} onDelete={onDelete} />)

    await userEvent.click(screen.getByRole('button', { name: '删除规则' }))
    expect(screen.getByText('确认删除这条规则？')).toBeInTheDocument()
    expect(onDelete).not.toHaveBeenCalled()

    await userEvent.click(screen.getByRole('button', { name: '确认删除' }))
    await waitFor(() => expect(onDelete).toHaveBeenCalledOnce())
  })
})
