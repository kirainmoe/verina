export type EventType =
  | 'SMS_RECEIVED'
  | 'PHONE_CALL'
  | 'NOTIFICATION_POSTED'
  | 'BATTERY_LEVEL'

export type HttpMethod = 'GET' | 'POST'

export interface ActionDto {
  id: number
  type: 'WEBHOOK'
  method: HttpMethod
  url: string
  headers: string
  body: string | null
  orderIndex: number
  actionConfig: string
}

export interface RuleDto {
  id: number
  name: string
  eventType: EventType
  enabled: boolean
  createdAt: number
  eventConfig: string
  actions: ActionDto[]
}

export type RuleInput = Omit<RuleDto, 'id' | 'createdAt'> & {
  id?: number
  createdAt?: number
}

export interface TestRunActionResult {
  actionIndex: number
  method: HttpMethod
  requestUrl: string
  statusCode: number
  responseHeaders: Record<string, string>
  responseBody: string
  error: string | null
}
