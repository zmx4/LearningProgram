import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createUnreadState } from '../src/features/notification/unreadState.ts'

function setup() {
  const requests = []
  const state = createUnreadState(success => requests.push(success))
  state.setUnreadCount(2)
  return { ...state, requests }
}

test('已读成功后立即更新，忽略此前发出的轮询', () => {
  const { refresh, beginRead, unreadCount, requests } = setup()
  refresh()
  const confirm = beginRead()
  confirm()
  assert.equal(unreadCount.value, 1)
  requests[0]({ count: 2 })
  assert.equal(unreadCount.value, 1)
  assert.equal(requests.length, 1)
})

test('轮询已包含本次已读时不再扣减', () => {
  const { refresh, beginRead, unreadCount, requests } = setup()
  const confirm = beginRead()
  refresh()
  requests[0]({ count: 1 })
  confirm()
  assert.equal(unreadCount.value, 1)
  requests[1]({ count: 1 })
  assert.equal(unreadCount.value, 1)
})

test('并发已读后以最新查询为准，旧响应不能覆盖全部已读', () => {
  const { refresh, beginRead, setUnreadCount, unreadCount, requests } = setup()
  const first = beginRead()
  const second = beginRead()
  second()
  first()
  requests[0]({ count: 0 })
  assert.equal(unreadCount.value, 0)
  refresh()
  setUnreadCount(0)
  requests[1]({ count: 1 })
  assert.equal(unreadCount.value, 0)
})
