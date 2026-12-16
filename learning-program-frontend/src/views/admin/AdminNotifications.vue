<script setup lang="ts">
import {computed, onMounted, reactive, ref} from 'vue'
import {MagicStick, Message} from '@element-plus/icons-vue'
import {ElMessage, ElNotification} from 'element-plus'
import {useI18n} from 'vue-i18n'
import {get, post} from '@/net'

interface AdminUser {
  id: number
  username: string
  role: string
}

const users = ref<AdminUser[]>([])
const sending = ref(false)
const aiGenerating = ref(false)
const aiForm = reactive({
  purpose: '',
})
const { t } = useI18n()
const form = reactive({
  title: '',
  content: '',
  type: 'system',
  targetType: 'all',
  targetRole: 'user',
  userIds: [] as number[],
})

function loadUsers() {
  get<AdminUser[]>('/api/admin/users', (data) => {
    users.value = data
  })
}

const aiAudience = computed(() => {
  if (form.targetType === 'all') {
    return t('admin.allUsers')
  }
  if (form.targetType === 'role') {
    return form.targetRole === 'admin' ? t('admin.administrator') : t('admin.ordinaryUser')
  }
  return t('admin.selectedUsers')
})

function generateNotificationDraft() {
  if (!aiForm.purpose.trim()) {
    ElMessage.warning(t('admin.aiNotificationPurposeRequired'))
    return
  }
  aiGenerating.value = true
  post<{ title: string; content: string }>('/api/admin/ai/notifications/draft', {
    purpose: aiForm.purpose,
    audience: aiAudience.value,
  }, (data) => {
    aiGenerating.value = false
    form.title = data.title
    form.content = data.content
    ElMessage.success(t('admin.aiNotificationDraftApplied'))
  }, (message, status) => {
    aiGenerating.value = false
    notifyDraftFailed(message || (status === 429 ? t('admin.aiRateLimited') : t('admin.aiUnknownError')))
  }, () => {
    aiGenerating.value = false
    notifyDraftFailed(t('admin.aiNetworkError'))
  })
}

function notifyDraftFailed(detail: string) {
  ElNotification.error({
    title: t('admin.aiNotificationFailedTitle'),
    message: detail,
    duration: 8000,
    showClose: true,
  })
}

function sendNotification() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning(t('admin.fillNotification'))
    return
  }
  sending.value = true
  post('/api/admin/notifications', form, (data: { sentCount: number }) => {
    ElMessage.success(t('admin.sent', { count: data.sentCount }))
    form.title = ''
    form.content = ''
    sending.value = false
  }, () => {
    sending.value = false
  })
}

onMounted(loadUsers)
</script>

<template>
  <div class="admin-page">
    <section class="page-heading">
      <div>
        <p class="eyebrow">{{ t('admin.eyebrow') }}</p>
        <h2>{{ t('admin.notifications') }}</h2>
        <p class="description">{{ t('admin.notificationsDescription') }}</p>
      </div>
    </section>

    <section class="panel">
      <div class="panel-title">
        <el-icon>
          <Message/>
        </el-icon>
        <h3>{{ t('admin.send') }}</h3></div>
      <div class="ai-notification-box">
        <div class="ai-notification-head">
          <span class="ai-notification-title">{{ t('admin.aiNotificationTitle') }}</span>
          <el-button
              type="primary"
              plain
              size="small"
              :icon="MagicStick"
              :loading="aiGenerating"
              @click="generateNotificationDraft">
            {{ aiGenerating ? t('admin.aiNotificationGenerating') : t('admin.aiNotificationGenerate') }}
          </el-button>
        </div>
        <el-input
            v-model="aiForm.purpose"
            type="textarea"
            :rows="2"
            maxlength="1000"
            :placeholder="t('admin.aiNotificationPurposePlaceholder')"/>
      </div>
      <el-form label-position="top" @submit.prevent="sendNotification">
        <el-form-item :label="t('admin.notificationTitle')">
          <el-input v-model="form.title" maxlength="80"/>
        </el-form-item>
        <el-form-item :label="t('admin.notificationContent')">
          <el-input v-model="form.content" type="textarea" :rows="4" maxlength="500"/>
        </el-form-item>
        <el-form-item :label="t('admin.target')">
          <el-radio-group v-model="form.targetType">
            <el-radio value="all">{{ t('admin.allUsers') }}</el-radio>
            <el-radio value="role">{{ t('admin.roleUsers') }}</el-radio>
            <el-radio value="users">{{ t('admin.selectedUsers') }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.targetType === 'role'" :label="t('admin.role')">
          <el-select v-model="form.targetRole">
            <el-option :label="t('admin.ordinaryUser')" value="user"/>
            <el-option :label="t('admin.administrator')" value="admin"/>
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.targetType === 'users'" :label="t('admin.username')">
          <el-select v-model="form.userIds" multiple filterable :placeholder="t('admin.selectUsers')" style="width: 100%">
            <el-option v-for="user in users" :key="user.id" :label="user.username" :value="user.id"/>
          </el-select>
        </el-form-item>
        <div class="form-actions">
          <el-button type="primary" :loading="sending" @click="sendNotification">{{ t('admin.send') }}</el-button>
        </div>
      </el-form>
    </section>
  </div>
</template>

<style scoped>
.ai-notification-box {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 18px;
  padding: 12px 14px;
  border: 1px dashed var(--el-border-color);
  border-radius: 10px;
  background: var(--el-fill-color-lighter);
}

.ai-notification-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.ai-notification-title {
  color: var(--el-text-color-primary);
  font-size: 13px;
  font-weight: 600;
}
</style>
