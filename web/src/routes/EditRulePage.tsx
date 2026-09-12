import { useEffect, useState } from 'react'
import { useNavigate, useParams } from '@tanstack/react-router'
import { RuleEditor } from '@/components/RuleEditor'
import { deleteRule, getRule, updateRule } from '@/lib/api'
import type { RuleDto } from '@/lib/types'
import { Button } from '@/components/ui/button'

export function EditRulePage() {
  const { ruleId } = useParams({ from: '/rules/$ruleId' })
  const navigate = useNavigate()
  const id = Number(ruleId)
  const [rule, setRule] = useState<RuleDto | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!Number.isSafeInteger(id) || id <= 0) {
      setError('规则编号无效')
      return
    }
    getRule(id).then(setRule).catch((reason) => {
      setError(reason instanceof Error ? reason.message : '无法加载规则')
    })
  }, [id])

  if (error) {
    return (
      <div className="mx-auto max-w-xl rounded-xl border border-red-200 bg-red-50 p-6">
        <p className="text-sm text-red-700">{error}</p>
        <Button variant="outline" className="mt-4" onClick={() => void navigate({ to: '/rules' })}>返回规则列表</Button>
      </div>
    )
  }
  if (!rule) return <div className="py-20 text-center text-sm text-stone-500">正在加载规则…</div>

  return (
    <RuleEditor
      initialRule={rule}
      onCancel={() => void navigate({ to: '/rules' })}
      onSave={async (input) => {
        await updateRule(id, input)
        await navigate({ to: '/rules' })
      }}
      onDelete={async () => {
        await deleteRule(id)
        await navigate({ to: '/rules' })
      }}
    />
  )
}
