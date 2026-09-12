import { render, screen } from '@testing-library/react'
import { afterEach, vi } from 'vitest'
import { App } from './App'

afterEach(() => vi.unstubAllGlobals())

describe('App', () => {
  it('renders the Verina brand', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('[]', { status: 200 })))
    render(<App />)

    expect((await screen.findAllByText('Verina')).length).toBeGreaterThan(0)
  })
})
