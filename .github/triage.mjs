import { pathToFileURL } from 'node:url'

const marker = '<!-- liquidglass-issue-triage:v1 -->'
const managed = new Map([
  ['app: QQ', '2f80ed'], ['app: 微信', '07c160'],
  ['system: 导航栏', '7955a4'], ['needs-info', 'e4b429']
])
const types = ['bug', 'enhancement', 'question', 'documentation', 'duplicate', 'invalid', 'wontfix']
const navigation = /小白条|小横条|手势(?:提示线|横条|条|导航)|系统导航栏|gesture (?:bar|pill|handle)/i

export function plan(issue, comments) {
  const existing = issue.labels.map(l => l.name)
  const own = comments.filter(c => c.user?.login === 'github-actions[bot]' && c.body?.startsWith(marker))
  const details = [issue.title, issue.body, ...comments.filter(c => c.user?.id === issue.user.id)
    .map(c => c.body)].join('\n').normalize('NFKC')
  // The diagnostics report lists both installed apps, even for a single-app bug.
  const description = details.replace(/^\s*com\.tencent\.(mm|mobileqq)\s+.*$/gmi, '')
    .replace(/^\s*LSPosed\b.*·.*勾选.*$/gmi, '')
    .replace(/https?:\/\/\S+/gi, '').replace(/^\s*>.*$/gm, '')
  const qq = /QQ|企鹅/i.test(description)
  const wx = /微信|WeChat|com[ _\.]tencent[ _\.]mm/i.test(description)
  const system = navigation.test(description)
  const defect = /异常|闪退|崩溃|错位|遮挡|重叠|残留|失效|无效|不生效|无法|卡顿|报错|适配申请|\b(bug|crash|broken)\b/i.test(description)
  const request = /建议|希望|新增|能否|请求|添加|支持一下|feature request/i.test(description)
  const labels = []
  if (qq) labels.push('app: QQ')
  if (wx) labels.push('app: 微信')
  if (system) labels.push('system: 导航栏')
  if (!existing.some(l => types.includes(l))) {
    labels.push(system && !request && !defect ? 'question' : defect ? 'bug' : request ? 'enhancement' : 'question')
  }
  const message = []
  const answered = comments.some(c => ['OWNER', 'MEMBER', 'COLLABORATOR'].includes(c.author_association)
      && navigation.test(c.body))
  if (system && !answered) {
    message.push('系统手势条及其背景由系统导航栏控制，LiquidGlass 不做通用适配。建议查看系统的手势提示线或沉浸式导航设置，或查找适配自己机型和系统版本的导航栏模块。')
  }
  const missing = []
  if (!system && (existing.includes('bug') || labels.includes('bug'))) {
    if (!qq && !wx) missing.push('出现问题的应用（微信或 QQ）和版本号')
    if (qq && !/(?:QQ|com\.tencent\.mobileqq)\s*版?本?号?[:\s]*v?\d+\.\d+\.\d+/i.test(details)) missing.push('QQ 版本号')
    if (wx && !/(?:微信|WeChat|com\.tencent\.mm)\s*版?本?号?[:\s]*v?\d+\.\d+\.\d+/i.test(details)) missing.push('微信版本号')
    if (!/(?:LiquidGlass|模块)\s*版?本?号?[:\s]*v?\d+\.\d+\.\d+/i.test(details)) missing.push('LiquidGlass 版本号')
    if (!/(?:Android|安卓|API)\s*[: ]?\d+/i.test(details)) missing.push('Android 版本')
    if (!/(?:LSPosed|LSP)\s*版?本?号?[:\s]*v?\d+\.\d+/i.test(details)) missing.push('LSPosed 版本')
    if (!/复现|步骤|打开|点击|进入|切换|滑动|返回|收起|弹出|长按|重启|启动|输入文字|steps to reproduce/i.test(description)) {
      missing.push('从哪个页面开始、做了什么操作，以及预期看到的效果')
    }
    if (missing.length) {
      labels.push('needs-info')
      message.push('感谢反馈！为方便复现，请编辑正文或直接回复，补充以下信息。\n\n' +
        missing.map(m => '- ' + m).join('\n') +
        '\n\n版本信息可从模块诊断页获取。请遮盖账号、聊天内容等隐私信息。')
    }
  }
  if (own.length && !message.length) message.push('目前没有需要自动提醒补充的项目，后续由维护者确认。')
  const body = message.length ? marker + '\n' + message.join('\n\n') : ''
  return {
    add: labels.filter(l => !existing.includes(l)),
    remove: existing.filter(l => managed.has(l) && !labels.includes(l)),
    comment: body && body !== own[0]?.body ? { id: own[0]?.id, body } : null
  }
}

export async function triage(api, number, preview) {
  if (!/^[1-9]\d*$/.test(number)) throw Error('Invalid issue number')
  const path = '/issues/' + number
  const issue = await api(path)
  if (issue.pull_request || issue.state !== 'open' || issue.locked || issue.user?.type !== 'User') return
  const comments = []
  for (let page = 1; issue.comments; page++) {
    const batch = await api(path + '/comments?per_page=100&page=' + page)
    comments.push(...batch)
    if (batch.length < 100) break
  }
  const actions = plan(issue, comments)
  console.log(JSON.stringify(actions))
  if (preview) return
  for (const name of actions.add) {
    if (!managed.has(name)) continue
    const url = '/labels/' + encodeURIComponent(name)
    if (!await api(url, 'GET', undefined, 404)) {
      // Another issue may create this label concurrently.
      await api('/labels', 'POST', { name, color: managed.get(name) }, 422)
      await api(url)
    }
  }
  if (actions.add.length) await api(path + '/labels', 'POST', { labels: actions.add })
  for (const name of actions.remove) await api(path + '/labels/' + encodeURIComponent(name), 'DELETE', undefined, 404)
  if (actions.comment) {
    const { id, body } = actions.comment
    if (id) await api('/issues/comments/' + id, 'PATCH', { body })
    else await api(path + '/comments', 'POST', { body })
  }
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const { GH_TOKEN, GITHUB_API_URL, GITHUB_REPOSITORY, ISSUE_NUMBER, DRY_RUN } = process.env
  async function api(path, method = 'GET', data, ignore) {
    const response = await fetch(GITHUB_API_URL + '/repos/' + GITHUB_REPOSITORY + path, {
      method, headers: { Authorization: 'Bearer ' + GH_TOKEN, 'Content-Type': 'application/json' },
      body: JSON.stringify(data)
    })
    if (response.status === ignore || response.status === 204) return
    if (!response.ok) throw Error(method + ' ' + path + ' failed: ' + response.status)
    return response.json()
  }
  await triage(api, ISSUE_NUMBER, DRY_RUN !== 'false')
}
