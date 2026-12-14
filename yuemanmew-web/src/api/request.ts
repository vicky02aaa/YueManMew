import axios, {
  AxiosError,
  AxiosHeaders,
  type AxiosInstance,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios';
import { message as AntMessage } from 'ant-design-vue';
import { ERROR_CODES, messageOf } from './errorCode';
import type { ApiResponse } from './types';

/** 链路标识请求头与响应头名称，必须与后端 TraceIdFilter 一致。 */
export const TRACE_HEADER = 'X-Trace-Id';

/** 默认接口前缀，与 .env* 中 VITE_API_BASE_URL 保持一致。 */
const DEFAULT_BASE_URL: string = '/api/v1';

/** 请求超时（毫秒）。 */
const REQUEST_TIMEOUT_MS: number = 15_000;

/** 业务失败异常：携带 code 与 traceId，供业务层区分处理。 */
export class RequestRejection extends Error {
  readonly code: number;
  readonly traceId: string;

  constructor(code: number, message: string, traceId: string) {
    super(message);
    this.name = 'RequestRejection';
    this.code = code;
    this.traceId = traceId;
    Object.setPrototypeOf(this, RequestRejection.prototype);
  }
}

/** 生成 32 位小写十六进制 traceId（无连字符）。 */
export function createTraceId(): string {
  const globalCrypto: Crypto | undefined =
    typeof globalThis === 'undefined' ? undefined : globalThis.crypto;
  if (globalCrypto !== undefined && typeof globalCrypto.randomUUID === 'function') {
    return globalCrypto.randomUUID().replace(/-/g, '').toLowerCase();
  }
  const segment = (): string =>
    Math.floor(Math.random() * 0x1_0000_0000)
      .toString(16)
      .padStart(8, '0');
  return `${segment()}${segment()}${segment()}${segment()}`;
}

/** 从响应体读取 traceId，缺失时回退到 X-Trace-Id 响应头。 */
export function resolveTraceId(bodyTraceId: unknown, response?: AxiosResponse): string {
  if (typeof bodyTraceId === 'string' && bodyTraceId.trim().length > 0) {
    return bodyTraceId.trim();
  }
  if (response !== undefined) {
    const headerBag: AxiosHeaders = AxiosHeaders.from(
      response.headers as unknown as Record<string, string>,
    );
    const headerValue: unknown = headerBag.get(TRACE_HEADER);
    if (typeof headerValue === 'string' && headerValue.trim().length > 0) {
      return headerValue.trim();
    }
  }
  return 'unknown';
}

/** 统一构造失败：弹中文提示并 reject，保证不进入业务 then。 */
function rejectFailure(code: number, message: string, traceId: string): Promise<never> {
  AntMessage.error(message);
  return Promise.reject(new RequestRejection(code, message, traceId));
}

/** 判断响应体是否为约定的 Result 结构。 */
function isApiResponse(value: unknown): value is ApiResponse<unknown> {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const candidate: Record<string, unknown> = value as Record<string, unknown>;
  return (
    typeof candidate['code'] === 'number' &&
    typeof candidate['message'] === 'string' &&
    'data' in candidate &&
    typeof candidate['traceId'] === 'string'
  );
}

/**
 * Axios 类型声明假定响应拦截器仍返回 AxiosResponse；本层解包后只返回 data，
 * 因此通过显式类型桥接保持业务侧 Promise<T> 语义（不引入 any）。
 */
type ResponseInterceptor = (response: AxiosResponse) => AxiosResponse | Promise<AxiosResponse>;

/**
 * 注册请求/响应拦截器。
 * 请求：注入 X-Trace-Id 与默认 Content-Type（multipart 由浏览器自行设置 boundary）。
 * 响应：code===0 仅返回 data；否则按 errorCode.ts 提示并 reject。
 */

export function setupInterceptors(instance: AxiosInstance): void {
  instance.interceptors.request.use(
    (config: InternalAxiosRequestConfig): InternalAxiosRequestConfig => {
      const headers: AxiosHeaders = AxiosHeaders.from(config.headers);
      headers.set(TRACE_HEADER, createTraceId());
      const isFormData: boolean =
        typeof FormData !== 'undefined' && config.data instanceof FormData;
      if (!isFormData && !headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json;charset=utf-8');
      }
      config.headers = headers;
      return config;
    },
    (error: unknown): Promise<never> => Promise.reject(error),
  );

  const unwrapResponse: ResponseInterceptor = ((
    response: AxiosResponse<ApiResponse<unknown>>,
  ): Promise<unknown> => {
    const body: unknown = response.data;
    if (!isApiResponse(body)) {
      return rejectFailure(
        ERROR_CODES.INTERNAL_ERROR,
        messageOf(ERROR_CODES.INTERNAL_ERROR),
        resolveTraceId(undefined, response),
      );
    }
    if (body.code === ERROR_CODES.SUCCESS) {
      return Promise.resolve(body.data);
    }
    const traceId: string = resolveTraceId(body.traceId, response);
    return rejectFailure(body.code, messageOf(body.code, body.message), traceId);
  }) as unknown as ResponseInterceptor;

  instance.interceptors.response.use(
    unwrapResponse,
    (error: AxiosError<ApiResponse<unknown>>): Promise<never> => {
      const response: AxiosResponse<ApiResponse<unknown>> | undefined = error.response;
      const body: unknown = response?.data;
      if (isApiResponse(body) && body.code !== ERROR_CODES.SUCCESS) {
        const traceId: string = resolveTraceId(body.traceId, response);
        return rejectFailure(body.code, messageOf(body.code, body.message), traceId);
      }
      return rejectFailure(
        ERROR_CODES.INTERNAL_ERROR,
        messageOf(ERROR_CODES.INTERNAL_ERROR),
        resolveTraceId(undefined, response),
      );
    },
  );
}

/** Axios 实例：baseURL 取环境变量，拦截器在模块加载时注册（挂载前完成）。 */
export const http: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || DEFAULT_BASE_URL,
  timeout: REQUEST_TIMEOUT_MS,
});

setupInterceptors(http);

/** 类型化请求门面：业务层只处理 data，无需感知 Result 包装。 */
export const request = {
  get<T>(url: string, params?: Record<string, unknown>): Promise<T> {
    return http.get<ApiResponse<T>, T>(url, { params }) as unknown as Promise<T>;
  },
  post<T>(url: string, body?: unknown): Promise<T> {
    return http.post<ApiResponse<T>, T>(url, body ?? null) as unknown as Promise<T>;
  },
  delete<T>(url: string): Promise<T> {
    return http.delete<ApiResponse<T>, T>(url) as unknown as Promise<T>;
  },
};

export default request;
