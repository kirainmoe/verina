import type { ActionDto, RuleInput } from './types'

function emptyAction(orderIndex: number): ActionDto {
  return {
    id: 0,
    type: 'WEBHOOK',
    method: 'POST',
    url: '',
    headers: '{}',
    body: null,
    orderIndex,
    actionConfig: '{}',
  }
}

export function createEmptyRule(): RuleInput {
  return {
    name: '',
    eventType: 'SMS_RECEIVED',
    enabled: true,
    eventConfig: '{}',
    actions: [emptyAction(0)],
  }
}

export function addAction(rule: RuleInput): RuleInput {
  return { ...rule, actions: [...rule.actions, emptyAction(rule.actions.length)] }
}

export function removeAction(rule: RuleInput, index: number): RuleInput {
  if (rule.actions.length <= 1) return rule
  return {
    ...rule,
    actions: rule.actions
      .filter((_, actionIndex) => actionIndex !== index)
      .map((action, orderIndex) => ({ ...action, orderIndex })),
  }
}

export function moveAction(rule: RuleInput, index: number, direction: -1 | 1): RuleInput {
  const target = index + direction
  if (index < 0 || index >= rule.actions.length || target < 0 || target >= rule.actions.length) {
    return rule
  }
  const actions = [...rule.actions]
  ;[actions[index], actions[target]] = [actions[target], actions[index]]
  return {
    ...rule,
    actions: actions.map((action, orderIndex) => ({ ...action, orderIndex })),
  }
}

export function validateRuleInput(rule: RuleInput): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!rule.name.trim()) errors.name = '请输入规则名称'
  if (!isJsonObject(rule.eventConfig)) errors.eventConfig = '事件配置必须是 JSON 对象'
  if (rule.actions.length === 0) errors.actions = '至少添加一个动作'
  rule.actions.forEach((action, index) => {
    if (!action.url.trim()) errors[`actions[${index}].url`] = '请输入 Webhook URL'
    if (!isJsonObject(action.headers)) errors[`actions[${index}].headers`] = '请求头必须是 JSON 对象'
  })
  return errors
}

export function normalizeRuleInput(rule: RuleInput): RuleInput {
  return {
    ...rule,
    name: rule.name.trim(),
    eventConfig: rule.eventConfig.trim() || '{}',
    actions: rule.actions.map((action, orderIndex) => ({
      ...action,
      url: action.url.trim(),
      headers: action.headers.trim() || '{}',
      body: action.body?.trim() || null,
      orderIndex,
      actionConfig: action.actionConfig.trim() || '{}',
    })),
  }
}

function isJsonObject(value: string): boolean {
  try {
    const parsed: unknown = JSON.parse(value)
    return typeof parsed === 'object' && parsed !== null && !Array.isArray(parsed)
  } catch {
    return false
  }
}
