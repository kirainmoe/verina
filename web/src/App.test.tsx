import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, vi } from 'vitest'
import { App } from './App'

afterEach(() => {
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

describe('App', () => {
  it('renders the Verina brand', async () => {
    vi.stubGlobal('fetch', vi.fn().mockImplementation(
      () => Promise.resolve(new Response('[]', { status: 200 })),
    ))
    render(<App />)

    expect((await screen.findAllByText('Verina')).length).toBeGreaterThan(0)
    expect(screen.queryByText('局域网控制面板')).not.toBeInTheDocument()
    expect(screen.queryByText('查看触发条件、Webhook 动作和每条规则的启用状态。')).not.toBeInTheDocument()
    expect(screen.queryByText('Automation rules')).not.toBeInTheDocument()
  })

  it('blocks in-app navigation when an editor has unsaved changes', async () => {
    vi.stubGlobal('fetch', vi.fn().mockImplementation(
      () => Promise.resolve(new Response('[]', { status: 200 })),
    ))
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false)
    render(<App />)

    await userEvent.click(await screen.findByRole('button', { name: '添加规则' }))
    await userEvent.type(await screen.findByLabelText('规则名称'), 'Unsaved rule')
    await waitFor(() => expect(screen.getByLabelText('规则名称')).toHaveValue('Unsaved rule'))
    await userEvent.click(screen.getByRole('link', { name: '规则管理' }))

    expect(confirm).toHaveBeenCalledOnce()
    expect(screen.getByLabelText('规则名称')).toHaveValue('Unsaved rule')

    confirm.mockReturnValue(true)
    await userEvent.click(screen.getByRole('link', { name: '规则管理' }))
    await waitFor(() => expect(screen.getByText('还没有规则')).toBeInTheDocument())
  })
})
