<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { Search, User, UserFilled } from '@element-plus/icons-vue'
import { get, post } from '@/net'
import type { GroupJoinResult, GroupSummary, PublicGroup } from '@/types/group'

const emit = defineEmits<{ joined: [group: GroupSummary] }>()
const { t } = useI18n()

const keyword = ref('')
const groups = ref<PublicGroup[]>([])
const loading = ref(true)
const applyingId = ref<number | null>(null)
let disposed = false

function load() {
  loading.value = true
  const query = keyword.value.trim()
  const url = query ? `/api/groups/discover?keyword=${encodeURIComponent(query)}` : '/api/groups/discover'
  get<PublicGroup[]>(url, data => {
    if (disposed) return
    groups.value = data
    loading.value = false
  }, () => {
    if (!disposed) loading.value = false
  })
}

function apply(group: PublicGroup) {
  applyingId.value = group.id
  post<GroupJoinResult>(`/api/groups/${group.id}/apply`, {}, result => {
    if (disposed) return
    applyingId.value = null
    ElMessage.success(result.status === 'pending' ? t('groups.joinPending') : t('groups.joined'))
    if (result.status === 'joined') emit('joined', result.group)
    load()
  }, () => {
    if (!disposed) applyingId.value = null
  })
}

onMounted(load)
onUnmounted(() => {
  disposed = true
})
</script>

<template>
  <section class="discover">
    <header class="discover-head">
      <div>
        <h3>{{ t('groups.discoverTitle') }}</h3>
        <p>{{ t('groups.discoverDescription') }}</p>
      </div>
      <div class="discover-search">
        <el-icon><Search /></el-icon>
        <input
            v-model="keyword"
            type="search"
            :placeholder="t('groups.discoverPlaceholder')"
            :aria-label="t('groups.discoverPlaceholder')"
            @keyup.enter="load"
        >
        <button class="ghost-button" type="button" @click="load">{{ t('groups.discoverSearch') }}</button>
      </div>
    </header>

    <p v-if="loading" class="discover-hint">{{ t('groups.discoverLoading') }}</p>
    <p v-else-if="!groups.length" class="discover-hint">{{ t('groups.discoverEmpty') }}</p>

    <ul v-else class="discover-list">
      <li v-for="group in groups" :key="group.id" class="discover-card">
        <div class="discover-info">
          <strong>{{ group.name }}</strong>
          <span class="discover-meta">
            <span><el-icon><UserFilled /></el-icon>{{ t('groups.ownerLabel', { name: group.ownerName || t('groups.unknownUser') }) }}</span>
            <span><el-icon><User /></el-icon>{{ t('groups.memberCount', { count: group.memberCount }) }}</span>
            <span v-if="group.joinApproval" class="approval-chip">{{ t('groups.approvalBadge') }}</span>
          </span>
        </div>
        <span v-if="group.joined" class="state-chip joined">{{ t('groups.alreadyJoined') }}</span>
        <span v-else-if="group.pending" class="state-chip pending">{{ t('groups.pendingApproval') }}</span>
        <button
            v-else
            class="primary-button"
            type="button"
            :disabled="applyingId === group.id"
            @click="apply(group)"
        >
          {{ group.joinApproval ? t('groups.applyToJoin') : t('groups.join') }}
        </button>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.discover {
  display: grid;
  gap: 14px;
  margin-top: 26px;
  padding: 20px 22px;
  border: 1px solid var(--el-border-color-light);
  border-radius: 14px;
  background: var(--el-bg-color);
  box-shadow: var(--el-box-shadow-lighter);
}

.discover-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.discover-head h3 {
  margin: 0 0 4px;
  font-size: 17px;
}

.discover-head p {
  margin: 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.discover-search {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--el-text-color-placeholder);
}

.discover-search input {
  width: 220px;
  padding: 8px 12px;
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  color: var(--el-text-color-primary);
  background: var(--el-bg-color);
  font: inherit;
  font-size: 13px;
}

.discover-search input:focus {
  border-color: var(--el-color-primary);
  outline: none;
}

.discover-hint {
  margin: 0;
  color: var(--el-text-color-placeholder);
  font-size: 13px;
}

.discover-list {
  display: grid;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.discover-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 12px;
}

.discover-info {
  display: grid;
  gap: 6px;
  min-width: 0;
}

.discover-info strong {
  overflow: hidden;
  font-size: 14px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.discover-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  color: var(--el-text-color-placeholder);
  font-size: 12px;
}

.discover-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.approval-chip,
.state-chip {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

.approval-chip {
  color: var(--el-color-warning);
  background: var(--el-color-warning-light-9);
}

.state-chip.joined {
  color: var(--el-color-success);
  background: var(--el-color-success-light-9);
}

.state-chip.pending {
  color: var(--el-color-info);
  background: var(--el-color-info-light-9);
}

.ghost-button {
  padding: 8px 16px;
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  color: var(--el-text-color-regular);
  background: var(--el-bg-color);
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

.ghost-button:hover {
  color: var(--el-color-primary);
  border-color: var(--el-color-primary-light-5);
}

.primary-button {
  padding: 8px 16px;
  border: 0;
  border-radius: 8px;
  color: var(--el-color-white);
  background: var(--el-color-primary);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.primary-button:hover {
  background: var(--el-color-primary-light-3);
}

.primary-button:disabled {
  opacity: .6;
  cursor: not-allowed;
}
</style>
