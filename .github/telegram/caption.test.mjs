import assert from 'node:assert/strict'
import test from 'node:test'
import { formatCaption } from './caption.mjs'

const name = 'LiquidGlass v0.3.1'
const url = 'https://github.com/AieXile/WeChat_LiquidGlass/releases/tag/v0.3.1'
const footer = url + '\n\n#WeChat_LiquidGlass'

function render(body) {
  const { caption, caption_entities: entities } = formatCaption({ name, url, body })
  assert.ok(caption.length <= 1024 && caption.endsWith(footer))
  assert.ok(caption.isWellFormed())
  const spans = entities.map(({ type, offset, length }) => [type, caption.slice(offset, offset + length)])
  if (body) {
    assert.equal(spans[0][0], 'expandable_blockquote')
    assert.equal(caption, name + '\n\n' + spans[0][1] + '\n\n' + footer)
  }
  return { caption, entities, spans }
}

test('GitHub Markdown, nested emphasis and UTF-16 offsets', () => {
  const { spans, entities } = render('## 更新 🚀\r\n\r\n- **修复** *异常* ~~旧版~~\n- [详情](https://example.org) 和 `a_b`')
  assert.deepEqual(spans, [
    ['expandable_blockquote', '更新 🚀\n\n• 修复 异常 旧版\n• 详情 和 a_b'],
    ['bold', '更新 🚀'], ['bold', '修复'], ['italic', '异常'], ['strikethrough', '旧版'],
    ['text_link', '详情'], ['code', 'a_b']
  ])
  assert.equal(entities.find(e => e.type === 'text_link').url, 'https://example.org')
  assert.deepEqual(render('***重点***').spans.slice(1).sort(), [['bold', '重点'], ['italic', '重点']])
})

test('quotes, tasks, ordered lists and literal fenced code', () => {
  const { spans } = render('> **升级说明**\n\n1. 重启\n2. 打开\n\n- [x] 完成\n\n```js\n**literal**\n```')
  assert.match(spans[0][1], /│ 升级说明\n\n1\. 重启\n2\. 打开\n\n☑ 完成/)
  assert.deepEqual(spans.slice(1), [['bold', '升级说明'], ['pre', '**literal**']])
})

test('truncation clips ranges without splitting emoji or formatting the footer', () => {
  const { spans } = render('**' + '🚀'.repeat(700) + '**')
  assert.equal(spans[0][1], spans[1][1] + '…')
})

test('empty notes and non-web links', () => {
  assert.deepEqual(render(null).entities, [])
  assert.equal(render('[说明](javascript:alert(1))').entities.length, 1)
})
