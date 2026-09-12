import { useEffect, useMemo, useState } from 'react'
import { ArrowDown, ArrowLeft, ArrowUp, FlaskConical, Plus, Save, Trash2 } from 'lucide-react'
import type { ActionDto, EventType, HttpMethod, RuleInput, TestRunActionResult } from '@/lib/types'
import { addAction, moveAction, normalizeRuleInput, removeAction, validateRuleInput } from '@/lib/rule-form'
import { ApiError } from '@/lib/api'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { JsonEditor } from '@/components/ui/json-editor'
import { Label } from '@/components/ui/label'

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
  onTestRun?: (rule: RuleInput, variables: Record<string, string>) => Promise<TestRunActionResult[]>
}

export function RuleEditor({
  initialRule,
  onSave,
  onCancel,
  onDelete,
  onDirtyChange,
  onTestRun,
}: RuleEditorProps) {
  const [rule, setRule] = useState<RuleInput>(() => structuredClone(initialRule))
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const [requestError, setRequestError] = useState<string | null>(null)
  const [deleteOpen, setDeleteOpen] = useState(false)
  const [testOpen, setTestOpen] = useState(false)
  const [testVariables, setTestVariables] = useState('{}')
  const [testError, setTestError] = useState<string | null>(null)
  const [testResults, setTestResults] = useState<TestRunActionResult[]>([])
  const [testing, setTesting] = useState(false)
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

  function openTestRun() {
    const validation = validateRuleInput(rule)
    setErrors(validation)
    if (Object.keys(validation).length > 0) return
    setTestVariables(JSON.stringify(defaultTestVariables(rule.eventType), null, 2))
    setTestError(null)
    setTestResults([])
    setTestOpen(true)
  }

  async function executeTestRun() {
    let variables: Record<string, string>
    try {
      const parsed: unknown = JSON.parse(testVariables)
      if (typeof parsed !== 'object' || parsed === null || Array.isArray(parsed)) {
        throw new Error('测试变量必须是 JSON 对象')
      }
      if (Object.values(parsed).some((value) => typeof value !== 'string')) {
        throw new Error('测试变量的值必须是字符串')
      }
      variables = parsed as Record<string, string>
    } catch (error) {
      setTestError(error instanceof Error ? error.message : '测试变量必须是有效的 JSON 对象')
      return
    }

    if (!onTestRun) {
      setTestError('测试运行暂不可用')
      return
    }
    setTesting(true)
    setTestError(null)
    setTestResults([])
    try {
      setTestResults(await onTestRun(normalizeRuleInput(rule), variables))
    } catch (error) {
      if (error instanceof ApiError && Object.keys(error.fields).length > 0) setErrors(error.fields)
      setTestError(error instanceof Error ? error.message : '测试运行失败，请重试')
    } finally {
      setTesting(false)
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
          <Button variant="outline" aria-label="测试运行" disabled={busy || testing} onClick={openTestRun}>
            <FlaskConical className="size-4" />
            测试运行
          </Button>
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
            <JsonEditor
              label="事件配置（JSON）"
              value={rule.eventConfig}
              onChange={(value) => setRule({ ...rule, eventConfig: value })}
            />
          </Field>
        </CardContent>
      </Card>

      <div className="flex items-center justify-between">
        <h2 className="text-lg font-semibold text-stone-900">Webhook 动作</h2>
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
              <JsonEditor
                label={`动作 ${index + 1} 请求头（JSON）`}
                value={action.headers}
                onChange={(value) => updateAction(index, { headers: value })}
              />
            </Field>
            <Field label="请求体（JSON，可选）">
              <JsonEditor
                label={`动作 ${index + 1} 请求体（JSON，可选）`}
                value={action.body ?? ''}
                onChange={(value) => updateAction(index, { body: value })}
                placeholder='{"message":"{{message}}"}'
              />
            </Field>
          </CardContent>
        </Card>
      ))}

      <Dialog open={testOpen} onOpenChange={setTestOpen}>
        <DialogContent className="max-h-[90vh] max-w-3xl overflow-y-auto" aria-describedby={undefined}>
          <DialogTitle>测试运行</DialogTitle>
          <div className="mt-5 space-y-5">
            <Field label="测试变量（JSON）">
              <JsonEditor
                label="测试变量（JSON）"
                value={testVariables}
                onChange={setTestVariables}
                minHeight="12rem"
              />
            </Field>
            {testError && <p className="rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700">{testError}</p>}
            {testResults.length > 0 && (
              <div className="space-y-3">
                {testResults.map((result) => (
                  <div key={result.actionIndex} className="rounded-lg border border-stone-200 p-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <h3 className="font-medium text-stone-900">动作 {result.actionIndex + 1} · {result.method}</h3>
                      <span className={result.error ? 'text-sm font-medium text-red-600' : 'text-sm font-medium text-emerald-700'}>
                        {result.error ? '失败' : `HTTP ${result.statusCode}`}
                      </span>
                    </div>
                    <p className="mt-2 break-all font-mono text-xs text-stone-600">{result.requestUrl}</p>
                    {result.error && <p className="mt-3 text-sm text-red-700">{result.error}</p>}
                    {result.responseBody && (
                      <pre className="mt-3 max-h-48 overflow-auto whitespace-pre-wrap rounded-md bg-stone-950 p-3 text-xs text-stone-100">{result.responseBody}</pre>
                    )}
                  </div>
                ))}
              </div>
            )}
            <div className="flex justify-end gap-2">
              <Button variant="outline" onClick={() => setTestOpen(false)}>关闭</Button>
              <Button disabled={testing} onClick={() => void executeTestRun()}>
                <FlaskConical className="size-4" />
                {testing ? '运行中…' : '开始测试'}
              </Button>
            </div>
          </div>
        </DialogContent>
      </Dialog>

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

function defaultTestVariables(eventType: EventType): Record<string, string> {
  const now = new Date()
  const common = {
    timestamp: String(now.getTime()),
    formattedTime: now.toLocaleString('zh-CN'),
  }
  switch (eventType) {
    case 'SMS_RECEIVED':
      return { sender: '10086', message: '测试短信', receiver: 'Verina', ...common }
    case 'PHONE_CALL':
      return { number: '10086', state: 'RINGING', receiver: 'Verina', ...common }
    case 'NOTIFICATION_POSTED':
      return { packageName: 'lv.aki.verina', appName: 'Verina', title: '测试通知', text: '测试内容', ...common }
    case 'BATTERY_LEVEL':
      return { level: '20', threshold: '20', ...common }
  }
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
