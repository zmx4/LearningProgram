export interface ResourceItem {
  id: number
  title: string
  description: string | null
  fileName: string
  fileSize: number
  contentType: string | null
  visible: boolean
  uploaderName: string | null
  createdAt: string
  storage: 'local' | 'oss'
}

/** 当前生效的资源存储方式，由后端 oss.enable 决定。 */
export interface StorageStatus {
  type: 'local' | 'oss'
  objectStorageEnabled: boolean
  bucket: string | null
}

export interface ResourceOption {
  id: number
  title: string
}
