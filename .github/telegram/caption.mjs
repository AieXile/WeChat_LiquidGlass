import { marked } from 'marked'
import { readFileSync } from 'node:fs'
import { pathToFileURL } from 'node:url'

const styles = { heading: 'bold', strong: 'bold', em: 'italic', del: 'strikethrough' }

// Keep semantic ranges on the rendered text. Markdown syntax and escapes do not
// count towards Telegram's caption limit or its UTF-16 offsets.
export function formatCaption({ name, body, url }) {
  const header = name + '\n\n'
  const footer = url + '\n\n#WeChat_LiquidGlass'
  const room = 1024 - header.length - footer.length - 2
  let text = ''
  const ranges = []

  function append(value, formats = []) {
    const offset = text.length
    text += value
    if (!value.trim()) return
    for (const format of formats) {
      ranges.push({ ...format, offset, length: value.trimEnd().length })
    }
  }

  function render(tokens, formats = [], depth = 0) {
    for (const t of tokens) {
      if (text.length > room) break
      const style = styles[t.type]
      if (style) {
        const active = formats.some(f => f.type === style)
        render(t.tokens, active ? formats : [...formats, { type: style }], depth)
        if (t.type === 'heading') append('\n')
        continue
      }
      switch (t.type) {
        case 'list':
          for (const [i, item] of t.items.entries()) {
            if (text && !text.endsWith('\n')) append('\n')
            const marker = t.ordered ? (t.start + i) + '. ' : '• '
            append('  '.repeat(depth) + (item.task ? '' : marker))
            render(item.tokens, formats, depth + 1)
          }
          append('\n')
          break
        case 'checkbox': append(t.checked ? '☑ ' : '☐ '); break
        case 'blockquote':
          // Quotes cannot nest inside the outer expandable quote.
          append('│ ')
          render(t.tokens, formats, depth)
          break
        case 'code':
          append(t.text, [{ type: 'pre', language: (t.lang || '').split(/\s/)[0] }])
          append('\n')
          break
        case 'codespan': append(t.text, [{ type: 'code' }]); break
        case 'link':
        case 'image': {
          const linked = /^https?:\/\//i.test(t.href) && URL.canParse(t.href)
            ? [...formats, { type: 'text_link', url: t.href }] : formats
          if (t.tokens?.length) render(t.tokens, linked, depth)
          else append(t.text || t.href, linked)
          break
        }
        case 'br': append('\n'); break
        case 'space': append(text.endsWith('\n') ? '\n' : '\n\n'); break
        case 'hr': append('——\n'); break
        case 'html':
          if (/^<br\s*\/?>$/i.test(t.text)) append('\n')
          break
        case 'table':
          for (const row of [t.header, ...t.rows]) {
            row.forEach((cell, i) => {
              if (i) append(' | ')
              render(cell.tokens, formats, depth)
            })
            append('\n')
          }
          break
        default:
          if (t.tokens) render(t.tokens, formats, depth)
          else append(t.text ?? t.raw, formats)
          if (t.type === 'paragraph') append('\n')
      }
    }
  }

  render(marked.lexer(body || ''))
  text = text.trimEnd()
  const clipped = text.length > room
  if (clipped) text = text.slice(0, room - 1).replace(/[\uD800-\uDBFF]$/, '').trimEnd()
  const summary = text + (clipped ? '…' : '')
  const entities = []
  if (summary) {
    entities.push({ type: 'expandable_blockquote', offset: header.length, length: summary.length })
    for (const range of ranges) {
      const length = Math.min(range.length, text.length - range.offset)
      if (length > 0) entities.push({ ...range, offset: header.length + range.offset, length })
    }
  }
  return { caption: header + (summary ? summary + '\n\n' : '') + footer, caption_entities: entities }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const release = JSON.parse(readFileSync('release.json', 'utf8'))
  process.stdout.write(JSON.stringify(formatCaption(release)))
}
