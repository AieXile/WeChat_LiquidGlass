import test from 'node:test'
import assert from 'node:assert/strict'
import { plan, triage } from './triage.mjs'

const user = { id: 7, type: 'User' }
const issue = { title: '版本适配申请', user, state: 'open', labels: [], comments: 0,
  body: 'QQ9.3.95 群待办背景残留，输入栏显示异常\nLiquidGlass 0.3.0 (25)\nAndroid 17\nLSPosed 2.2.3\ncom.tencent.mm 8.0.81 (3240)\ncom.tencent.mobileqq 9.3.95 (17260)' }

test('only the affected app and missing steps are requested', () => {
  const { add, comment } = plan(issue, [])
  assert.deepEqual(add, ['app: QQ', 'bug', 'needs-info'])
  assert.match(comment.body, /哪个页面/)
  assert.doesNotMatch(comment.body, /版本号/)
})

test('LSPosed scope is not a list of affected apps', () => {
  const scoped = { ...issue, body: issue.body + '\nLSPosed 2.2.3 · 微信、QQ 已勾选',
    labels: [{ name: 'bug' }, { name: 'app: 微信' }] }
  const result = plan(scoped, [])
  assert.deepEqual(result.add, ['app: QQ', 'needs-info'])
  assert.deepEqual(result.remove, ['app: 微信'])
})

test('system bar gets guidance without a diagnostic request or duplicate owner reply', () => {
  const bar = { ...issue, title: '小横条没有透明这个可以改吗', body: '' }
  assert.deepEqual(plan(bar, []).add, ['system: 导航栏', 'question'])
  assert.match(plan(bar, []).comment.body, /沉浸式导航/)
  const mixed = { ...bar, title: '底栏能否往下一点，小白条能处理下吗', body: '微信聊天栏' }
  const result = plan(mixed, [{ author_association: 'OWNER', body: '小白条由系统控制' }])
  assert.deepEqual(result.add, ['app: 微信', 'system: 导航栏', 'enhancement'])
  assert.equal(result.comment, null)
})

test('updates one bot comment, ignores spoofed comments, preserves manual labels', () => {
  const first = plan(issue, [])
  const tagged = { ...issue, labels: [...first.add, 'help wanted'].map(name => ({ name })) }
  const bot = { user: { login: 'github-actions[bot]' }, id: 45, body: first.comment.body }
  const spoof = { ...bot, id: 55, user: { id: 8 } }
  assert.deepEqual(plan(tagged, [spoof, bot]), { add: [], remove: [], comment: null })
  const result = plan(tagged, [spoof, bot, { user, body: '打开群聊后收起键盘' }])
  assert.deepEqual(result.remove, ['needs-info'])
  assert.equal(result.comment.id, 45)
})

test('preview, PRs, closed issues and automated authors never write', async () => {
  for (const patch of [{}, { pull_request: {} }, { state: 'closed' }, { user: { type: 'Bot' } }]) {
    await triage(async path => {
      assert.equal(path, '/issues/3')
      return { ...issue, ...patch }
    }, '3', !Object.keys(patch).length)
  }
})

test('read author details across comment pages, never echo untrusted input', async () => {
  const calls = []
  await triage(async (path, method, data) => {
    if (path === '/issues/3') return { ...issue, comments: 101 }
    if (path.endsWith('page=1')) return Array(100).fill({ user: { id: 9 }, body: '微信' })
    if (path.endsWith('page=2')) return [{ user, body: '打开群聊 @someone' }]
    if (method === 'GET') return {}
    calls.push([path, method, data])
  }, '3', false)
  assert.deepEqual(calls, [['/issues/3/labels', 'POST', { labels: ['app: QQ', 'bug'] }]])
})
