import { useEffect, useState } from 'react'
import { useNavigate } from '@tanstack/react-router'
import { Plus, RefreshCw } from 'lucide-react'
import { listRules, setRuleEnabled } from '@/lib/api'
import type { RuleDto } from '@/lib/types'
import { RuleList } from '@/components/RuleList'
import { Button } from '@/components/ui/button'

export function RulesPage() {
  const navigate = useNavigate()
  const [rules, setRules] = useState<RuleDto[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  async function load() {
    setLoading(true)
    setError(null)
    try {
      setRules(await listRules())
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '无法加载规则')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { void load() }, [])

  async function toggle(id: number, enabled: boolean) {
    const updated = await setRuleEnabled(id, enabled)
    setRules((current) => current.map((rule) => (rule.id === id ? updated : rule)))
  }

  return (
    <div className="mx-auto max-w-6xl">
      <header className="mb-8 flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-emerald-700">Automation rules</p>
          <h1 className="text-3xl font-semibold tracking-tight text-stone-950">规则管理</h1>
          <p className="mt-2 text-sm leading-6 text-stone-500">查看触发条件、Webhook 动作和每条规则的启用状态。</p>
        </div>
        <Button onClick={() => void navigate({ to: '/rules/new' })}>
          <Plus className="size-4" />
          添加规则
        </Button>
      </header>

      {loading ? (
        <div className="grid min-h-56 place-items-center rounded-xl border border-stone-200 bg-white text-sm text-stone-500">
          正在加载规则…
        </div>
      ) : error ? (
        <div className="rounded-xl border border-red-200 bg-red-50 p-6">
          <p className="text-sm text-red-700">{error}</p>
          <Button variant="outline" className="mt-4" onClick={() => void load()}>
            <RefreshCw className="size-4" />
            重新加载
          </Button>
        </div>
      ) : (
        <RuleList
          rules={rules}
          onToggle={toggle}
          onCreate={() => void navigate({ to: '/rules/new' })}
          onEdit={(id) => void navigate({ to: '/rules/$ruleId', params: { ruleId: String(id) } })}
        />
      )}
    </div>
  )
}
