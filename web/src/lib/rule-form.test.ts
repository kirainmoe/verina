import { describe, expect, it } from 'vitest'
import {
  addAction,
  createEmptyRule,
  normalizeRuleInput,
  moveAction,
  removeAction,
  validateRuleInput,
} from './rule-form'

describe('rule form helpers', () => {
  it('starts with one complete webhook action shell', () => {
    const rule = createEmptyRule()

    expect(rule).toMatchObject({
      name: '',
      eventType: 'SMS_RECEIVED',
      enabled: true,
      eventConfig: '{}',
    })
    expect(rule.actions).toHaveLength(1)
    expect(rule.actions[0]).toMatchObject({ type: 'WEBHOOK', method: 'POST', headers: '{}' })
  })

  it('reports required and json object fields', () => {
    const rule = createEmptyRule()
    rule.eventConfig = '[]'
    rule.actions[0].headers = 'bad json'

    expect(validateRuleInput(rule)).toMatchObject({
      name: '请输入规则名称',
      eventConfig: '事件配置必须是 JSON 对象',
      'actions[0].url': '请输入 Webhook URL',
      'actions[0].headers': '请求头必须是 JSON 对象',
    })
  })

  it('adds and removes ordered actions without removing the last one', () => {
    const initial = createEmptyRule()
    const added = addAction(initial)
    const removed = removeAction(added, 0)

    expect(added.actions.map((action) => action.orderIndex)).toEqual([0, 1])
    expect(removed.actions).toHaveLength(1)
    expect(removeAction(removed, 0)).toBe(removed)
  })

  it('trims fields and turns an empty body into null for the api', () => {
    const rule = createEmptyRule()
    rule.name = '  Forward SMS  '
    rule.actions[0].url = '  https://example.test/hook  '
    rule.actions[0].body = '   '

    expect(normalizeRuleInput(rule)).toMatchObject({
      name: 'Forward SMS',
      actions: [{ url: 'https://example.test/hook', body: null, orderIndex: 0 }],
    })
  })

  it('moves actions and recomputes their order', () => {
    const first = createEmptyRule()
    first.actions[0].url = 'https://example.test/first'
    const rule = addAction(first)
    rule.actions[1].url = 'https://example.test/second'

    const moved = moveAction(rule, 1, -1)

    expect(moved.actions.map((action) => action.url)).toEqual([
      'https://example.test/second',
      'https://example.test/first',
    ])
    expect(moved.actions.map((action) => action.orderIndex)).toEqual([0, 1])
    expect(moveAction(moved, 0, -1)).toBe(moved)
  })
})
