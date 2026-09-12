import type { RuleDto, RuleInput, TestRunActionResult } from './types'

interface ErrorEnvelope {
  error?: {
    code?: string
    message?: string
    fields?: Record<string, string>
  }
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly fields: Record<string, string> = {},
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: {
      Accept: 'application/json',
      ...(init.body ? { 'Content-Type': 'application/json' } : {}),
      ...init.headers,
    },
  })

  if (!response.ok) {
    const payload = (await response.json().catch(() => ({}))) as ErrorEnvelope
    throw new ApiError(
      response.status,
      payload.error?.code ?? 'request_failed',
      payload.error?.message ?? `请求失败 (${response.status})`,
      payload.error?.fields,
    )
  }

  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

export const listRules = () => request<RuleDto[]>('/api/rules')
export const getRule = (id: number) => request<RuleDto>(`/api/rules/${id}`)
export const createRule = (rule: RuleInput) =>
  request<RuleDto>('/api/rules', { method: 'POST', body: JSON.stringify(rule) })
export const updateRule = (id: number, rule: RuleInput) =>
  request<RuleDto>(`/api/rules/${id}`, { method: 'PUT', body: JSON.stringify(rule) })
export const setRuleEnabled = (id: number, enabled: boolean) =>
  request<RuleDto>(`/api/rules/${id}/enabled`, {
    method: 'PATCH',
    body: JSON.stringify({ enabled }),
  })
export const deleteRule = (id: number) =>
  request<void>(`/api/rules/${id}`, { method: 'DELETE' })
export const runRuleTest = (rule: RuleInput, variables: Record<string, string>) =>
  request<TestRunActionResult[]>('/api/testrun', {
    method: 'POST',
    body: JSON.stringify({ rule, variables }),
  })
