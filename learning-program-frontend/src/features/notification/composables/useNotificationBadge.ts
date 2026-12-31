import { inject, onMounted, onUnmounted, provide, ref, type InjectionKey, type Ref } from 'vue'
import { fetchUnreadCount } from '../api'

interface UnreadState {
  unreadCount: Ref<number>
  setUnreadCount: (count: number) => void
}

const unreadKey: InjectionKey<UnreadState> = Symbol('notificationUnread')

/** 每个布局实例独立维护未读数，通知页读写同一份状态。 */
export function useNotificationBadge(isLoggedIn: boolean) {
  const unreadCount = ref(0)
  let timer: ReturnType<typeof setInterval> | undefined
  let version = 0

  function setUnreadCount(count: number) {
    version++
    unreadCount.value = count
  }

  function refresh() {
    const request = ++version
    fetchUnreadCount(({ count }) => {
      // 列表或已读操作返回后，忽略此前发出的轮询响应。
      if (request === version) setUnreadCount(count)
    })
  }

  function onVisibilityChange() {
    if (!document.hidden) refresh()
  }

  provide(unreadKey, { unreadCount, setUnreadCount })
  onMounted(() => {
    if (!isLoggedIn) return
    refresh()
    timer = setInterval(refresh, 30000)
    document.addEventListener('visibilitychange', onVisibilityChange)
  })
  onUnmounted(() => {
    clearInterval(timer)
    document.removeEventListener('visibilitychange', onVisibilityChange)
  })
  return unreadCount
}

export function useUnreadCount() {
  const state = inject(unreadKey)
  if (!state) throw new Error('通知页需要挂载在提供未读数的布局下')
  return state
}
