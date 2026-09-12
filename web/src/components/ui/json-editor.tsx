import CodeMirror from '@uiw/react-codemirror'
import { json } from '@codemirror/lang-json'
import { cn } from '@/lib/utils'

interface JsonEditorProps {
  value: string
  onChange: (value: string) => void
  label: string
  placeholder?: string
  minHeight?: string
  className?: string
}

export function JsonEditor({
  value,
  onChange,
  label,
  placeholder,
  minHeight = '8rem',
  className,
}: JsonEditorProps) {
  return (
    <CodeMirror
      aria-label={label}
      value={value}
      onChange={onChange}
      placeholder={placeholder}
      extensions={[json()]}
      basicSetup={{
        autocompletion: true,
        bracketMatching: true,
        closeBrackets: true,
        foldGutter: false,
        highlightActiveLine: true,
        highlightActiveLineGutter: false,
        lineNumbers: true,
      }}
      className={cn(
        'overflow-hidden rounded-lg border border-stone-200 bg-white text-xs [&_.cm-content]:font-mono [&_.cm-editor]:outline-none [&_.cm-focused]:ring-2 [&_.cm-focused]:ring-stone-100 [&_.cm-gutters]:border-r-stone-200 [&_.cm-gutters]:bg-stone-50',
        className,
      )}
      minHeight={minHeight}
    />
  )
}
