<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { UserFilled } from '@element-plus/icons-vue'
import { get, post, put } from '@/net'
import { avatarUrl } from '@/utils/profile'
import type { GroupJoinRequest, GroupSummary } from '@/types/group'

const props = defineProps<{
  groupId: number
  publicVisible: boolean
  joinApproval: boolean
}>()

const emit = defineEmits<{ close: []; saved: []; membersChanged: [] }>()
const { t } = useI18n()

const form = ref({ publicVisible: props.publicVisible, joinApproval: props.joinApproval })
const saving = ref(false)
const requests = ref<GroupJoinRequest[]>([])
const loadingRequests = ref(true)
const handlingId = ref<number | null>(null)
let disposed = false

function loadRequests() {
  loadingRequests.value = true
  get<GroupJoinRequest[]>(`/api/groups/${props.groupId}/join-requests`, data => {
    if (disposed) return
    requests.value = data
    loadingRequests.value = false
  }, () => {
    if (!disposed) loadingRequests.value = false
  })
}

function saveSettings() {
  saving.value = true
  put<GroupSummary>(`/api/groups/${props.groupId}/settings`, {
    publicVisible: form.value.publicVisible,
    joinApproval: form.value.joinApproval,
  }, () => {
    if (disposed) return
    saving.value = false
    ElMessage.success(t('groups.settingsSaved'))
    emit('saved')
  }, () => {
    if (!disposed) saving.value = false
  })
}

function handleRequest(request: GroupJoinRequest, approve: boolean) {
  handlingId.value = request.id
  const action = approve ? 'approve' : 'reject'
  post<null>(`/api/groups/${props.groupId}/join-requests/${request.id}/${action}`, {}, () => {
    if (disposed) return
    handlingId.value = null
    ElMessage.success(approve ? t('groups.requestApproved') : t('groups.requestRejected'))
    if (approve) emit('membersChanged')
    loadRequests()
  }, () => {
    if (!disposed) handlingId.value = null
  })
}

function formatTime(value: string) {
  if (!value) return ''
  return value.replace('T', ' ').slice(0, 16)
}

onMounted(loadRequests)
onUnmounted(() => {
  disposed = true
})
</script>

<template>
  <el-dialog
      :model-value="true"
      :title="t('groups.settingsTitle')"
      width="520px"
      @update:model-value="emit('close')"
  >
    <div class="settings-body">
      <label class="switch-field">
        <el-switch v-model="form.publicVisible" />
        <span>
          <strong>{{ t('groups.publicVisibleLabel') }}</strong>
          <small>{{ t('groups.publicVisibleHint') }}</small>
        </span>
      </label>
      <label class="switch-field">
        <el-switch v-model="form.joinApproval" />
        <span>
          <strong>{{ t('groups.joinApprovalLabel') }}</strong>
          <small>{{ t('groups.joinApprovalHint') }}</small>
        </span>
      </label>
      <div class="settings-actions">
        <el-button type="primary" :loading="saving" @click="saveSettings">
          {{ t('groups.settingsSave') }}
        </el-button>
      </div>

      <h4>{{ t('groups.joinRequests') }}</h4>
      <p v-if="loadingRequests" class="requests-hint">{{ t('groups.discoverLoading') }}</p>
      <p v-else-if="!requests.length" class="requests-hint">{{ t('groups.noJoinRequests') }}</p>
      <ul v-else class="request-list">
        <li v-for="request in requests" :key="request.id" class="request-item">
          <el-avatar
              class="request-avatar"
              :size="34"
              :src="request.avatar ? avatarUrl(request.accountId, request.avatar) : ''"
              fit="cover"
              aria-hidden="true"
          >
            <el-icon><UserFilled /></el-icon>
          </el-avatar>
          <div class="request-info">
            <strong>{{ request.username || t('groups.unknownUser') }}</strong>
            <small>{{ t('groups.requestedAt', { time: formatTime(request.createdAt) }) }}</small>
          </div>
          <div class="request-actions">
            <el-button
                size="small"
                type="primary"
                :loading="handlingId === request.id"
                @click="handleRequest(request, true)"
            >
              {{ t('groups.approveRequest') }}
            </el-button>
            <el-button
                size="small"
                :loading="handlingId === request.id"
                @click="handleRequest(request, false)"
            >
              {{ t('groups.rejectRequest') }}
            </el-button>
          </div>
        </li>
      </ul>
    </div>
  </el-dialog>
</template>

<style scoped>
.settings-body {
  display: grid;
  gap: 14px;
}

.switch-field {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  cursor: pointer;
}

.switch-field > span {
  display: grid;
  gap: 2px;
}

.switch-field strong {
  font-size: 13px;
  font-weight: 600;
}

.switch-field small {
  color: var(--el-text-color-placeholder);
  font-size: 12px;
  line-height: 1.5;
}

.settings-actions {
  display: flex;
  justify-content: flex-end;
}

.settings-body h4 {
  margin: 6px 0 0;
  padding-top: 12px;
  border-top: 1px solid var(--el-border-color-lighter);
  font-size: 14px;
}

.requests-hint {
  margin: 0;
  color: var(--el-text-color-placeholder);
  font-size: 13px;
}

.request-list {
  display: grid;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.request-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
}

.request-avatar {
  flex: 0 0 34px;
  background: var(--el-color-info-dark-2);
}

.request-info {
  display: grid;
  flex: 1;
  min-width: 0;
  gap: 2px;
}

.request-info strong {
  overflow: hidden;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.request-info small {
  color: var(--el-text-color-placeholder);
  font-size: 11px;
}

.request-actions {
  display: flex;
  flex: 0 0 auto;
  gap: 6px;
}
</style>
