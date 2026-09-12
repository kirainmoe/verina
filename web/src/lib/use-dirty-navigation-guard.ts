import { useCallback, useEffect, useRef } from 'react'
import { useBlocker } from '@tanstack/react-router'

const DISCARD_MESSAGE = '当前规则有未保存的修改，确定要离开吗？'

export function useDirtyNavigationGuard(dirty: boolean): () => void {
  const allowNavigation = useRef(false)
  const dirtyRef = useRef(dirty)

  useEffect(() => {
    dirtyRef.current = dirty
    if (dirty) allowNavigation.current = false
  }, [dirty])

  const shouldBlockFn = useCallback(
    () => !allowNavigation.current && !window.confirm(DISCARD_MESSAGE),
    [],
  )
  const enableBeforeUnload = useCallback(
    () => dirtyRef.current && !allowNavigation.current,
    [],
  )

  useBlocker({
    disabled: !dirty,
    enableBeforeUnload,
    shouldBlockFn,
  })

  return useCallback(() => {
    allowNavigation.current = true
  }, [])
}
