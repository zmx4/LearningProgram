import { ref } from 'vue'
import type { UnreadCountResponse } from './types'

export function createUnreadState(fetchCount: (success: (data: UnreadCountResponse) => void) => void) {
  const unreadCount = ref(0)
  let version = 0

  function setUnreadCount(count: number) {
    version++
    unreadCount.value = count
  }

  function refresh() {
    const request = ++version
    fetchCount(({ count }) => {
      if (request === version) setUnreadCount(count)
    })
  }

  function beginRead() {
    const beforeRead = version
    return function confirmRead() {
      // 期间返回的轮询或其他已读操作可能已经计入本次变更。
      if (version !== beforeRead) {
        refresh()
        return
      }
      setUnreadCount(Math.max(0, unreadCount.value - 1))
    }
  }

  return { unreadCount, setUnreadCount, refresh, beginRead }
}
