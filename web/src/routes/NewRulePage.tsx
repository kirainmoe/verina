import { useNavigate } from '@tanstack/react-router'
import { RuleEditor } from '@/components/RuleEditor'
import { createRule } from '@/lib/api'
import { createEmptyRule } from '@/lib/rule-form'

export function NewRulePage() {
  const navigate = useNavigate()
  return (
    <RuleEditor
      initialRule={createEmptyRule()}
      onCancel={() => void navigate({ to: '/rules' })}
      onSave={async (rule) => {
        await createRule(rule)
        await navigate({ to: '/rules' })
      }}
    />
  )
}
