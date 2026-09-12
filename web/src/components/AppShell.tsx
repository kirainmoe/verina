import { Link, Outlet } from '@tanstack/react-router'
import { ListChecks } from 'lucide-react'
import logoUrl from '../../../resources/verina.png'

export function AppShell() {
  return (
    <div className="min-h-screen bg-[#f7f7f5] text-stone-900 lg:grid lg:grid-cols-[17rem_1fr]">
      <aside className="border-b border-stone-200 bg-[#11110f] text-stone-100 lg:sticky lg:top-0 lg:flex lg:h-screen lg:flex-col lg:border-b-0 lg:border-r lg:border-stone-800">
        <div className="flex items-center justify-between px-5 py-4 lg:block lg:px-4 lg:py-6">
          <div className="flex items-center gap-3 lg:hidden">
            <img src={logoUrl} alt="Verina" className="size-9 rounded-full object-cover" />
            <span className="font-semibold">Verina</span>
          </div>
          <nav className="lg:mt-2">
            <Link
              to="/rules"
              className="flex items-center gap-3 rounded-lg bg-white/10 px-3 py-2.5 text-sm font-medium text-white transition-colors hover:bg-white/15"
            >
              <ListChecks className="size-4" />
              规则管理
            </Link>
          </nav>
        </div>
        <div className="mt-auto hidden border-t border-stone-800 p-5 lg:block">
          <div className="flex items-center gap-3">
            <img src={logoUrl} alt="Verina Logo" className="size-12 rounded-full object-cover ring-1 ring-white/15" />
            <div>
              <div className="font-semibold tracking-wide">Verina</div>
              <div className="mt-0.5 text-xs text-stone-400">局域网控制面板</div>
            </div>
          </div>
        </div>
      </aside>
      <main className="min-w-0 p-5 sm:p-8 lg:p-10">
        <Outlet />
      </main>
    </div>
  )
}
