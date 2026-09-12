import { useEffect, useState } from 'react'
import { ArrowRight, Plus, RadioTower } from 'lucide-react'
import type { RuleDto } from '@/lib/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Switch } from '@/components/ui/switch'

const eventLabels: Record<RuleDto['eventType'], string> = {
  SMS_RECEIVED: '短信接收',
  PHONE_CALL: '电话呼入',
  NOTIFICATION_POSTED: '通知接收',
  BATTERY_LEVEL: '电量阈值',
}

interface RuleListProps {
  rules: RuleDto[]
  onToggle: (id: number, enabled: boolean) => Promise<unknown>
  onEdit: (id: number) => void
  onCreate?: () => void
}

export function RuleList({ rules, onToggle, onEdit, onCreate }: RuleListProps) {
  const [items, setItems] = useState(rules)
  const [pending, setPending] = useState<Set<number>>(() => new Set())
  const [error, setError] = useState<string | null>(null)

  useEffect(() => setItems(rules), [rules])

  async function toggle(rule: RuleDto, enabled: boolean) {
    setError(null)
    setPending((current) => new Set(current).add(rule.id))
    setItems((current) => current.map((item) => (item.id === rule.id ? { ...item, enabled } : item)))
    try {
      await onToggle(rule.id, enabled)
    } catch {
      setItems((current) => current.map((item) =>
        item.id === rule.id ? { ...item, enabled: rule.enabled } : item,
      ))
      setError('更新失败，请重试')
    } finally {
      setPending((current) => {
        const next = new Set(current)
        next.delete(rule.id)
        return next
      })
    }
  }

  if (items.length === 0) {
    return (
      <Card className="border-dashed">
        <CardContent className="flex min-h-72 flex-col items-center justify-center text-center">
          <div className="mb-4 grid size-12 place-items-center rounded-full bg-emerald-50 text-emerald-700">
            <RadioTower className="size-5" />
          </div>
          <h2 className="text-lg font-semibold text-stone-900">还没有规则</h2>
          <p className="mt-2 max-w-sm text-sm leading-6 text-stone-500">创建规则，让手机事件自动触发 Webhook。</p>
          <Button className="mt-5" onClick={onCreate}>
            <Plus className="size-4" />
            创建第一条规则
          </Button>
        </CardContent>
      </Card>
    )
  }

  return (
    <div className="space-y-3">
      {error && <p className="rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}
      {items.map((rule) => {
        const firstAction = rule.actions[0]
        return (
          <Card key={rule.id} className="transition-shadow hover:shadow-md">
            <CardContent className="flex flex-col gap-5 sm:flex-row sm:items-center">
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="truncate font-semibold text-stone-900">{rule.name}</h2>
                  <Badge>{eventLabels[rule.eventType]}</Badge>
                  <Badge>{rule.actions.length} 个动作</Badge>
                </div>
                <p className="mt-2 truncate font-mono text-xs text-stone-500">
                  {firstAction?.url ?? '未配置 Webhook'}
                </p>
                <time
                  className="mt-2 block text-xs text-stone-400"
                  dateTime={new Date(rule.createdAt).toISOString()}
                >
                  创建于 {new Intl.DateTimeFormat('zh-CN', {
                    dateStyle: 'medium',
                    timeStyle: 'short',
                  }).format(rule.createdAt)}
                </time>
              </div>
              <div className="flex items-center justify-between gap-4 sm:justify-end">
                <Switch
                  aria-label={`启用 ${rule.name}`}
                  checked={rule.enabled}
                  disabled={pending.has(rule.id)}
                  onCheckedChange={(enabled) => void toggle(rule, enabled)}
                />
                <Button
                  variant="ghost"
                  size="sm"
                  aria-label={`编辑 ${rule.name}`}
                  onClick={() => onEdit(rule.id)}
                >
                  编辑
                  <ArrowRight className="size-4" />
                </Button>
              </div>
            </CardContent>
          </Card>
        )
      })}
    </div>
  )
}
