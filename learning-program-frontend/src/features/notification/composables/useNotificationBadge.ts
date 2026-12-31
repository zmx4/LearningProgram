import { inject, onMounted, onUnmounted, provide, type InjectionKey } from 'vue'
import { fetchUnreadCount } from '../api'
import { createUnreadState } from '../unreadState'

const unreadKey: InjectionKey<ReturnType<typeof createUnreadState>> = Symbol('notificationUnread')

/** 每个布局实例独立维护未读数，通知页读写同一份状态。 */
export function useNotificationBadge(isLoggedIn: boolean) {
  const state = createUnreadState(fetchUnreadCount)
  const { unreadCount, refresh } = state
  let timer: ReturnType<typeof setInterval> | undefined

  function onVisibilityChange() {
    if (!document.hidden) refresh()
  }

  provide(unreadKey, state)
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
