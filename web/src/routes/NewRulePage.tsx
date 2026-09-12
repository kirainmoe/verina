import { useMemo, useState } from 'react'
import { useNavigate } from '@tanstack/react-router'
import { RuleEditor } from '@/components/RuleEditor'
import { createRule } from '@/lib/api'
import { createEmptyRule } from '@/lib/rule-form'
import { useDirtyNavigationGuard } from '@/lib/use-dirty-navigation-guard'

export function NewRulePage() {
  const navigate = useNavigate()
  const [dirty, setDirty] = useState(false)
  const allowNavigation = useDirtyNavigationGuard(dirty)
  const initialRule = useMemo(createEmptyRule, [])
  return (
    <RuleEditor
      initialRule={initialRule}
      onDirtyChange={setDirty}
      onCancel={() => void navigate({ to: '/rules' })}
      onSave={async (rule) => {
        await createRule(rule)
        allowNavigation()
        await navigate({ to: '/rules' })
      }}
    />
  )
}
