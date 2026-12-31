import type { RouteRecordRaw } from 'vue-router'

export {
  fetchVisibleResources,
  fetchResourceOptions,
  fetchAdminResources,
  fetchStorageStatus,
  uploadResource,
  setResourceVisible,
  deleteResource,
  formatFileSize,
  downloadResourceFile,
} from './api'
export type { ResourceItem, StorageStatus, ResourceOption } from './types'

export const resourceRoutes: RouteRecordRaw[] = [
  {
    path: '',
    name: 'resources',
    component: () => import('./pages/ResourcesPage.vue'),
    meta: { title: '学习资源' },
  },
]

export const adminResourceRoute: RouteRecordRaw = {
  path: 'resources',
  name: 'admin-resources',
  component: () => import('./pages/AdminResources.vue'),
  meta: { title: '资源管理' },
}
