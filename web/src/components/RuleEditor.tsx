import { useEffect, useMemo, useState } from 'react'
import { ArrowDown, ArrowLeft, ArrowUp, Plus, Save, Trash2 } from 'lucide-react'
import type { ActionDto, EventType, HttpMethod, RuleInput } from '@/lib/types'
import { addAction, moveAction, normalizeRuleInput, removeAction, validateRuleInput } from '@/lib/rule-form'
import { ApiError } from '@/lib/api'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'

const eventOptions: Array<{ value: EventType; label: string }> = [
  { value: 'SMS_RECEIVED', label: '短信接收' },
  { value: 'PHONE_CALL', label: '电话呼入' },
  { value: 'NOTIFICATION_POSTED', label: '通知接收' },
  { value: 'BATTERY_LEVEL', label: '电量阈值' },
]

interface RuleEditorProps {
  initialRule: RuleInput
  onSave: (rule: RuleInput) => Promise<unknown>
  onCancel: () => void
  onDelete?: () => Promise<unknown>
  onDirtyChange?: (dirty: boolean) => void
}

export function RuleEditor({ initialRule, onSave, onCancel, onDelete, onDirtyChange }: RuleEditorProps) {
  const [rule, setRule] = useState<RuleInput>(() => structuredClone(initialRule))
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const [requestError, setRequestError] = useState<string | null>(null)
  const [deleteOpen, setDeleteOpen] = useState(false)
  const baseline = useMemo(() => JSON.stringify(initialRule), [initialRule])
  const dirty = JSON.stringify(rule) !== baseline

  useEffect(() => setRule(structuredClone(initialRule)), [initialRule])
  useEffect(() => onDirtyChange?.(dirty), [dirty, onDirtyChange])
  useEffect(() => {
    const warn = (event: BeforeUnloadEvent) => {
      if (!dirty) return
      event.preventDefault()
      event.returnValue = ''
    }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [dirty])

  function updateAction(index: number, patch: Partial<ActionDto>) {
    setRule((current) => ({
      ...current,
      actions: current.actions.map((action, actionIndex) =>
        actionIndex === index ? { ...action, ...patch } : action,
      ),
    }))
  }

  async function submit() {
    const validation = validateRuleInput(rule)
    setErrors(validation)
    if (Object.keys(validation).length > 0) return
    setBusy(true)
    setRequestError(null)
    try {
      await onSave(normalizeRuleInput(rule))
    } catch (error) {
      if (error instanceof ApiError) setErrors(error.fields)
      setRequestError(error instanceof Error ? error.message : '保存失败，请重试')
    } finally {
      setBusy(false)
    }
  }

  async function confirmDelete() {
    if (!onDelete) return
    setBusy(true)
    setRequestError(null)
    try {
      await onDelete()
      setDeleteOpen(false)
    } catch (error) {
      setRequestError(error instanceof Error ? error.message : '删除失败，请重试')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Button variant="ghost" onClick={onCancel}>
          <ArrowLeft className="size-4" />
          返回规则列表
        </Button>
        <div className="flex gap-2">
          {onDelete && (
            <Button variant="outline" aria-label="删除规则" onClick={() => setDeleteOpen(true)}>
              <Trash2 className="size-4 text-red-600" />
              删除
            </Button>
          )}
          <Button aria-label="保存规则" disabled={busy} onClick={() => void submit()}>
            <Save className="size-4" />
            {busy ? '保存中…' : '保存'}
          </Button>
        </div>
      </div>

      {requestError && <p className="rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700">{requestError}</p>}

      <Card>
        <CardContent className="space-y-5">
          <div>
            <h1 className="text-xl font-semibold text-stone-900">规则信息</h1>
            <p className="mt-1 text-sm text-stone-500">选择触发事件并配置规则名称。</p>
          </div>
          <Field label="规则名称" error={errors.name}>
            <Input
              id="rule-name"
              aria-label="规则名称"
              value={rule.name}
              onChange={(event) => setRule({ ...rule, name: event.target.value })}
              placeholder="例如：转发重要通知"
            />
          </Field>
          <Field label="触发事件" error={errors.eventType}>
            <select
              aria-label="触发事件"
              value={rule.eventType}
              onChange={(event) => setRule({ ...rule, eventType: event.target.value as EventType })}
              className="h-10 w-full rounded-lg border border-stone-200 bg-white px-3 text-sm outline-none focus:border-stone-400 focus:ring-2 focus:ring-stone-100"
            >
              {eventOptions.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
          </Field>
          <Field label="事件配置（JSON）" error={errors.eventConfig}>
            <Textarea
              aria-label="事件配置（JSON）"
              className="font-mono text-xs"
              value={rule.eventConfig}
              onChange={(event) => setRule({ ...rule, eventConfig: event.target.value })}
            />
          </Field>
        </CardContent>
      </Card>

      <div className="flex items-center justify-between">
        <div>
          <h2 className="text-lg font-semibold text-stone-900">Webhook 动作</h2>
          <p className="text-sm text-stone-500">动作会按照列表顺序执行。</p>
        </div>
        <Button variant="outline" onClick={() => setRule(addAction(rule))}>
          <Plus className="size-4" />
          添加动作
        </Button>
      </div>

      {errors.actions && <p className="text-sm text-red-600">{errors.actions}</p>}
      {rule.actions.map((action, index) => (
        <Card key={`${action.id}-${index}`}>
          <CardContent className="space-y-5">
            <div className="flex items-center justify-between gap-3">
              <h3 className="font-semibold text-stone-900">动作 {index + 1}</h3>
              <div className="flex items-center gap-1">
                <Button
                  variant="ghost"
                  size="sm"
                  aria-label={`上移动作 ${index + 1}`}
                  disabled={index === 0}
                  onClick={() => setRule(moveAction(rule, index, -1))}
                >
                  <ArrowUp className="size-4" />
                </Button>
                <Button
                  variant="ghost"
                  size="sm"
                  aria-label={`下移动作 ${index + 1}`}
                  disabled={index === rule.actions.length - 1}
                  onClick={() => setRule(moveAction(rule, index, 1))}
                >
                  <ArrowDown className="size-4" />
                </Button>
                <Button
                  variant="ghost"
                  size="sm"
                  disabled={rule.actions.length === 1}
                  onClick={() => setRule(removeAction(rule, index))}
                >
                  <Trash2 className="size-4" />
                  移除
                </Button>
              </div>
            </div>
            <div className="grid gap-4 sm:grid-cols-[9rem_1fr]">
              <Field label="请求方法" error={errors[`actions[${index}].method`]}>
                <select
                  aria-label={`动作 ${index + 1} 请求方法`}
                  value={action.method}
                  onChange={(event) => updateAction(index, { method: event.target.value as HttpMethod })}
                  className="h-10 w-full rounded-lg border border-stone-200 bg-white px-3 text-sm"
                >
                  <option value="GET">GET</option>
                  <option value="POST">POST</option>
                </select>
              </Field>
              <Field label="Webhook URL" error={errors[`actions[${index}].url`]}>
                <Input
                  aria-label={`动作 ${index + 1} Webhook URL`}
                  value={action.url}
                  onChange={(event) => updateAction(index, { url: event.target.value })}
                  placeholder="https://example.com/webhook"
                />
              </Field>
            </div>
            <Field label="请求头（JSON）" error={errors[`actions[${index}].headers`]}>
              <Textarea
                aria-label={`动作 ${index + 1} 请求头（JSON）`}
                className="font-mono text-xs"
                value={action.headers}
                onChange={(event) => updateAction(index, { headers: event.target.value })}
              />
            </Field>
            <Field label="请求体（可选）">
              <Textarea
                aria-label={`动作 ${index + 1} 请求体（可选）`}
                className="font-mono text-xs"
                value={action.body ?? ''}
                onChange={(event) => updateAction(index, { body: event.target.value })}
                placeholder='{"message":"{{message}}"}'
              />
            </Field>
          </CardContent>
        </Card>
      ))}

      <Dialog open={deleteOpen} onOpenChange={setDeleteOpen}>
        <DialogContent>
          <DialogTitle>确认删除这条规则？</DialogTitle>
          <DialogDescription>删除后无法恢复，关联的所有动作也会一起删除。</DialogDescription>
          <div className="mt-6 flex justify-end gap-2">
            <Button variant="outline" onClick={() => setDeleteOpen(false)}>取消</Button>
            <Button variant="destructive" aria-label="确认删除" disabled={busy} onClick={() => void confirmDelete()}>
              确认删除
            </Button>
          </div>
        </DialogContent>
      </Dialog>
    </div>
  )
}

function Field({
  label,
  error,
  children,
}: {
  label: string
  error?: string
  children: React.ReactNode
}) {
  return (
    <div className="space-y-2">
      <Label>{label}</Label>
      {children}
      {error && <p className="text-sm text-red-600">{error}</p>}
    </div>
  )
}
