import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, listRules, setRuleEnabled } from './api'

const rule = {
  id: 3,
  name: 'Forward notifications',
  eventType: 'NOTIFICATION_POSTED',
  enabled: true,
  createdAt: 123,
  eventConfig: '{}',
  actions: [],
}

afterEach(() => vi.unstubAllGlobals())

describe('rule api', () => {
  it('loads rules from the same-origin endpoint', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify([rule]), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    )
    vi.stubGlobal('fetch', fetchMock)

    await expect(listRules()).resolves.toEqual([rule])
    expect(fetchMock).toHaveBeenCalledWith('/api/rules', expect.objectContaining({ headers: expect.any(Object) }))
  })

  it('sends the enabled patch as json', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ ...rule, enabled: false }), { status: 200 }),
    )
    vi.stubGlobal('fetch', fetchMock)

    await setRuleEnabled(3, false)

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/rules/3/enabled',
      expect.objectContaining({ method: 'PATCH', body: '{"enabled":false}' }),
    )
  })

  it('turns structured server errors into ApiError', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({ error: { code: 'validation_failed', message: 'bad rule', fields: { name: 'required' } } }),
          { status: 400 },
        ),
      ),
    )

    const error = await listRules().catch((reason) => reason)

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({ status: 400, code: 'validation_failed', fields: { name: 'required' } })
  })
})
