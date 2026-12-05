<script setup lang="ts">
import {
  ArrowLeft,
  ArrowRight,
  Bell,
  Avatar,
  Collection,
  ChatDotRound,
  Reading,
  Setting,
  Notebook,
  EditPen,
  User,
  UserFilled,
  Menu,
} from '@element-plus/icons-vue'
import {computed, nextTick, onMounted, onUnmounted, ref, watch} from 'vue'
import {useRoute, useRouter} from 'vue-router'
import {useMediaQuery} from '@vueuse/core'
import {currentRole, currentUserId, currentUsername, get, logout, publicGet, unauthorized} from '@/net'
import {useI18n} from 'vue-i18n'
import {
  dailyWordSettingsChangedEvent,
  readDailyWordSettings,
  type DailyWordSettings,
  type DailyWordSource,
} from '@/utils/dailyWord'
import {avatarUrl, profileUpdatedEvent, type ProfileData} from '@/utils/profile'

interface DailyWord {
  id: number
  word: string
  translation: string | null
}

const route = useRoute()
const router = useRouter()
const {t} = useI18n()
const isMobile = useMediaQuery('(max-width: 760px)')
const sidebarExpanded = ref(false)
const mobileNavOpen = ref(false)
const sidebarRef = ref<HTMLElement | null>(null)
const menuButtonRef = ref<HTMLButtonElement | null>(null)
const username = ref(currentUsername() || t('common.user'))
const isAdmin = currentRole() === 'admin'
// 主界面允许游客浏览：未登录时隐藏用户区（铃铛/头像/退出），显示登录入口
const isLoggedIn = !unauthorized()
// 顶栏头像：未设置头像或未启用对象存储时为空，回退为默认图标
const avatarSrc = ref('')
const unreadCount = ref(0)
let unreadTimer: ReturnType<typeof setInterval> | null = null

function loadUnreadCount() {
  if (!isLoggedIn) return
  get<{ count: number }>('/api/notifications/unread-count', data => {
    unreadCount.value = data.count
  }, () => undefined)
}

function onVisibilityChange() {
  if (!document.hidden) loadUnreadCount()
}

// On mobile the sidebar is an off-canvas drawer driven by mobileNavOpen;
// on desktop it keeps the hover/click-to-expand rail behaviour.
const navExpanded = computed(() => (isMobile.value ? mobileNavOpen.value : sidebarExpanded.value))

// Close the drawer whenever the user navigates on mobile.
watch(() => route.fullPath, () => {
  mobileNavOpen.value = false
})
const dailyWordSettings = ref<DailyWordSettings>(readDailyWordSettings())
const dailyWord = ref<DailyWord | null>(null)
const dailyWordLoading = ref(false)

const navigationItems = [
  {name: 'index', label: 'navigation.myGroups', icon: User},
  {name: 'courses', label: 'navigation.courses', icon: Reading},
  {name: 'resources', label: 'navigation.resources', icon: Collection},
  {name: 'tests', label: 'navigation.tests', icon: EditPen},
  {name: 'discussions', label: 'navigation.discussions', icon: ChatDotRound},
]

// Sub-pages (for example /tests/words) keep their parent entry highlighted.
const navigationSections: Record<string, string> = {
  '/index': 'index',
  '/courses': 'courses',
  '/resources': 'resources',
  '/tests': 'tests',
  '/discussions': 'discussions',
  '/groups': 'index',
  '/leaderboard': 'index',
  '/admin': 'admin',
}

// 小组聊天页自带返回按钮，隐藏顶栏把整屏让给聊天区
const hideTopbar = computed(() => route.meta.hideTopbar === true)

const activeSection = computed(() => {
  const section = Object.keys(navigationSections)
      .find(path => route.path === path || route.path.startsWith(`${path}/`))
  return section ? navigationSections[section] : ''
})

function userLogout() {
  logout(() => router.push({name: 'welcome-login'}))
}

function toggleSidebar() {
  if (isMobile.value) {
    mobileNavOpen.value = !mobileNavOpen.value
    return
  }
  sidebarExpanded.value = !sidebarExpanded.value
}

function closeMobileNav() {
  mobileNavOpen.value = false
}

function onSidebarEnter() {
  if (!isMobile.value) sidebarExpanded.value = true
}

function onSidebarLeave() {
  if (!isMobile.value) sidebarExpanded.value = false
}

function onDocumentKeydown(event: KeyboardEvent) {
  if (!isMobile.value || !mobileNavOpen.value) return

  if (event.key === 'Escape') {
    mobileNavOpen.value = false
    return
  }

  if (event.key !== 'Tab' || !sidebarRef.value) return
  const focusable = Array.from(
      sidebarRef.value.querySelectorAll<HTMLElement>(
          'button:not([disabled]), a[href], input:not([disabled]), select:not([disabled]), textarea:not([disabled])',
      ),
  ).filter(element => element.getClientRects().length > 0)
  if (!focusable.length) return

  const first = focusable.at(0)
  const last = focusable.at(-1)
  if (!first || !last) return
  if (event.shiftKey && document.activeElement === first) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault()
    first.focus()
  }
}

watch(mobileNavOpen, async (open) => {
  await nextTick()
  if (open) {
    sidebarRef.value?.querySelector<HTMLElement>('.nav-item')?.focus()
  } else if (isMobile.value) {
    menuButtonRef.value?.focus()
  }
})

function dailyWordCacheKey(source: DailyWordSource): string {
  return `learning-daily-word-${source}-${new Date().toISOString().slice(0, 10)}`
}

function loadDailyWord() {
  dailyWord.value = null
  if (!dailyWordSettings.value.enabled) return

  const cacheKey = dailyWordCacheKey(dailyWordSettings.value.source)
  const cached = localStorage.getItem(cacheKey)
  if (cached) {
    try {
      dailyWord.value = JSON.parse(cached) as DailyWord
      return
    } catch {
      localStorage.removeItem(cacheKey)
    }
  }

  dailyWordLoading.value = true
  publicGet<DailyWord[]>(
      `/api/dictionary/${dailyWordSettings.value.source}?count=1`,
      (words) => {
        dailyWordLoading.value = false
        const word = words[0]
        if (!word) return
        dailyWord.value = word
        localStorage.setItem(cacheKey, JSON.stringify(word))
      },
      () => {
        dailyWordLoading.value = false
      },
  )
}

function onDailyWordSettingsChanged(event: Event) {
  const settings = (event as CustomEvent<DailyWordSettings>).detail
  dailyWordSettings.value = settings
  loadDailyWord()
}

function applyAvatar(profile: ProfileData) {
  const id = currentUserId()
  avatarSrc.value = profile.avatar && profile.avatarEnabled && id !== null
    ? avatarUrl(id, profile.avatar)
    : ''
}

function loadAvatar() {
  if (!isLoggedIn) return
  get<ProfileData>('/api/profile', applyAvatar, () => {})
}

function onProfileUpdated(event: Event) {
  applyAvatar((event as CustomEvent<ProfileData>).detail)
}

onMounted(() => {
  loadDailyWord()
  loadAvatar()
  loadUnreadCount()
  unreadTimer = setInterval(loadUnreadCount, 30000)
  document.addEventListener('visibilitychange', onVisibilityChange)
  window.addEventListener(dailyWordSettingsChangedEvent, onDailyWordSettingsChanged)
  window.addEventListener(profileUpdatedEvent, onProfileUpdated)
  document.addEventListener('keydown', onDocumentKeydown)
})

onUnmounted(() => {
  window.removeEventListener(dailyWordSettingsChangedEvent, onDailyWordSettingsChanged)
  window.removeEventListener(profileUpdatedEvent, onProfileUpdated)
  document.removeEventListener('keydown', onDocumentKeydown)
  document.removeEventListener('visibilitychange', onVisibilityChange)
  if (unreadTimer) clearInterval(unreadTimer)
})
</script>

<template>
  <div class="app-shell">
    <div
        v-if="isMobile && mobileNavOpen"
        class="nav-overlay"
        @click="closeMobileNav"
    ></div>
    <aside
        id="main-navigation"
        ref="sidebarRef"
        class="sidebar"
        :class="{ expanded: navExpanded, 'is-mobile': isMobile }"
        :aria-hidden="isMobile && !mobileNavOpen ? 'true' : undefined"
        :inert="isMobile && !mobileNavOpen"
        @mouseenter="onSidebarEnter"
        @mouseleave="onSidebarLeave"
    >
      <div class="brand">
        <div class="brand-mark">学</div>
        <span>{{ t('common.appName') }}</span>
        <button
            class="sidebar-toggle"
            type="button"
            :aria-label="navExpanded ? t('common.collapseSidebar') : t('common.expandSidebar')"
            :aria-expanded="navExpanded"
            aria-controls="main-navigation"
            @click="toggleSidebar"
        >
          <el-icon>
            <ArrowLeft v-if="navExpanded"/>
            <ArrowRight v-else/>
          </el-icon>
        </button>
      </div>

      <nav class="side-nav" :aria-label="t('common.mainNavigation')">
        <button
            v-for="item in navigationItems"
            :key="item.name"
            class="nav-item"
            :class="{ active: activeSection === item.name }"
            type="button"
            :aria-label="t(item.label)"
            :aria-current="activeSection === item.name ? 'page' : undefined"
            @click="router.push({ name: item.name })"
        >
          <el-icon>
            <component :is="item.icon"/>
          </el-icon>
          <span>{{ t(item.label) }}</span>
        </button>
        <button
            v-if="isAdmin"
            class="nav-item"
            type="button"
            :aria-label="t('navigation.admin')"
            :aria-current="activeSection === 'admin' ? 'page' : undefined"
            @click="router.push({ name: 'admin' })"
        >
          <el-icon>
            <Avatar/>
          </el-icon>
          <span>{{ t('navigation.admin') }}</span>
        </button>
      </nav>

      <div
          v-if="dailyWordSettings.enabled"
          class="daily-word"
          :aria-label="t('dailyWord.title')"
      >
        <div class="daily-word-heading">
          <el-icon>
            <Notebook/>
          </el-icon>
          <span>{{ t('dailyWord.title') }}</span>
          <small>{{ dailyWordSettings.source.toUpperCase() }}</small>
        </div>
        <template v-if="dailyWord">
          <strong>{{ dailyWord.word }}</strong>
          <p>{{ dailyWord.translation || t('dailyWord.noTranslation') }}</p>
        </template>
        <p v-else class="daily-word-status">
          {{ dailyWordLoading ? t('dailyWord.loading') : t('dailyWord.unavailable') }}
        </p>
      </div>

      <div class="sidebar-footer">
        <button class="nav-item" type="button" :class="{ active: activeSection === 'settings' }"
                :aria-label="t('common.settings')"
                :aria-current="activeSection === 'settings' ? 'page' : undefined"
                @click="router.push({ name: 'settings' })">
          <el-icon>
            <Setting/>
          </el-icon>
          <span>{{ t('common.settings') }}</span>
        </button>
      </div>
    </aside>

    <section class="page" :class="{ 'topbar-hidden': hideTopbar }">
      <header v-if="!hideTopbar" class="topbar">
        <div class="topbar-title">
          <button
              ref="menuButtonRef"
              class="menu-button"
              type="button"
              :aria-label="t(mobileNavOpen ? 'common.closeMenu' : 'common.openMenu')"
              :aria-expanded="mobileNavOpen"
              @click="toggleSidebar"
          >
            <el-icon>
              <Menu/>
            </el-icon>
          </button>
          <div>
            <h1>{{ isLoggedIn ? t('common.welcomeBack') : t('common.welcomeGuest') }}</h1>
          </div>
        </div>
        <div class="topbar-actions">
          <template v-if="isLoggedIn">
            <button class="icon-button" type="button" :aria-label="t('common.notifications')"
                    @click="router.push({ name: 'notifications' })">
              <el-icon>
                <Bell/>
              </el-icon>
              <span v-if="unreadCount > 0" class="notification-dot"></span>
            </button>
            <button class="profile" type="button" :aria-label="t('common.openProfile')"
                    @click="router.push({ name: 'profile' })">
              <div class="avatar" :aria-label="t('common.userAvatar')">
                <img v-if="avatarSrc" :src="avatarSrc" alt="" />
                <el-icon v-else>
                  <UserFilled/>
                </el-icon>
              </div>
              <span class="profile-name">{{ username }}</span>
            </button>
            <button class="logout-button" type="button" @click="userLogout">{{ t('common.logout') }}</button>
          </template>
          <button v-else class="login-button" type="button"
                  @click="router.push({ name: 'welcome-login' })">{{ t('common.login') }}</button>
        </div>
      </header>

      <router-view v-slot="{ Component }">
        <transition name="page-fade-slide" mode="out-in">
          <component :is="Component"/>
        </transition>
      </router-view>
    </section>
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  min-height: 100vh;
  background: var(--el-bg-color-page);
}

.sidebar {
  display: flex;
  width: 72px;
  flex: 0 0 72px;
  height: 100vh;
  min-height: 100vh;
  flex-direction: column;
  position: sticky;
  top: 0;
  align-self: flex-start;
  padding: 28px 16px 20px;
  background: var(--el-bg-color);
  border-right: 1px solid var(--el-border-color-light);
  overflow: hidden;
  transition: width .2s ease, flex-basis .2s ease;
}

.sidebar.expanded {
  width: 248px;
  flex-basis: 248px;
  overflow-x: hidden;
  overflow-y: auto;
}

.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  min-height: 34px;
  min-width: 34px;
  padding: 0 6px;
  color: var(--el-text-color-primary);
  font-size: 18px;
  font-weight: 700;
  white-space: nowrap;
}

.brand-mark {
  display: grid;
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  place-items: center;
  border-radius: 10px;
  color: var(--el-color-white);
  background: var(--el-color-primary);
  box-shadow: var(--el-box-shadow-light);
}

.brand > span, .sidebar .nav-item span {
  opacity: 0;
  transition: opacity .12s ease;
}

.sidebar.expanded .brand > span, .sidebar.expanded .nav-item span {
  opacity: 1;
}

.sidebar-toggle {
  display: grid;
  width: 28px;
  height: 28px;
  margin-left: auto;
  place-items: center;
  border: 0;
  border-radius: 7px;
  color: var(--el-text-color-secondary);
  background: transparent;
  cursor: pointer;
}

.sidebar-toggle:hover {
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.sidebar-toggle:focus-visible,
.nav-item:focus-visible,
.menu-button:focus-visible,
.icon-button:focus-visible,
.profile:focus-visible,
.logout-button:focus-visible,
.login-button:focus-visible {
  outline: 2px solid var(--el-color-primary);
  outline-offset: 2px;
}

.sidebar:not(.expanded) .brand > span,
.sidebar:not(.expanded) .nav-item span {
  display: none;
}

.sidebar:not(.expanded) .sidebar-toggle {
  position: absolute;
  top: 70px;
  left: 50%;
  width: 22px;
  height: 22px;
  margin: 0;
  transform: translateX(-50%);
  opacity: 0;
}

.sidebar:hover:not(.expanded) .sidebar-toggle {
  opacity: 1;
}

.daily-word {
  display: grid;
  gap: 8px;
  max-height: 180px;
  margin: 24px 13px;
  padding: 14px;
  border: 1px solid var(--el-border-color-light);
  border-radius: 13px;
  background: var(--el-fill-color-lighter);
  overflow: hidden;
  opacity: 1;
  transform: translateY(0);
  visibility: visible;
  transition: max-height .2s ease,
  margin .2s ease,
  padding .2s ease,
  border-width .2s ease,
  opacity .12s ease .08s,
  transform .2s ease .08s,
  visibility 0s linear .08s;
}

.sidebar:not(.expanded) .daily-word {
  max-height: 0;
  margin-top: 0;
  margin-bottom: 0;
  padding-top: 0;
  padding-bottom: 0;
  border-width: 0;
  opacity: 0;
  transform: translateY(-6px);
  visibility: hidden;
  transition: max-height .2s ease,
  margin .2s ease,
  padding .2s ease,
  border-width .2s ease,
  opacity .08s ease,
  transform .2s ease,
  visibility 0s linear .2s;
}

.daily-word-heading {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--el-text-color-secondary);
  font-size: 11px;
  font-weight: 700;
}

.daily-word-heading small {
  margin-left: auto;
  color: var(--el-color-primary);
  font-size: 10px;
}

.daily-word strong {
  overflow: hidden;
  color: var(--el-text-color-primary);
  font-size: 19px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.daily-word p {
  margin: 0;
  overflow: hidden;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.daily-word .daily-word-status {
  color: var(--el-text-color-placeholder);
}

.side-nav {
  margin-top: 10px;
  display: grid;
  gap: 7px;
}

.nav-item {
  display: flex;
  height: 45px;
  align-items: center;
  gap: 20px;
  width: 100%;
  padding: 12px 14px;
  border: 0;
  border-radius: 10px;
  color: var(--el-text-color-secondary);
  background: transparent;
  font: inherit;
  font-size: 14px;
  text-align: left;
  cursor: pointer;
  transition: color .2s ease, background-color .2s ease;
}

.nav-item span {
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.nav-item:hover, .nav-item.active {

  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.nav-item.active {
  font-weight: 600;
}

.nav-item .el-icon {
  width: 18px;
  height: 18px;
  flex: 0 0 18px;
  font-size: 18px;
}

.sidebar-footer {
  margin-top: auto;
  padding-top: 20px;
  border-top: 1px solid var(--el-border-color-lighter);
}

.page {
  min-width: 0;
  flex: 1;
}

/* 隐藏顶栏的页面据此把整屏高度算满（见 GroupDetailPage 的 --topbar-height 用法） */
.page.topbar-hidden {
  --topbar-height: 0px;
}

.page-fade-slide-enter-active,
.page-fade-slide-leave-active {
  transition: opacity .2s ease, transform .2s ease;
}

.page-fade-slide-enter-from {
  opacity: 0;
  transform: translateY(10px);
}

.page-fade-slide-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 100px;
  padding: 22px 5%;
  background: var(--el-bg-color);
  border-bottom: 1px solid var(--el-border-color-light);
}

.eyebrow {
  margin: 0 0 7px;
  color: var(--el-text-color-placeholder);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: .13em;
}

.topbar-title > div {
  min-width: 0;
}

.topbar h1 {
  margin: 0;
  overflow: hidden;
  font-size: 24px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.topbar-actions {
  display: flex;
  align-items: center;
  gap: 22px;
}

.icon-button, .logout-button {
  border: 0;
  background: transparent;
  cursor: pointer;
}

.icon-button {
  position: relative;
  display: grid;
  place-items: center;
  color: var(--el-text-color-secondary);
  font-size: 20px;
  width: 40px;
  height: 40px;
  border-radius: 8px;
  transition: color .2s ease, background-color .2s ease;
}

.icon-button:hover {
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.notification-dot {
  position: absolute;
  top: -1px;
  right: -2px;
  width: 6px;
  height: 6px;
  border: 1px solid var(--el-color-white);
  border-radius: 50%;
  background: var(--el-color-danger);
}

.profile {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0;
  border: 0;
  background: transparent;
  cursor: pointer;
  border-radius: 8px;
  transition: background-color .2s ease;
}

.profile:hover {
  background: var(--el-fill-color-light);
}

.avatar {
  display: grid;
  width: 36px;
  height: 36px;
  place-items: center;
  border-radius: 50%;
  color: var(--el-color-white);
  background: var(--el-color-info);
  font-size: 18px;
}

.avatar img {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.profile-name {
  color: var(--el-text-color-regular);
  font-size: 14px;
}

.logout-button {
  padding: 9px 14px;
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  color: var(--el-text-color-regular);
  font-size: 13px;
  cursor: pointer;
  transition: color .2s ease, border-color .2s ease, background-color .2s ease;
}

.logout-button:hover {
  color: var(--el-color-primary);
  border-color: var(--el-color-primary-light-5);
  background: var(--el-color-primary-light-9);
}

.login-button {
  padding: 9px 18px;
  border: 0;
  border-radius: 8px;
  color: var(--el-color-white);
  background: var(--el-color-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color .2s ease, box-shadow .2s ease;
}

.login-button:hover {
  background: var(--el-color-primary-light-3);
  box-shadow: var(--el-box-shadow-light);
}

.topbar-title {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.menu-button {
  display: none;
  place-items: center;
  width: 44px;
  height: 44px;
  flex: 0 0 44px;
  padding: 0;
  border: 1px solid var(--el-border-color);
  border-radius: 10px;
  color: var(--el-text-color-regular);
  background: transparent;
  font-size: 20px;
  cursor: pointer;
}

.nav-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: rgba(0, 0, 0, .45);
  animation: overlay-fade .2s ease;
}

@keyframes overlay-fade {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@media (max-width: 760px) {
  .sidebar {
    position: fixed;
    top: 0;
    left: 0;
    z-index: 1001;
    width: 264px;
    flex-basis: 264px;
    height: 100vh;
    padding: 22px 16px;
    box-shadow: var(--el-box-shadow-light);
    transform: translateX(-100%);
    transition: transform .25s ease;
  }

  .sidebar.expanded {
    width: 264px;
    flex-basis: 264px;
    transform: translateX(0);
  }

  /* The drawer always shows labels; the desktop collapse toggle is not needed. */
  .sidebar .sidebar-toggle {
    display: none;
  }

  .sidebar .brand > span,
  .sidebar .nav-item span {
    display: inline;
    opacity: 1;
  }

  .sidebar .daily-word {
    max-height: 180px;
    margin: 24px 0;
    padding: 14px;
    border-width: 1px;
    opacity: 1;
    transform: none;
    visibility: visible;
  }

  .brand {
    padding: 0 6px;
  }

  .nav-item {
    padding: 13px 14px;
  }

  .menu-button {
    display: grid;
  }

  .topbar {
    align-items: center;
    gap: 12px;
    min-height: 68px;
    padding: 16px 4%;
  }

  .topbar h1 {
    font-size: 17px;
  }

  .topbar-actions {
    gap: 8px;
  }

  .icon-button {
    width: 36px;
    height: 36px;
  }

  .eyebrow {
    margin-bottom: 4px;
  }

  .profile-name {
    display: none;
  }

  .topbar-actions {
    gap: 10px;
  }

  .logout-button {
    flex: 0 0 auto;
    padding: 8px 10px;
    font-size: 12px;
    white-space: nowrap;
  }
}

@media (prefers-reduced-motion: reduce) {
  .sidebar,
  .brand > span,
  .sidebar .nav-item span,
  .daily-word,
  .page-fade-slide-enter-active,
  .page-fade-slide-leave-active,
  .icon-button,
  .profile,
  .logout-button,
  .login-button {
    transition-duration: .01ms;
    animation-duration: .01ms;
    animation-iteration-count: 1;
  }

  .nav-overlay {
    animation: none;
  }
}
</style>
