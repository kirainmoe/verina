import { createRootRoute, createRoute, createRouter, redirect } from '@tanstack/react-router'
import { AppShell } from '@/components/AppShell'
import { EditRulePage } from './EditRulePage'
import { NewRulePage } from './NewRulePage'
import { RulesPage } from './RulesPage'

const rootRoute = createRootRoute({ component: AppShell })

const indexRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/',
  beforeLoad: () => { throw redirect({ to: '/rules' }) },
})

const rulesRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/rules',
  component: RulesPage,
})

const newRuleRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/rules/new',
  component: NewRulePage,
})

const editRuleRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/rules/$ruleId',
  component: EditRulePage,
})

const routeTree = rootRoute.addChildren([indexRoute, rulesRoute, newRuleRoute, editRuleRoute])

export const router = createRouter({ routeTree })

declare module '@tanstack/react-router' {
  interface Register {
    router: typeof router
  }
}
